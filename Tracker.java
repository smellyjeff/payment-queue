package com.paymentqueue;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** The live state: current session, payment queue, finished sessions, and the streak alert. */
public final class Tracker {
	private static final int MAX_HISTORY = 30;
	private static final int MAX_UNMATCHED = 8;
	private static final Gson GSON = new Gson();
	private static final PaymentParser PARSER = new PaymentParser();

	public static Session session = new Session();
	public static final PayQueue queue = new PayQueue();
	public static final List<Session> history = new ArrayList<>();
	/** Newest first. Only filled while the debug option is on. */
	public static final Deque<String> unmatched = new ArrayDeque<>();
	public static String alertText;
	public static long alertUntil;

	private static Path dataFile;

	/** What gets written to config/paymentqueue-data.json so a restart does not lose your session or queue. */
	private static final class Data {
		Session session;
		List<Session> history;
		List<Payment> queue;
		int cursor;
	}

	private Tracker() {
	}

	public static void init(Path configDir) {
		dataFile = configDir.resolve("paymentqueue-data.json");
		reloadPatterns();
		loadData();
	}

	public static void reloadPatterns() {
		Config c = Config.get();
		PARSER.configure(c.patterns.incoming, c.patterns.outgoing);
	}

	/** Called for every chat/system line the client receives. */
	public static void onMessage(String line) {
		Config c = Config.get();
		if (!c.tracking || line == null) {
			return;
		}
		long now = System.currentTimeMillis();
		Payment p = PARSER.parse(line, now);
		if (p == null) {
			if (c.debugUnmatched && PaymentParser.looksLikePayment(line)) {
				remember(line);
			}
			return;
		}

		session.add(p);

		boolean queued = switch (c.queue.include) {
			case INCOMING -> p.direction == Payment.Direction.IN;
			case OUTGOING -> p.direction == Payment.Direction.OUT;
			case BOTH -> true;
		};
		if (queued && p.amount >= c.queue.minAmount) {
			queue.add(p);
		}

		if (p.direction == Payment.Direction.IN) {
			alertText = null;
		} else if (c.alerts.streakEnabled && session.sendStreak >= c.alerts.streakThreshold) {
			alertText = "Losing streak: " + session.sendStreak + " in a row";
			alertUntil = now + c.alerts.durationSeconds * 1000L;
		}
		save();
	}

	/**
	 * Lines that arrive as player chat are never counted as payments (anyone could type one). They are only listed
	 * on the Debug tab, so you can tell if a server sends its payment messages that way.
	 */
	public static void onPlayerChatLine(String line) {
		Config c = Config.get();
		if (c.tracking && c.debugUnmatched && PaymentParser.looksLikePayment(line)) {
			remember("[player chat] " + line);
		}
	}

	private static void remember(String line) {
		unmatched.addFirst(line);
		while (unmatched.size() > MAX_UNMATCHED) {
			unmatched.removeLast();
		}
		Log.LOGGER.info("Unmatched payment-like line: {}", line);
	}

	// ---- actions (keybinds and the settings screen)

	public static void next() {
		if (queue.next()) {
			save();
		}
	}

	public static void previous() {
		if (queue.previous()) {
			save();
		}
	}

	public static void clearQueue() {
		queue.clear();
		save();
	}

	/** Archives the current session into the history and starts a fresh one. */
	public static void resetSession() {
		if (session.startTime != 0) {
			session.endTime = System.currentTimeMillis();
			history.add(0, session);
			while (history.size() > MAX_HISTORY) {
				history.remove(history.size() - 1);
			}
		}
		session = new Session();
		alertText = null;
		save();
	}

	public static void clearHistory() {
		history.clear();
		save();
	}

	public static void clearUnmatched() {
		unmatched.clear();
	}

	// ---- saving and loading

	private static void save() {
		if (dataFile == null) {
			return;
		}
		Data d = new Data();
		d.session = session;
		d.history = new ArrayList<>(history);
		d.queue = new ArrayList<>(queue.items);
		d.cursor = queue.cursor;
		try {
			Files.createDirectories(dataFile.getParent());
			Files.writeString(dataFile, GSON.toJson(d), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Log.LOGGER.warn("Could not save {}: {}", dataFile, e.toString());
		}
	}

	private static void loadData() {
		if (dataFile == null || !Files.exists(dataFile)) {
			return;
		}
		try (Reader r = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
			Data d = GSON.fromJson(r, Data.class);
			if (d == null) {
				return;
			}
			session = d.session != null ? d.session : new Session();
			history.clear();
			if (d.history != null) {
				history.addAll(d.history);
			}
			queue.restore(d.queue, d.cursor);
		} catch (Exception e) {
			Log.LOGGER.warn("Could not read {} ({}). Starting fresh.", dataFile, e.toString());
		}
	}
}
