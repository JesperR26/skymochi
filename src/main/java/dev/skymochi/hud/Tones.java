package dev.skymochi.hud;

import dev.skymochi.config.Look;
import dev.skymochi.config.PlayerLook;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Palette;

/** The colors the music player has now, whatever they come from. */
public record Tones(int title, int text, int bar, int bar2, int lyric, int back, int back2, int border, int glow) {
	private static final int WHITE = 0xFFFFFFFF;

	public static Tones of(PlayerLook l, Palette p) {
		if (l.colors == PlayerLook.OWN) {
			return new Tones(solid(l.titleColor), solid(l.textColor), solid(l.barColor), solid(l.barColor2), solid(l.lyricColor), solid(l.backColor), solid(l.backColor2),
				solid(l.borderColor), solid(l.glowColor));
		}
		if (l.colors == PlayerLook.FROM_THEME) {
			Look m = Theme.look();
			int back = solid(m.hudBackground);
			return new Tones(solid(m.hudTitle), m.subtextOnHud(), solid(m.accent), solid(m.accent2), solid(m.hudText), back, Theme.lerpColor(back, solid(m.accent2), 0.3F),
				solid(m.accent), solid(m.accent2));
		}
		return new Tones(Theme.lerpColor(WHITE, p.main(), 0.1F), Theme.withAlpha(Theme.lerpColor(WHITE, p.main(), 0.25F), 205), p.main(), p.second(), WHITE, p.dark(), p.darker(),
			p.main(), p.second());
	}

	private static int solid(int color) {
		return 0xFF000000 | color;
	}

	Tones mix(Tones o, float t) {
		if (t >= 1) return o;
		return new Tones(Theme.lerpColor(title, o.title, t), Theme.lerpColor(text, o.text, t), Theme.lerpColor(bar, o.bar, t), Theme.lerpColor(bar2, o.bar2, t),
			Theme.lerpColor(lyric, o.lyric, t), Theme.lerpColor(back, o.back, t), Theme.lerpColor(back2, o.back2, t), Theme.lerpColor(border, o.border, t),
			Theme.lerpColor(glow, o.glow, t));
	}

	/** Makes these the player's own colors, to go on from there. */
	public void keep(PlayerLook l) {
		l.colors = PlayerLook.OWN;
		l.titleColor = title & 0xFFFFFF;
		l.textColor = text & 0xFFFFFF;
		l.barColor = bar & 0xFFFFFF;
		l.barColor2 = bar2 & 0xFFFFFF;
		l.lyricColor = lyric & 0xFFFFFF;
		l.backColor = back & 0xFFFFFF;
		l.backColor2 = back2 & 0xFFFFFF;
		l.borderColor = border & 0xFFFFFF;
		l.glowColor = glow & 0xFFFFFF;
	}
}
