package com.paymentqueue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Turns chat lines into payments. The patterns live in the config file, so if the server ever changes how
 * its payment messages look you can edit them without rebuilding the mod. Every pattern needs two named
 * groups: (?&lt;player&gt;...) and (?&lt;amount&gt;...).
 */
public final class PaymentParser {
	/** "$2.5M", "$ 340K", "$1,250" - the amount group is read by {@link Amounts#parse}. */
	public static final String AMOUNT =
			"\\$\\s?(?<amount>[0-9][0-9,]*(?:\\.[0-9]+)?\\s?[KkMmBbTt]?)(?![A-Za-z0-9])";
	private static final String PREFIX = "^(?:\\S{1,3}\\s+)?";
	private static final String RANK = "(?:\\[[^\\]]{1,16}\\]\\s*)?";
	private static final String NAME = "(?<player>[A-Za-z0-9_.*]{1,32})";

	/** "Steve paid you $1,000" */
	public static final String DEFAULT_INCOMING = PREFIX + RANK + NAME + "\\s+paid\\s+you\\s+" + AMOUNT;
	/** "You paid Steve $1,000" */
	public static final String DEFAULT_OUTGOING = PREFIX + "You\\s+paid\\s+" + RANK + NAME + "\\s+" + AMOUNT;

	private final List<Pattern> incoming = new ArrayList<>();
	private final List<Pattern> outgoing = new ArrayList<>();

	public void configure(List<String> incomingPatterns, List<String> outgoingPatterns) {
		incoming.clear();
		outgoing.clear();
		compileAll(incomingPatterns, incoming);
		compileAll(outgoingPatterns, outgoing);
	}

	private static void compileAll(List<String> source, List<Pattern> target) {
		if (source == null) {
			return;
		}
		for (String s : source) {
			if (s == null || s.isBlank()) {
				continue;
			}
			if (!s.contains("(?<player>") || !s.contains("(?<amount>")) {
				Log.LOGGER.warn("Ignoring pattern without (?<player>...) and (?<amount>...) groups: {}", s);
				continue;
			}
			try {
				target.add(Pattern.compile(s, Pattern.CASE_INSENSITIVE));
			} catch (PatternSyntaxException e) {
				Log.LOGGER.warn("Ignoring invalid pattern {}: {}", s, e.getDescription());
			}
		}
	}

	/** Returns the payment described by this chat line, or null if the line is not a payment. */
	public Payment parse(String raw, long now) {
		if (raw == null) {
			return null;
		}
		String line = clean(raw);
		if (line.isEmpty()) {
			return null;
		}
		for (Pattern p : outgoing) {
			Payment r = match(p, line, Payment.Direction.OUT, now);
			if (r != null) {
				return r;
			}
		}
		for (Pattern p : incoming) {
			Payment r = match(p, line, Payment.Direction.IN, now);
			if (r != null) {
				return r;
			}
		}
		return null;
	}

	private static Payment match(Pattern p, String line, Payment.Direction dir, long now) {
		Matcher m = p.matcher(line);
		if (!m.find()) {
			return null;
		}
		String player = m.group("player");
		String amountText = m.group("amount");
		if (player == null || amountText == null) {
			return null;
		}
		OptionalLong amount = Amounts.parse(amountText);
		if (amount.isEmpty() || amount.getAsLong() <= 0) {
			return null;
		}
		return new Payment(dir, player, amount.getAsLong(), now);
	}

	/** Drops legacy colour codes and odd spacing. */
	static String clean(String raw) {
		return raw.replaceAll("\u00a7.", "").replaceAll("[\\s\u00a0]+", " ").trim();
	}

	/** True for chat lines that look like a payment (used only for the debug list of unmatched lines). */
	public static boolean looksLikePayment(String line) {
		if (line == null) {
			return false;
		}
		String l = line.toLowerCase(Locale.ROOT);
		return l.indexOf('$') >= 0 && (l.contains("paid") || l.contains("pay") || l.contains("sent") || l.contains("received"));
	}
}
