package dev.skymochi.core;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Loads the JSON tables packed in the jar. */
public final class Resources {
	private Resources() {
	}

	public static <T> T load(String name, TypeToken<T> type) {
		String path = "/assets/skymochi/data/" + name;
		try (InputStream in = Resources.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("Missing " + path);
			try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return new Gson().fromJson(r, type.getType());
			}
		} catch (java.io.IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
