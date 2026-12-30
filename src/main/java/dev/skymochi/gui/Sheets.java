package dev.skymochi.gui;

import dev.skymochi.Skymochi;
import dev.skymochi.gui.Pictures.Picture;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Pictures that are made while they are needed. They stay on the graphics card for as long as something draws them. */
public final class Sheets {
	private static final int MANY = 160;
	private static final long KEEP_MS = 20_000;
	/** One that was drawn just now can still be waiting for its turn. */
	private static final long IN_USE_MS = 250;

	private static final class Sheet {
		final Identifier id;
		long usedAt;

		Sheet(Identifier id) {
			this.id = id;
		}
	}

	/** The one that was not used for the longest time comes first. */
	private static final Map<Object, Sheet> ALL = new LinkedHashMap<>(16, 0.75F, true);
	private static int made;

	private Sheets() {
	}

	/** @param key says exactly what is on the picture. The same key gets the same picture back. */
	public static Identifier get(Object key, Supplier<Picture> make) {
		long time = System.currentTimeMillis();
		Sheet s = ALL.get(key);
		if (s == null) {
			tidy(time);
			s = new Sheet(Identifier.fromNamespaceAndPath(Skymochi.MOD_ID, "sheet/" + ++made));
			Minecraft.getInstance().getTextureManager().register(s.id, new Pictures.Smooth("SkyMochi sheet", make.get().toNative()));
			ALL.put(key, s);
		}
		s.usedAt = time;
		return s.id;
	}

	private static void tidy(long time) {
		Iterator<Sheet> all = ALL.values().iterator();
		while (all.hasNext()) {
			Sheet s = all.next();
			long idle = time - s.usedAt;
			if (idle < IN_USE_MS || idle < KEEP_MS && ALL.size() < MANY) return;
			Minecraft.getInstance().getTextureManager().release(s.id);
			all.remove();
		}
	}
}
