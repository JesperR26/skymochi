package dev.skymochi.core;

import dev.skymochi.Skymochi;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

/** Web requests off the game thread. Nothing about the player is sent beyond what is in the address and, for sharing cosmetics and Spotify, what is handed over here. */
public final class Http {
	private static HttpClient client;

	private Http() {
	}

	private static synchronized HttpClient client() {
		if (client == null) {
			client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL)
				.executor(Executors.newFixedThreadPool(2, r -> {
					Thread t = new Thread(r, "SkyMochi web");
					t.setDaemon(true);
					return t;
				})).build();
		}
		return client;
	}

	public static CompletableFuture<String> put(String url, String json) {
		return send(request(url).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(json)));
	}

	public static CompletableFuture<String> get(String url) {
		return send(request(url).GET());
	}

	/** Loads a small file. Gives null when there is none. */
	public static CompletableFuture<byte[]> getBytes(String url) {
		return client().sendAsync(request(url).GET().build(), HttpResponse.BodyHandlers.ofByteArray()).thenApply(r -> {
			if (r.statusCode() == 404) return null;
			if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
			return r.body();
		});
	}

	/** Gives back whatever the answer is, also when it is a refusal. */
	public static CompletableFuture<HttpResponse<String>> ask(String method, String url, String headerName, String header, String body) {
		return client().sendAsync(request(url).header(headerName, header).method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody()
			: HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private static HttpRequest.Builder request(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "SkyMochi/" + Skymochi.version())
			.header("Accept", "application/json");
	}

	private static CompletableFuture<String> send(HttpRequest.Builder req) {
		return client().sendAsync(req.build(), HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
			if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
			return r.body();
		});
	}
}
