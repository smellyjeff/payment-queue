package com.paymentqueue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All settings. Saved as config/paymentqueue.json, and every value can also be edited by hand there. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();
	private static Path file;

	public enum NumberStyle {
		SHORT, FULL
	}

	public enum Include {
		INCOMING, OUTGOING, BOTH
	}

	/** Where a box sits on the screen. Offsets are the distance from the anchored edge (from the middle for centred anchors). */
	public enum Anchor {
		TOP_LEFT(0, 0), TOP_CENTER(1, 0), TOP_RIGHT(2, 0),
		MIDDLE_LEFT(0, 1), CENTER(1, 1), MIDDLE_RIGHT(2, 1),
		BOTTOM_LEFT(0, 2), BOTTOM_CENTER(1, 2), BOTTOM_RIGHT(2, 2);

		/** 0 = left, 1 = centre, 2 = right */
		public final int h;
		/** 0 = top, 1 = middle, 2 = bottom */
		public final int v;

		Anchor(int h, int v) {
			this.h = h;
			this.v = v;
		}

		public Anchor next() {
			Anchor[] all = values();
			return all[(ordinal() + 1) % all.length];
		}

		public String label() {
			String s = name().toLowerCase(Locale.ROOT).replace('_', ' ');
			return Character.toUpperCase(s.charAt(0)) + s.substring(1);
		}
	}

	// ---- general
	public boolean tracking = true;
	public NumberStyle numberStyle = NumberStyle.SHORT;
	public String currencySymbol = "$";
	/** Remember chat lines that look like payments but do not match any pattern (shown on the Debug tab). */
	public boolean debugUnmatched = false;

	public Bar bar = new Bar();
	public Queue queue = new Queue();
	public Alerts alerts = new Alerts();
	public Patterns patterns = new Patterns();

	public static final class Bar {
		public boolean enabled = true;
		public Anchor anchor = Anchor.TOP_CENTER;
		public int offsetX = 0;
		public int offsetY = 6;
		public int scalePercent = 100;
		public int opacityPercent = 55;
		public boolean showLabel = true;
		public String label = "Session";
		public boolean showCount = true;
		public boolean showTime = false;
		public boolean accentLine = true;
		public String textColor = "#FFFFFF";
		public String mutedColor = "#AAAAAA";
		public String profitColor = "#55FF55";
		public String lossColor = "#FF5555";
		public String backgroundColor = "#000000";

		void sanitize() {
			if (anchor == null) anchor = Anchor.TOP_CENTER;
			if (label == null) label = "Session";
			offsetX = clamp(offsetX, -1000, 1000);
			offsetY = clamp(offsetY, -1000, 1000);
			scalePercent = clamp(scalePercent, 50, 300);
			opacityPercent = clamp(opacityPercent, 0, 100);
		}
	}

	public static final class Queue {
		/** Off by default: switch it on in the settings screen. */
		public boolean enabled = false;
		public Anchor anchor = Anchor.MIDDLE_RIGHT;
		public int offsetX = 6;
		public int offsetY = 0;
		public int scalePercent = 100;
		public int opacityPercent = 55;
		public int maxRows = 5;
		public Include include = Include.INCOMING;
		/** Payments smaller than this are not queued. */
		public long minAmount = 0;
		public boolean showHeader = true;
		public String title = "Payment Queue";
		public boolean showDone = true;
		public int doneRows = 1;
		public boolean showAge = false;
		public String accentColor = "#FFAA00";
		public String incomingColor = "#55FF55";
		public String outgoingColor = "#FF5555";
		public String textColor = "#FFFFFF";
		public String mutedColor = "#888888";
		public String backgroundColor = "#000000";

		void sanitize() {
			if (anchor == null) anchor = Anchor.MIDDLE_RIGHT;
			if (include == null) include = Include.INCOMING;
			if (title == null) title = "Payment Queue";
			offsetX = clamp(offsetX, -1000, 1000);
			offsetY = clamp(offsetY, -1000, 1000);
			scalePercent = clamp(scalePercent, 50, 300);
			opacityPercent = clamp(opacityPercent, 0, 100);
			maxRows = clamp(maxRows, 1, 15);
			doneRows = clamp(doneRows, 0, 5);
			if (minAmount < 0) minAmount = 0;
		}
	}

	public static final class Alerts {
		public boolean streakEnabled = true;
		/** Alert when you have sent this many payments in a row without receiving one. */
		public int streakThreshold = 5;
		public int durationSeconds = 6;
		public int offsetY = 34;
		public String color = "#FF5555";

		void sanitize() {
			streakThreshold = clamp(streakThreshold, 2, 100);
			durationSeconds = clamp(durationSeconds, 1, 60);
			offsetY = clamp(offsetY, 0, 1000);
		}
	}

	public static final class Patterns {
		public List<String> incoming = new ArrayList<>(List.of(PaymentParser.DEFAULT_INCOMING));
		public List<String> outgoing = new ArrayList<>(List.of(PaymentParser.DEFAULT_OUTGOING));
	}

	static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private void sanitize() {
		if (numberStyle == null) numberStyle = NumberStyle.SHORT;
		if (currencySymbol == null) currencySymbol = "$";
		if (bar == null) bar = new Bar();
		if (queue == null) queue = new Queue();
		if (alerts == null) alerts = new Alerts();
		if (patterns == null) patterns = new Patterns();
		if (patterns.incoming == null) patterns.incoming = new ArrayList<>(List.of(PaymentParser.DEFAULT_INCOMING));
		if (patterns.outgoing == null) patterns.outgoing = new ArrayList<>(List.of(PaymentParser.DEFAULT_OUTGOING));
		bar.sanitize();
		queue.sanitize();
		alerts.sanitize();
	}

	public static Config get() {
		return instance;
	}

	public static void load(Path dir) {
		file = dir.resolve("paymentqueue.json");
		Config loaded = null;
		if (Files.exists(file)) {
			try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(r, Config.class);
			} catch (Exception e) {
				Log.LOGGER.warn("Could not read {} ({}). Using defaults; the old file is kept as paymentqueue.json.broken", file, e.toString());
				try {
					Files.copy(file, file.resolveSibling("paymentqueue.json.broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// nothing more we can do
				}
			}
		}
		instance = loaded != null ? loaded : new Config();
		instance.sanitize();
		save();
	}

	/** Re-reads the config file from disk. */
	public static void reload() {
		if (file != null) {
			load(file.getParent());
		}
	}

	public static void save() {
		if (file == null) {
			return;
		}
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(instance), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Log.LOGGER.warn("Could not save {}: {}", file, e.toString());
		}
	}
}
