package dev.skymochi.music;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Http;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.util.Util;

/**
 * The player's own key for Spotify's web service, and what Spotify gave for it. It is optional: with it the mod also sees
 * music that plays on another device. The login happens in the browser, so the mod never sees a password.
 */
public final class SpotifyKey {
	/** Goes into the settings of the key. Spotify only sends people back to addresses it knows. */
	public static final String BACK = "http://127.0.0.1:8420/callback";
	public static final String DASHBOARD = "https://developer.spotify.com/dashboard";
	private static final int PORT = 8420;
	private static final String RIGHTS = "user-read-playback-state user-modify-playback-state";
	private static final String FILE = "spotify.json";
	private static final int WAIT_MS = 5 * 60_000;
	private static final Gson GSON = new Gson();
	private static final SecureRandom RANDOM = new SecureRandom();

	/** What is kept. In a file of its own, so nobody gives it away with their settings. */
	private static final class Saved {
		String id = "";
		String refresh = "";
	}

	static volatile String accounts = "https://accounts.spotify.com";
	static volatile String api = "https://api.spotify.com";
	static volatile Consumer<String> browser = url -> Util.getPlatform().openUri(url);

	private static Saved saved;
	private static volatile String message = "";
	private static volatile ServerSocket waiting;
	private static String token = "";
	private static long tokenUntil;
	private static CompletableFuture<String> coming;

	private SpotifyKey() {
	}

	private static synchronized Saved saved() {
		if (saved == null) {
			saved = Config.readData(FILE, Saved.class);
			if (saved == null) saved = new Saved();
			if (saved.id == null) saved.id = "";
			if (saved.refresh == null) saved.refresh = "";
		}
		return saved;
	}

	private static synchronized void keep(String id, String refresh) {
		saved().id = id;
		saved().refresh = refresh;
		Config.write(Config.dir().resolve(FILE), saved);
	}

	public static String id() {
		return saved().id;
	}

	/** Another key needs another login. */
	public static void id(String id) {
		String clean = id.strip();
		if (clean.equals(id())) return;
		disconnect();
		keep(clean, "");
	}

	/** Whether Spotify let us in. */
	public static boolean on() {
		return !saved().refresh.isEmpty();
	}

	/** Whether the browser is open for it now. */
	public static boolean busy() {
		return waiting != null;
	}

	/** What went wrong, or an empty text. */
	public static String message() {
		return message;
	}

	static void message(String s) {
		message = s;
	}

	public static synchronized void disconnect() {
		cancel();
		token = "";
		tokenUntil = 0;
		coming = null;
		message = "";
		if (on()) keep(id(), "");
	}

	private static void cancel() {
		ServerSocket s = waiting;
		waiting = null;
		if (s == null) return;
		try {
			s.close();
		} catch (IOException e) {
			Skymochi.LOGGER.debug("Closing the login", e);
		}
	}

	// Logging in

	/** Opens the browser, where the player says yes, and waits for the answer. */
	public static void connect() {
		cancel();
		String id = id();
		if (!id.matches("[0-9a-zA-Z]{32}")) {
			message = "A Client ID has 32 letters and numbers";
			return;
		}
		message = "";
		String secret = random(48);
		String state = random(18);
		try {
			ServerSocket server = listen();
			waiting = server;
			String back = BACK.replace(":" + PORT, ":" + server.getLocalPort());
			Thread t = new Thread(() -> answer(server, id, secret, state, back), "SkyMochi Spotify login");
			t.setDaemon(true);
			t.start();
			browser.accept(accounts + "/authorize?" + form(Map.of("client_id", id, "response_type", "code", "redirect_uri", back, "state", state, "scope", RIGHTS,
				"code_challenge_method", "S256", "code_challenge", challenge(secret))));
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not wait for the Spotify login", e);
			message = "Could not start the login";
		}
	}

	private static ServerSocket listen() throws IOException {
		InetAddress here = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
		try {
			return new ServerSocket(PORT, 5, here);
		} catch (IOException e) {
			// Something else is there. Spotify takes any other port as long as the rest is the same.
			return new ServerSocket(0, 5, here);
		}
	}

	private static String random(int bytes) {
		byte[] b = new byte[bytes];
		RANDOM.nextBytes(b);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	static String challenge(String secret) {
		try {
			return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.US_ASCII)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String form(Map<String, String> values) {
		StringBuilder out = new StringBuilder();
		values.forEach((k, v) -> out.append(out.isEmpty() ? "" : "&").append(k).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8)));
		return out.toString();
	}

	private static void answer(ServerSocket server, String id, String secret, String state, String back) {
		long until = System.currentTimeMillis() + WAIT_MS;
		try (server) {
			while (waiting == server) {
				server.setSoTimeout((int) Math.max(1, until - System.currentTimeMillis()));
				try (Socket s = server.accept()) {
					s.setSoTimeout(5000);
					Map<String, String> q = query(firstLine(s.getInputStream()));
					// Browsers also ask for an icon, and only the answer to our own question counts.
					if (q == null || !state.equals(q.get("state"))) {
						reply(s, "404 Not Found", "Nothing here.");
						continue;
					}
					String problem = q.containsKey("code") ? trade(id, q.get("code"), secret, back) : "You didn't allow it on the Spotify page";
					message = problem;
					reply(s, "200 OK", problem.isEmpty() ? "SkyMochi is connected to Spotify. You can close this page and go back to Minecraft." : problem + ". Go back to Minecraft to try again.");
					return;
				} catch (SocketTimeoutException e) {
					if (System.currentTimeMillis() < until) continue;
					message = "The login took too long";
					return;
				}
			}
		} catch (IOException e) {
			// Closing it is how the player stops it.
			if (waiting == server) Skymochi.LOGGER.warn("The Spotify login stopped", e);
		} finally {
			if (waiting == server) waiting = null;
		}
	}

	private static String firstLine(InputStream in) throws IOException {
		StringBuilder line = new StringBuilder();
		for (int c = in.read(); c >= 0 && c != '\n' && line.length() < 4000; c = in.read()) line.append((char) c);
		return line.toString();
	}

	/** Reads "GET /callback?code=1&state=2 HTTP/1.1", or gives null for anything else. */
	static Map<String, String> query(String request) {
		String[] parts = request.strip().split(" ");
		if (parts.length < 2 || !parts[0].equals("GET") || !parts[1].startsWith("/callback?")) return null;
		Map<String, String> out = new HashMap<>();
		for (String pair : parts[1].substring("/callback?".length()).split("&")) {
			int i = pair.indexOf('=');
			try {
				if (i > 0) out.put(pair.substring(0, i), URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}
		return out;
	}

	private static void reply(Socket s, String status, String text) throws IOException {
		byte[] page = ("<!doctype html><meta charset=utf-8><title>SkyMochi</title><body style=\"font:18px sans-serif;background:#171320;color:#f3ecf7;display:grid;place-items:center;height:90vh\"><p>"
			+ text + "</p>").getBytes(StandardCharsets.UTF_8);
		s.getOutputStream().write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + page.length + "\r\nConnection: close\r\n\r\n")
			.getBytes(StandardCharsets.US_ASCII));
		s.getOutputStream().write(page);
		s.getOutputStream().flush();
	}

	/** Trades the code from the browser for the real thing. Gives back what went wrong, or an empty text. */
	private static String trade(String id, String code, String secret, String back) {
		try {
			HttpResponse<String> r = tokens(Map.of("grant_type", "authorization_code", "code", code, "redirect_uri", back, "client_id", id, "code_verifier", secret)).join();
			if (r.statusCode() == 200 && id.equals(id())) {
				take(r.body());
				return on() ? "" : "Spotify gave no answer that works";
			}
			Skymochi.LOGGER.warn("Spotify refused the login: HTTP {} {}", r.statusCode(), error(r.body()));
			return "Spotify refused this key";
		} catch (RuntimeException e) {
			Skymochi.LOGGER.warn("The Spotify login failed: {}", e.toString());
			return "Could not reach Spotify";
		}
	}

	// Tokens

	private static CompletableFuture<HttpResponse<String>> tokens(Map<String, String> values) {
		return Http.ask("POST", accounts + "/api/token", "Content-Type", "application/x-www-form-urlencoded", form(values));
	}

	private static String error(String body) {
		try {
			JsonObject o = GSON.fromJson(body, JsonObject.class);
			return o != null && o.get("error") != null && o.get("error").isJsonPrimitive() ? o.get("error").getAsString() : "";
		} catch (JsonParseException e) {
			return "";
		}
	}

	private static synchronized String take(String body) {
		JsonObject o = GSON.fromJson(body, JsonObject.class);
		token = o.get("access_token").getAsString();
		tokenUntil = System.currentTimeMillis() + o.get("expires_in").getAsLong() * 1000 - 60_000;
		// Sometimes there is a new one, and then the old one stops working.
		if (o.has("refresh_token")) keep(id(), o.get("refresh_token").getAsString());
		return token;
	}

	/** What goes with every question to Spotify. It lasts for an hour, after that this gets a new one. */
	static synchronized CompletableFuture<String> token() {
		if (System.currentTimeMillis() < tokenUntil) return CompletableFuture.completedFuture(token);
		if (coming != null && !coming.isDone()) return coming;
		String id = id();
		String refresh = saved().refresh;
		coming = tokens(Map.of("grant_type", "refresh_token", "refresh_token", refresh, "client_id", id)).thenApply(r -> {
			synchronized (SpotifyKey.class) {
				if (!refresh.equals(saved().refresh)) throw new IllegalStateException("Disconnected meanwhile");
				if (r.statusCode() == 200) return take(r.body());
				if (error(r.body()).equals("invalid_grant")) {
					// It ends after half a year, or when the player takes the permission back.
					disconnect();
					message = "The login ended. Connect again";
				}
				throw new IllegalStateException("HTTP " + r.statusCode() + " for a new token");
			}
		});
		return coming;
	}

	/** Spotify no longer takes the token we have. */
	static synchronized void stale() {
		tokenUntil = 0;
	}
}
