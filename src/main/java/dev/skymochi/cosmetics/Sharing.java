package dev.skymochi.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Http;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

/**
 * Lets everyone with the mod see each other's cosmetics. The whole list is fetched at once, so the server never learns who
 * is near whom. An outfit is signed with the key Mojang gives every player for chat, so nobody can dress somebody else.
 */
public final class Sharing {
	/** Holds the address of the server, so it can move without a new version of the mod. */
	private static final String SERVICE = "https://raw.githubusercontent.com/JesperR26/skymochi/HEAD/cosmetics-server/service.json";
	private static final long REFRESH_MS = 10 * 60_000;
	private static final long RETRY_MS = 2 * 60_000;
	private static final long SETTLE_MS = 5_000;
	private static final Gson GSON = new Gson();

	private static String found = "";
	private static String status = "Not loaded yet";
	private static String sendStatus = "";
	private static long nextLoad;
	private static long nextSend;
	private static boolean loading;
	private static boolean sending;
	private static String waiting = "";
	private static long changedAt;

	private Sharing() {
	}

	public static String status() {
		return status;
	}

	public static String sendStatus() {
		return sendStatus;
	}

	public static int players() {
		return Cosmetics.otherCount();
	}

	/** Loads again right away, for the button in the menu. */
	public static void refresh() {
		nextLoad = nextSend = 0;
		found = "";
	}

	private static String server() {
		String own = Config.get().cosmetics.server.strip();
		String s = own.isEmpty() ? found : own;
		while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
		return allowed(s) ? s : "";
	}

	static boolean allowed(String url) {
		return url.startsWith("https://") || url.startsWith("http://localhost:") || url.startsWith("http://127.0.0.1:");
	}

	static void tick(Minecraft mc) {
		Config.Cosmetics c = Config.get().cosmetics;
		if (!c.enabled || !c.others && !c.share && c.sent.isEmpty()) return;
		long now = System.currentTimeMillis();
		if (mc.level != null && !loading && now >= nextLoad) load(now);
		send(mc, c, now);
	}

	private static void load(long now) {
		loading = true;
		nextLoad = now + REFRESH_MS;
		CompletableFuture<Void> address = !server().isEmpty() ? CompletableFuture.completedFuture(null)
			: Http.get(SERVICE).thenAccept(s -> {
				JsonObject o = GSON.fromJson(s, JsonObject.class);
				found = o != null && o.has("url") ? o.get("url").getAsString() : "";
			});
		address.thenCompose(v -> server().isEmpty() ? CompletableFuture.<Map<UUID, Outfit>>completedFuture(null) : Http.get(server() + "/outfits").thenApply(Sharing::read))
			.whenComplete((all, e) -> Minecraft.getInstance().execute(() -> {
				loading = false;
				if (e != null) {
					status = "Could not be reached, trying again in a moment";
					// Unless somebody asked for another try in the meantime.
					if (nextLoad != 0) nextLoad = System.currentTimeMillis() + RETRY_MS;
					Skymochi.LOGGER.warn("Could not load the shared cosmetics: {}", e.toString());
				} else if (all == null) {
					status = "There is no sharing server yet";
				} else {
					status = "Connected";
					Cosmetics.setOthers(all);
				}
			}));
	}

	/** One broken entry does not spoil the rest. */
	static Map<UUID, Outfit> read(String json) {
		Map<UUID, Outfit> out = new HashMap<>();
		JsonObject players = GSON.fromJson(json, JsonObject.class).getAsJsonObject("players");
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			try {
				Outfit o = GSON.fromJson(e.getValue(), Outfit.class);
				if (o != null) out.put(UUID.fromString(e.getKey()), o.clean());
			} catch (RuntimeException ignored) {
				// Written by someone else's client, so it may be anything.
			}
		}
		return out;
	}

	/** Only what differs from a player without cosmetics. Empty when nothing does. */
	static String write(Outfit o) {
		JsonObject all = GSON.toJsonTree(o).getAsJsonObject();
		JsonObject plain = GSON.toJsonTree(new Outfit()).getAsJsonObject();
		JsonObject out = new JsonObject();
		for (Map.Entry<String, JsonElement> e : all.entrySet()) {
			if (!e.getValue().equals(plain.get(e.getKey()))) out.add(e.getKey(), e.getValue());
		}
		return out.isEmpty() ? "" : GSON.toJson(out);
	}

	private static void send(Minecraft mc, Config.Cosmetics c, long now) {
		String want = c.share ? write(c.own) : "";
		if (!want.equals(waiting)) {
			// Somebody is still dragging a slider.
			waiting = want;
			changedAt = now;
			return;
		}
		if (sending || want.equals(c.sent) || now < nextSend || now - changedAt < SETTLE_MS || server().isEmpty()) return;
		sending = true;
		sendStatus = "Sending your look";
		UUID id = mc.getUser().getProfileId();
		String url = server() + "/outfit";
		mc.getProfileKeyPairManager().prepareKeyPair().thenCompose(pair -> post(url, id, want, pair)).whenComplete((v, e) -> mc.execute(() -> {
			sending = false;
			if (e == null) {
				c.sent = want;
				sendStatus = want.isEmpty() ? "" : "Your look is shared";
				Config.save();
			} else {
				nextSend = System.currentTimeMillis() + RETRY_MS;
				sendStatus = "Your look could not be shared, trying again later";
				Skymochi.LOGGER.warn("Could not share the cosmetics: {}", e.toString());
			}
		}));
	}

	private static CompletableFuture<String> post(String url, UUID id, String outfit, Optional<ProfileKeyPair> pair) {
		if (pair.isEmpty()) return CompletableFuture.failedFuture(new IllegalStateException("No player certificate, is this an online account?"));
		try {
			return Http.put(url, GSON.toJson(request(id, outfit, System.currentTimeMillis(), pair.get().privateKey(), pair.get().publicKey().data())));
		} catch (GeneralSecurityException e) {
			return CompletableFuture.failedFuture(e);
		}
	}

	static JsonObject request(UUID id, String outfit, long time, PrivateKey key, ProfilePublicKey.Data certificate) throws GeneralSecurityException {
		Signature s = Signature.getInstance("SHA256withRSA");
		s.initSign(key);
		s.update(("SkyMochi outfit\n" + id + "\n" + time + "\n" + outfit).getBytes(StandardCharsets.UTF_8));
		Base64.Encoder b64 = Base64.getEncoder();
		JsonObject o = new JsonObject();
		o.addProperty("id", id.toString());
		o.addProperty("outfit", outfit);
		o.addProperty("time", time);
		o.addProperty("signature", b64.encodeToString(s.sign()));
		o.addProperty("key", b64.encodeToString(certificate.key().getEncoded()));
		o.addProperty("keyExpires", certificate.expiresAt().toEpochMilli());
		o.addProperty("keySignature", b64.encodeToString(certificate.keySignature()));
		return o;
	}
}
