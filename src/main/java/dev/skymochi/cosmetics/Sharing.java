package dev.skymochi.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Http;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
	private static final String SEEN = "Others can see your cape";
	private static final String WAITING = "Your cape is waiting for approval";
	private static final Gson GSON = new Gson();

	private static String found = "";
	private static String status = "Not loaded yet";
	private static String sendStatus = "";
	private static long nextLoad;
	private static long nextSend;
	private static boolean loading;
	private static boolean sending;
	private static String waiting = "";
	private static long nextCheck;
	private static boolean sendingPicture;
	private static String pictureStatus = "";
	/** When to ask again for a cape picture that was not there. */
	private static final Map<String, Long> ASK_AGAIN = new HashMap<>();
	private static long changedAt;

	private Sharing() {
	}

	public static String status() {
		return status;
	}

	public static String sendStatus() {
		return sendStatus;
	}

	public static String pictureStatus() {
		return pictureStatus;
	}

	public static int players() {
		return Cosmetics.otherCount();
	}

	/** Loads again right away, for the button in the menu. */
	public static void refresh() {
		nextLoad = nextSend = 0;
		ASK_AGAIN.clear();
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
		if (now < nextCheck) return;
		nextCheck = now + 500;
		send(mc, c, now);
		sendPicture(mc, c, now);
	}

	/** The cape picture of somebody else, or null while there is none. */
	static CapeArt.Texture picture(String print) {
		if (print.isEmpty() || !Config.get().cosmetics.otherPictures) return null;
		String key = "shared/" + print;
		CapeArt.Texture t = CapeArt.ready(key);
		if (t != null || server().isEmpty()) return t;
		long now = System.currentTimeMillis();
		if (ASK_AGAIN.getOrDefault(print, 0L) > now) return null;
		ASK_AGAIN.put(print, now + REFRESH_MS);
		Http.getBytes(server() + "/cape/" + print).thenAccept(data -> {
			if (data != null) Minecraft.getInstance().execute(() -> CapeArt.picture(key, () -> OwnCapes.unpack(data, print)));
		}).exceptionally(e -> {
			Skymochi.LOGGER.warn("Could not load a cape: {}", e.toString());
			return null;
		});
		return null;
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
					checkPicture();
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

	/** Finds out whether the own cape was approved since last time. */
	private static void checkPicture() {
		Config.Cosmetics c = Config.get().cosmetics;
		String print = c.own.picture;
		if (!c.own.cape.equals(OwnCapes.ID) || print.isEmpty() || !print.equals(c.sentPicture)) return;
		Http.getBytes(server() + "/cape/" + print).thenAccept(data -> Minecraft.getInstance().execute(() -> pictureStatus = data == null ? WAITING : SEEN))
			.exceptionally(e -> null);
	}

	/** Hands in the picture of an own cape once per picture. */
	private static void sendPicture(Minecraft mc, Config.Cosmetics c, long now) {
		String print = c.own.cape.equals(OwnCapes.ID) ? c.own.picture : "";
		if (print.isEmpty()) pictureStatus = "";
		if (!c.share || print.isEmpty() || sendingPicture || print.equals(c.sentPicture) || now < nextSend || now - changedAt < SETTLE_MS || server().isEmpty()) return;
		sendingPicture = true;
		UUID id = mc.getUser().getProfileId();
		String url = server() + "/cape";
		mc.getProfileKeyPairManager().prepareKeyPair().thenCompose(pair -> {
			if (pair.isEmpty()) throw new IllegalStateException("No player certificate, is this an online account?");
			try {
				byte[] data = Files.readAllBytes(OwnCapes.upload());
				if (!OwnCapes.print(data).equals(print)) throw new IllegalStateException("The cape changed in the meantime");
				JsonObject o = request("cape", id, print, System.currentTimeMillis(), pair.get().privateKey(), pair.get().publicKey().data());
				o.addProperty("data", Base64.getEncoder().encodeToString(data));
				return Http.put(url, GSON.toJson(o));
			} catch (IOException | GeneralSecurityException e) {
				throw new IllegalStateException(e);
			}
		}).whenComplete((answer, e) -> mc.execute(() -> {
			sendingPicture = false;
			if (e == null) {
				c.sentPicture = print;
				pictureStatus = answer.contains("\"approved\":true") ? SEEN : answer.contains("\"refused\":true") ? "This picture is not allowed on the server" : WAITING;
				Config.save();
			} else {
				nextSend = System.currentTimeMillis() + RETRY_MS;
				pictureStatus = "Your cape could not be sent, trying again later";
				Skymochi.LOGGER.warn("Could not share the cape: {}", e.toString());
			}
		}));
	}

	private static CompletableFuture<String> post(String url, UUID id, String outfit, Optional<ProfileKeyPair> pair) {
		if (pair.isEmpty()) return CompletableFuture.failedFuture(new IllegalStateException("No player certificate, is this an online account?"));
		try {
			return Http.put(url, GSON.toJson(request("outfit", id, outfit, System.currentTimeMillis(), pair.get().privateKey(), pair.get().publicKey().data())));
		} catch (GeneralSecurityException e) {
			return CompletableFuture.failedFuture(e);
		}
	}

	/** @param kind "outfit", or "cape" when {@code text} is the fingerprint of a cape picture */
	static JsonObject request(String kind, UUID id, String text, long time, PrivateKey key, ProfilePublicKey.Data certificate) throws GeneralSecurityException {
		Signature s = Signature.getInstance("SHA256withRSA");
		s.initSign(key);
		s.update(("SkyMochi " + kind + "\n" + id + "\n" + time + "\n" + text).getBytes(StandardCharsets.UTF_8));
		Base64.Encoder b64 = Base64.getEncoder();
		JsonObject o = new JsonObject();
		o.addProperty("id", id.toString());
		o.addProperty(kind, text);
		o.addProperty("time", time);
		o.addProperty("signature", b64.encodeToString(s.sign()));
		o.addProperty("key", b64.encodeToString(certificate.key().getEncoded()));
		o.addProperty("keyExpires", certificate.expiresAt().toEpochMilli());
		o.addProperty("keySignature", b64.encodeToString(certificate.keySignature()));
		return o;
	}
}
