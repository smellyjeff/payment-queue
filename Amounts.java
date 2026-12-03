package com.paymentqueue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reading and showing money amounts such as 1,500 / 2.5M / 340K. */
public final class Amounts {
	private static final Pattern NUMBER = Pattern.compile(
			"^\\$?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kmbt])?$", Pattern.CASE_INSENSITIVE);
	private static final String[] UNITS = {"", "K", "M", "B", "T"};
	private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

	private Amounts() {
	}

	/** "1,250", "$2.5M", "340k" ... to a whole number. Empty if the text is not an amount. */
	public static OptionalLong parse(String text) {
		if (text == null) {
			return OptionalLong.empty();
		}
		Matcher m = NUMBER.matcher(text.trim());
		if (!m.matches()) {
			return OptionalLong.empty();
		}
		try {
			BigDecimal v = new BigDecimal(m.group(1).replace(",", ""));
			String suffix = m.group(2);
			if (suffix != null) {
				v = v.multiply(multiplier(suffix.charAt(0)));
			}
			return OptionalLong.of(v.setScale(0, RoundingMode.HALF_UP).longValueExact());
		} catch (ArithmeticException | NumberFormatException e) {
			return OptionalLong.empty();
		}
	}

	private static BigDecimal multiplier(char c) {
		switch (Character.toLowerCase(c)) {
			case 'k':
				return BigDecimal.valueOf(1_000L);
			case 'm':
				return BigDecimal.valueOf(1_000_000L);
			case 'b':
				return BigDecimal.valueOf(1_000_000_000L);
			default:
				return BigDecimal.valueOf(1_000_000_000_000L);
		}
	}

	/** 1250000 -> "1.25M" (short) or "1,250,000" (full). Negative numbers get a leading minus. */
	public static String formatNumber(long value, boolean shortForm) {
		long abs = Math.abs(value);
		String body;
		if (!shortForm) {
			body = String.format(Locale.US, "%,d", abs);
		} else {
			BigDecimal v = BigDecimal.valueOf(abs);
			int unit = 0;
			while (unit < UNITS.length - 1 && v.compareTo(THOUSAND) >= 0) {
				v = v.divide(THOUSAND);
				unit++;
			}
			v = v.setScale(2, RoundingMode.HALF_UP);
			if (unit < UNITS.length - 1 && v.compareTo(THOUSAND) >= 0) {
				v = v.divide(THOUSAND).setScale(2, RoundingMode.HALF_UP);
				unit++;
			}
			body = v.stripTrailingZeros().toPlainString() + UNITS[unit];
		}
		return (value < 0 ? "-" : "") + body;
	}

	/** Amount with the currency symbol, e.g. "-$300K" or "+$1.25M". */
	public static String formatMoney(long value, Config cfg, boolean forceSign) {
		String sign = value < 0 ? "-" : (forceSign && value > 0 ? "+" : "");
		String symbol = cfg.currencySymbol == null ? "" : cfg.currencySymbol;
		return sign + symbol + formatNumber(Math.abs(value), cfg.numberStyle == Config.NumberStyle.SHORT);
	}

	public static String duration(long millis) {
		long s = Math.max(0, millis / 1000);
		long h = s / 3600;
		long m = (s % 3600) / 60;
		if (h > 0) {
			return h + "h " + (m < 10 ? "0" : "") + m + "m";
		}
		if (m > 0) {
			return m + "m";
		}
		return s + "s";
	}

	public static String age(long millis) {
		long s = Math.max(0, millis / 1000);
		if (s < 60) {
			return s + "s";
		}
		if (s < 3600) {
			return (s / 60) + "m";
		}
		return (s / 3600) + "h";
	}
}
