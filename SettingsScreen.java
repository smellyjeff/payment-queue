package com.paymentqueue;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The settings screen (open it with the "Open Settings" key, \ by default). Built only from plain buttons so it
 * looks like the rest of the game. Every click saves immediately.
 */
public final class SettingsScreen extends Screen {
	private static final int PANEL_W = 320;
	private static final int CTRL_W = 150;
	private static final int ROW_H = 22;
	private static final int TOP = 58;
	private static final long[] MIN_AMOUNTS = {
			0L, 1_000L, 10_000L, 100_000L, 1_000_000L, 10_000_000L, 100_000_000L, 1_000_000_000L};
	private static final DateTimeFormatter DATE =
			DateTimeFormatter.ofPattern("MMM d HH:mm").withZone(ZoneId.systemDefault());

	private enum Tab {
		GENERAL("General"), BAR("Bar"), QUEUE("Queue"), ALERTS("Alerts"), HISTORY("History"), DEBUG("Debug");

		final String title;

		Tab(String title) {
			this.title = title;
		}
	}

	private enum Kind {
		TOGGLE, CYCLE, ACTION, STEPPER, INFO
	}

	private static final class Row {
		final Kind kind;
		final String label;
		Supplier<String> text = () -> "";
		BooleanSupplier on;
		Runnable click;
		Runnable decBig;
		Runnable decSmall;
		Runnable incSmall;
		Runnable incBig;
		String smallLabel = "1";
		String bigLabel = "10";
		IntSupplier swatch;
		int y;
		int valueX;
		int valueW;

		Row(Kind kind, String label) {
			this.kind = kind;
			this.label = label;
		}
	}

	private final Screen parent;
	private final Tab tab;
	private final int page;
	private final List<Row> rows = new ArrayList<>();
	private int rowsPerPage = 6;
	private int pages = 1;
	private int shownPage;

	public SettingsScreen(Screen parent) {
		this(parent, Tab.GENERAL, 0);
	}

	private SettingsScreen(Screen parent, Tab tab, int page) {
		super(Component.literal("Payment Queue"));
		this.parent = parent;
		this.tab = tab;
		this.page = Math.max(0, page);
	}

	private void open(Tab t, int p) {
		this.minecraft.setScreen(new SettingsScreen(this.parent, t, p));
	}

	/** Save and redraw the screen so every label shows the new value. */
	private void refresh() {
		Config.save();
		open(this.tab, this.shownPage);
	}

	@Override
	public void onClose() {
		Config.save();
		this.minecraft.setScreen(this.parent);
	}

	// ---- layout

	@Override
	protected void init() {
		this.rows.clear();
		buildRows();

		int left = (this.width - PANEL_W) / 2;
		int ctrlX = left + PANEL_W - CTRL_W;

		Tab[] tabs = Tab.values();
		int gap = 4;
		int tabW = (PANEL_W - gap * (tabs.length - 1)) / tabs.length;
		for (int i = 0; i < tabs.length; i++) {
			Tab t = tabs[i];
			Component label = t == this.tab
					? Component.literal(t.title).withStyle(ChatFormatting.YELLOW)
					: Component.literal(t.title);
			this.addRenderableWidget(Button.builder(label, b -> open(t, 0))
					.bounds(left + i * (tabW + gap), 24, tabW, 20).build());
		}

		this.rowsPerPage = Math.max(3, (this.height - TOP - 44) / ROW_H);
		this.pages = Math.max(1, (this.rows.size() + this.rowsPerPage - 1) / this.rowsPerPage);
		this.shownPage = Math.min(this.page, this.pages - 1);

		int first = this.shownPage * this.rowsPerPage;
		int last = Math.min(this.rows.size(), first + this.rowsPerPage);
		int y = TOP;
		for (int i = first; i < last; i++) {
			Row r = this.rows.get(i);
			r.y = y;
			layoutRow(r, ctrlX, y);
			y += ROW_H;
		}

		int bottom = this.height - 28;
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(this.width / 2 - 60, bottom, 120, 20).build());
		if (this.pages > 1) {
			this.addRenderableWidget(Button.builder(Component.literal("<"), b -> open(this.tab, this.shownPage - 1))
					.bounds(this.width / 2 - 90, bottom, 24, 20).build());
			this.addRenderableWidget(Button.builder(Component.literal(">"), b -> open(this.tab, this.shownPage + 1))
					.bounds(this.width / 2 + 66, bottom, 24, 20).build());
		}
	}

	private void layoutRow(Row r, int ctrlX, int y) {
		switch (r.kind) {
			case TOGGLE, CYCLE, ACTION -> {
				Component msg = r.kind == Kind.TOGGLE
						? Component.literal(r.text.get()).withStyle(r.on.getAsBoolean() ? ChatFormatting.GREEN : ChatFormatting.RED)
						: Component.literal(r.text.get());
				this.addRenderableWidget(Button.builder(msg, b -> r.click.run())
						.bounds(ctrlX, y, CTRL_W, 20).build());
			}
			case STEPPER -> {
				int big = r.decBig != null ? 28 : 0;
				int small = 22;
				int x = ctrlX;
				if (big > 0) {
					addStep(x, y, big, "-" + r.bigLabel, r.decBig);
					x += big;
				}
				addStep(x, y, small, "-" + r.smallLabel, r.decSmall);
				x += small;
				int valueW = CTRL_W - 2 * (big + small);
				r.valueX = x;
				r.valueW = valueW;
				x += valueW;
				addStep(x, y, small, "+" + r.smallLabel, r.incSmall);
				x += small;
				if (big > 0) {
					addStep(x, y, big, "+" + r.bigLabel, r.incBig);
				}
			}
			case INFO -> {
				// text only, drawn in render()
			}
		}
	}

	private void addStep(int x, int y, int w, String label, Runnable action) {
		this.addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
				.bounds(x, y, w, 20).build());
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);

		int left = (this.width - PANEL_W) / 2;
		int ctrlX = left + PANEL_W - CTRL_W;
		g.drawString(this.font, "Payment Queue", left, 10, 0xFFFFFFFF, true);
		String sub = "Settings";
		g.drawString(this.font, sub, left + PANEL_W - this.font.width(sub), 10, 0xFF888888, false);
		g.fill(left, 47, left + PANEL_W, 48, 0x33FFFFFF);

		int first = this.shownPage * this.rowsPerPage;
		int last = Math.min(this.rows.size(), first + this.rowsPerPage);
		for (int i = first; i < last; i++) {
			Row r = this.rows.get(i);
			int ty = r.y + 6;
			if (r.kind == Kind.INFO) {
				boolean bright = r.on != null && r.on.getAsBoolean();
				g.drawString(this.font, r.label, left, ty, bright ? 0xFFFFFFFF : 0xFFAAAAAA, false);
				continue;
			}
			g.drawString(this.font, r.label, left, ty, 0xFFDDDDDD, false);
			if (r.swatch != null) {
				g.fill(ctrlX - 17, r.y + 4, ctrlX - 5, r.y + 16, 0xFF000000);
				g.fill(ctrlX - 16, r.y + 5, ctrlX - 6, r.y + 15, Colors.opaque(r.swatch.getAsInt()));
			}
			if (r.kind == Kind.STEPPER) {
				String t = r.text.get();
				g.drawString(this.font, t, r.valueX + (r.valueW - this.font.width(t)) / 2, ty, 0xFFFFFFFF, false);
			}
		}
		if (this.pages > 1) {
			String p = "Page " + (this.shownPage + 1) + " / " + this.pages;
			g.drawString(this.font, p, (this.width - this.font.width(p)) / 2, this.height - 40, 0xFF888888, false);
		}
	}

	// ---- row factories

	private Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
		Row r = new Row(Kind.TOGGLE, label);
		r.on = get;
		r.text = () -> get.getAsBoolean() ? "ON" : "OFF";
		r.click = () -> {
			set.accept(!get.getAsBoolean());
			refresh();
		};
		return r;
	}

	private Row cycle(String label, Supplier<String> text, Runnable next) {
		Row r = new Row(Kind.CYCLE, label);
		r.text = text;
		r.click = () -> {
			next.run();
			refresh();
		};
		return r;
	}

	private Row action(String label, String buttonText, Runnable run) {
		Row r = new Row(Kind.ACTION, label);
		r.text = () -> buttonText;
		r.click = () -> {
			run.run();
			refresh();
		};
		return r;
	}

	private Row info(String text, boolean bright) {
		Row r = new Row(Kind.INFO, text);
		r.on = () -> bright;
		return r;
	}

	/** big == 0 means no big-step buttons. */
	private Row stepper(String label, IntSupplier get, IntConsumer set, int min, int max, int small, int big,
			IntFunction<String> format) {
		Row r = new Row(Kind.STEPPER, label);
		r.text = () -> format.apply(get.getAsInt());
		r.smallLabel = String.valueOf(small);
		r.bigLabel = String.valueOf(big);
		r.decSmall = () -> {
			set.accept(Config.clamp(get.getAsInt() - small, min, max));
			refresh();
		};
		r.incSmall = () -> {
			set.accept(Config.clamp(get.getAsInt() + small, min, max));
			refresh();
		};
		if (big > 0) {
			r.decBig = () -> {
				set.accept(Config.clamp(get.getAsInt() - big, min, max));
				refresh();
			};
			r.incBig = () -> {
				set.accept(Config.clamp(get.getAsInt() + big, min, max));
				refresh();
			};
		}
		return r;
	}

	private Row color(String label, Supplier<String> get, Consumer<String> set, int fallback) {
		Row r = new Row(Kind.CYCLE, label);
		r.text = () -> Colors.name(get.get());
		r.swatch = () -> Colors.rgb(get.get(), fallback);
		r.click = () -> {
			set.accept(Colors.next(get.get()));
			refresh();
		};
		return r;
	}

	private Row anchor(String label, Supplier<Config.Anchor> get, Consumer<Config.Anchor> set) {
		Row r = new Row(Kind.CYCLE, label);
		r.text = () -> get.get().label();
		r.click = () -> {
			set.accept(get.get().next());
			refresh();
		};
		return r;
	}

	// ---- the tabs

	private void buildRows() {
		Config c = Config.get();
		switch (this.tab) {
			case GENERAL -> {
				this.rows.add(toggle("Tracking", () -> c.tracking, v -> c.tracking = v));
				this.rows.add(cycle("Number style",
						() -> c.numberStyle == Config.NumberStyle.SHORT ? "Short (1.25M)" : "Full (1,250,000)",
						() -> c.numberStyle = c.numberStyle == Config.NumberStyle.SHORT
								? Config.NumberStyle.FULL : Config.NumberStyle.SHORT));
				this.rows.add(cycle("Currency symbol",
						() -> c.currencySymbol.isEmpty() ? "None" : c.currencySymbol,
						() -> c.currencySymbol = c.currencySymbol.equals("$") ? "" : "$"));
				this.rows.add(action("Session", "Reset session", Tracker::resetSession));
				this.rows.add(action("Payment queue", "Clear queue", Tracker::clearQueue));
				this.rows.add(action("Config file", "Reload from disk", () -> {
					Config.reload();
					Tracker.reloadPatterns();
				}));
			}
			case BAR -> {
				Config.Bar b = c.bar;
				this.rows.add(toggle("Show session bar", () -> b.enabled, v -> b.enabled = v));
				this.rows.add(anchor("Position", () -> b.anchor, a -> b.anchor = a));
				this.rows.add(stepper("Offset X", () -> b.offsetX, v -> b.offsetX = v, -1000, 1000, 1, 10, v -> v + " px"));
				this.rows.add(stepper("Offset Y", () -> b.offsetY, v -> b.offsetY = v, -1000, 1000, 1, 10, v -> v + " px"));
				this.rows.add(stepper("Scale", () -> b.scalePercent, v -> b.scalePercent = v, 50, 300, 5, 25, v -> v + "%"));
				this.rows.add(stepper("Opacity", () -> b.opacityPercent, v -> b.opacityPercent = v, 0, 100, 5, 20, v -> v + "%"));
				this.rows.add(toggle("Show label", () -> b.showLabel, v -> b.showLabel = v));
				this.rows.add(toggle("Show payment count", () -> b.showCount, v -> b.showCount = v));
				this.rows.add(toggle("Show session time", () -> b.showTime, v -> b.showTime = v));
				this.rows.add(toggle("Accent line", () -> b.accentLine, v -> b.accentLine = v));
				this.rows.add(color("Profit color", () -> b.profitColor, v -> b.profitColor = v, 0x55FF55));
				this.rows.add(color("Loss color", () -> b.lossColor, v -> b.lossColor = v, 0xFF5555));
				this.rows.add(color("Text color", () -> b.textColor, v -> b.textColor = v, 0xFFFFFF));
				this.rows.add(color("Secondary text color", () -> b.mutedColor, v -> b.mutedColor = v, 0xAAAAAA));
				this.rows.add(color("Background color", () -> b.backgroundColor, v -> b.backgroundColor = v, 0x000000));
			}
			case QUEUE -> {
				Config.Queue q = c.queue;
				this.rows.add(toggle("Show queue box", () -> q.enabled, v -> q.enabled = v));
				this.rows.add(anchor("Position", () -> q.anchor, a -> q.anchor = a));
				this.rows.add(stepper("Offset X", () -> q.offsetX, v -> q.offsetX = v, -1000, 1000, 1, 10, v -> v + " px"));
				this.rows.add(stepper("Offset Y", () -> q.offsetY, v -> q.offsetY = v, -1000, 1000, 1, 10, v -> v + " px"));
				this.rows.add(stepper("Scale", () -> q.scalePercent, v -> q.scalePercent = v, 50, 300, 5, 25, v -> v + "%"));
				this.rows.add(stepper("Opacity", () -> q.opacityPercent, v -> q.opacityPercent = v, 0, 100, 5, 20, v -> v + "%"));
				this.rows.add(stepper("Rows shown", () -> q.maxRows, v -> q.maxRows = v, 1, 15, 1, 0, String::valueOf));
				this.rows.add(cycle("Queue contains", () -> includeLabel(q.include), () -> q.include = nextInclude(q.include)));
				this.rows.add(cycle("Minimum amount", () -> q.minAmount <= 0 ? "None" : Amounts.formatMoney(q.minAmount, c, false),
						() -> q.minAmount = nextMin(q.minAmount)));
				this.rows.add(toggle("Show header", () -> q.showHeader, v -> q.showHeader = v));
				this.rows.add(toggle("Show finished payments", () -> q.showDone, v -> q.showDone = v));
				this.rows.add(stepper("Finished rows", () -> q.doneRows, v -> q.doneRows = v, 0, 5, 1, 0, String::valueOf));
				this.rows.add(toggle("Show payment age", () -> q.showAge, v -> q.showAge = v));
				this.rows.add(color("Highlight color", () -> q.accentColor, v -> q.accentColor = v, 0xFFAA00));
				this.rows.add(color("Incoming amount color", () -> q.incomingColor, v -> q.incomingColor = v, 0x55FF55));
				this.rows.add(color("Outgoing amount color", () -> q.outgoingColor, v -> q.outgoingColor = v, 0xFF5555));
				this.rows.add(color("Text color", () -> q.textColor, v -> q.textColor = v, 0xFFFFFF));
				this.rows.add(color("Background color", () -> q.backgroundColor, v -> q.backgroundColor = v, 0x000000));
			}
			case ALERTS -> {
				Config.Alerts a = c.alerts;
				this.rows.add(toggle("Losing streak alert", () -> a.streakEnabled, v -> a.streakEnabled = v));
				this.rows.add(stepper("Alert after", () -> a.streakThreshold, v -> a.streakThreshold = v, 2, 100, 1, 5, v -> v + " in a row"));
				this.rows.add(stepper("Show for", () -> a.durationSeconds, v -> a.durationSeconds = v, 1, 60, 1, 5, v -> v + " s"));
				this.rows.add(stepper("Alert height", () -> a.offsetY, v -> a.offsetY = v, 0, 1000, 1, 10, v -> v + " px"));
				this.rows.add(color("Alert color", () -> a.color, v -> a.color = v, 0xFF5555));
			}
			case HISTORY -> {
				this.rows.add(info("Now: " + summary(c, Tracker.session), true));
				int shown = 0;
				for (Session s : Tracker.history) {
					if (shown++ >= 20) {
						break;
					}
					this.rows.add(info(summary(c, s), false));
				}
				if (Tracker.history.isEmpty()) {
					this.rows.add(info("No finished sessions yet. Use Reset session to finish one.", false));
				}
				this.rows.add(action("Past sessions", "Clear history", Tracker::clearHistory));
			}
			case DEBUG -> {
				this.rows.add(toggle("List unmatched pay lines", () -> c.debugUnmatched, v -> c.debugUnmatched = v));
				this.rows.add(info("Chat lines that look like payments but match no pattern show up here", false));
				this.rows.add(info("(and in logs/latest.log). Patterns are in config/paymentqueue.json.", false));
				for (String line : Tracker.unmatched) {
					this.rows.add(info(shorten(line), true));
				}
				this.rows.add(action("Unmatched lines", "Clear list", Tracker::clearUnmatched));
			}
		}
	}

	private static String summary(Config c, Session s) {
		String when = s.startTime > 0 ? DATE.format(Instant.ofEpochMilli(s.startTime)) : "-";
		long end = s.endTime > 0 ? s.endTime : System.currentTimeMillis();
		String duration = s.startTime > 0 ? Amounts.duration(end - s.startTime) : "0s";
		return when + "   " + Amounts.formatMoney(s.net(), c, true) + "   "
				+ s.countIn + " in / " + s.countOut + " out   " + duration;
	}

	private static String shorten(String line) {
		return line.length() > 50 ? line.substring(0, 47) + "..." : line;
	}

	private static String includeLabel(Config.Include i) {
		return switch (i) {
			case INCOMING -> "Incoming payments";
			case OUTGOING -> "Outgoing payments";
			case BOTH -> "Both";
		};
	}

	private static Config.Include nextInclude(Config.Include i) {
		return switch (i) {
			case INCOMING -> Config.Include.OUTGOING;
			case OUTGOING -> Config.Include.BOTH;
			case BOTH -> Config.Include.INCOMING;
		};
	}

	private static long nextMin(long current) {
		for (long m : MIN_AMOUNTS) {
			if (m > current) {
				return m;
			}
		}
		return 0L;
	}
}
