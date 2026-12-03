package com.paymentqueue;

import java.util.List;

/** Colour helpers. Colours are stored in the config as "#RRGGBB" text so they are easy to edit by hand. */
public final class Colors {
	public record Named(String name, String hex) {
	}

	/** Colours the settings screen cycles through. Any other "#RRGGBB" value can be typed into the config file. */
	public static final List<Named> PALETTE = List.of(
			new Named("White", "#FFFFFF"),
			new Named("Light gray", "#BBBBBB"),
			new Named("Gray", "#888888"),
			new Named("Green", "#55FF55"),
			new Named("Dark green", "#00AA00"),
			new Named("Red", "#FF5555"),
			new Named("Dark red", "#AA0000"),
			new Named("Yellow", "#FFFF55"),
			new Named("Gold", "#FFAA00"),
			new Named("Orange", "#FF8800"),
			new Named("Aqua", "#55FFFF"),
			new Named("Blue", "#5555FF"),
			new Named("Pink", "#FF55FF"),
			new Named("Purple", "#AA55FF"),
			new Named("Black", "#000000"));

	private Colors() {
	}

	/** Parses "#RRGGBB" (the # is optional). Returns the fallback if the text is not a valid colour. */
	public static int rgb(String hex, int fallback) {
		if (hex == null) {
			return fallback;
		}
		String h = hex.trim();
		if (h.startsWith("#")) {
			h = h.substring(1);
		}
		if (h.length() != 6) {
			return fallback;
		}
		try {
			return Integer.parseInt(h, 16) & 0xFFFFFF;
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static int argb(int rgb, int alpha) {
		int a = Math.max(0, Math.min(255, alpha));
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	public static int opaque(int rgb) {
		return 0xFF000000 | (rgb & 0xFFFFFF);
	}

	public static int alphaFromPercent(int percent) {
		return Math.round(Math.max(0, Math.min(100, percent)) * 255f / 100f);
	}

	public static String name(String hex) {
		String cur = hex == null ? "" : hex.trim();
		for (Named n : PALETTE) {
			if (n.hex().equalsIgnoreCase(cur)) {
				return n.name();
			}
		}
		return "Custom";
	}

	/** The palette colour after the given one (or the first one if the current colour is custom). */
	public static String next(String hex) {
		String cur = hex == null ? "" : hex.trim();
		for (int i = 0; i < PALETTE.size(); i++) {
			if (PALETTE.get(i).hex().equalsIgnoreCase(cur)) {
				return PALETTE.get((i + 1) % PALETTE.size()).hex();
			}
		}
		return PALETTE.get(0).hex();
	}
}
