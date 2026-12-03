package com.paymentqueue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/** Draws the session bar, the payment queue box and the streak alert. */
public final class Hud {
	private static final int PAD_X = 5;
	private static final int PAD_Y = 3;

	private record Seg(String text, int color) {
	}

	private enum RowKind {
		DONE, CURRENT, PENDING
	}

	private record QueueRow(RowKind kind, String name, String age, String amount, int amountColor) {
	}

	private Hud() {
	}

	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		Config c = Config.get();
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		long now = System.currentTimeMillis();

		if (c.bar.enabled) {
			drawBar(g, font, c, sw, sh, now);
		}
		if (c.queue.enabled) {
			drawQueue(g, font, c, sw, sh, now);
		}
		drawAlert(g, font, c, sw, now);
	}

	// ---- session bar

	private static void drawBar(GuiGraphics g, Font font, Config c, int sw, int sh, long now) {
		Config.Bar b = c.bar;
		Session s = Tracker.session;
		long net = s.net();
		int profit = Colors.rgb(b.profitColor, 0x55FF55);
		int loss = Colors.rgb(b.lossColor, 0xFF5555);
		int text = Colors.rgb(b.textColor, 0xFFFFFF);
		int muted = Colors.rgb(b.mutedColor, 0xAAAAAA);
		int netColor = net > 0 ? profit : net < 0 ? loss : text;

		List<Seg> segs = new ArrayList<>();
		if (b.showLabel && b.label != null && !b.label.isEmpty()) {
			segs.add(new Seg(b.label, muted));
		}
		segs.add(new Seg(Amounts.formatMoney(net, c, true), netColor));
		if (b.showCount) {
			segs.add(new Seg(s.count() + (s.count() == 1 ? " payment" : " payments"), muted));
		}
		if (b.showTime && s.startTime > 0) {
			segs.add(new Seg(Amounts.duration(now - s.startTime), muted));
		}

		int gap = 7;
		int textW = gap * (segs.size() - 1);
		for (Seg seg : segs) {
			textW += font.width(seg.text());
		}
		int w = textW + PAD_X * 2;
		int h = font.lineHeight + PAD_Y * 2 + (b.accentLine ? 1 : 0);

		float scale = b.scalePercent / 100f;
		float[] pos = place(b.anchor, sw, sh, w * scale, h * scale, b.offsetX, b.offsetY);
		int bg = Colors.argb(Colors.rgb(b.backgroundColor, 0x000000), Colors.alphaFromPercent(b.opacityPercent));

		begin(g, pos[0], pos[1], scale);
		g.fill(0, 0, w, h, bg);
		if (b.accentLine) {
			g.fill(0, h - 1, w, h, Colors.opaque(netColor));
		}
		int x = PAD_X;
		for (Seg seg : segs) {
			g.drawString(font, seg.text(), x, PAD_Y, Colors.opaque(seg.color()), true);
			x += font.width(seg.text()) + gap;
		}
		end(g);
	}

	// ---- payment queue box

	private static QueueRow queueRow(Config c, Payment p, RowKind kind, long now) {
		Config.Queue q = c.queue;
		boolean signed = q.include == Config.Include.BOTH;
		String sign = signed ? (p.direction == Payment.Direction.IN ? "+" : "-") : "";
		String amount = sign + Amounts.formatMoney(p.amount, c, false);
		int color = Colors.rgb(p.direction == Payment.Direction.IN ? q.incomingColor : q.outgoingColor, 0xFFFFFF);
		String age = q.showAge ? Amounts.age(now - p.time) : "";
		return new QueueRow(kind, p.player, age, amount, color);
	}

	private static void drawQueue(GuiGraphics g, Font font, Config c, int sw, int sh, long now) {
		Config.Queue q = c.queue;
		PayQueue pq = Tracker.queue;

		List<QueueRow> rows = new ArrayList<>();
		if (q.showDone) {
			for (int i = Math.max(0, pq.cursor - q.doneRows); i < pq.cursor && i < pq.items.size(); i++) {
				rows.add(queueRow(c, pq.items.get(i), RowKind.DONE, now));
			}
		}
		int shown = 0;
		for (int i = pq.cursor; i < pq.items.size() && shown < q.maxRows; i++, shown++) {
			rows.add(queueRow(c, pq.items.get(i), shown == 0 ? RowKind.CURRENT : RowKind.PENDING, now));
		}
		int more = pq.pending() - shown;

		int rowH = font.lineHeight + 3;
		int nameW = 0;
		int amountW = 0;
		for (QueueRow r : rows) {
			int nw = font.width(r.name()) + (r.age().isEmpty() ? 0 : 5 + font.width(r.age()));
			nameW = Math.max(nameW, nw);
			amountW = Math.max(amountW, font.width(r.amount()));
		}
		String title = q.title == null ? "" : q.title;
		String countText = String.valueOf(pq.pending());
		int headerW = font.width(title) + 12 + font.width(countText);
		int bodyW = rows.isEmpty() ? font.width("Queue is empty") : nameW + 14 + amountW;
		int innerW = Math.max(Math.max(bodyW, q.showHeader ? headerW : 0), 90);
		int w = innerW + PAD_X * 2 + 2;
		int h = PAD_Y * 2
				+ (q.showHeader ? rowH + 2 : 0)
				+ Math.max(1, rows.size()) * rowH
				+ (more > 0 ? rowH : 0);

		float scale = q.scalePercent / 100f;
		float[] pos = place(q.anchor, sw, sh, w * scale, h * scale, q.offsetX, q.offsetY);
		int bg = Colors.argb(Colors.rgb(q.backgroundColor, 0x000000), Colors.alphaFromPercent(q.opacityPercent));
		int accent = Colors.rgb(q.accentColor, 0xFFAA00);
		int text = Colors.opaque(Colors.rgb(q.textColor, 0xFFFFFF));
		int muted = Colors.opaque(Colors.rgb(q.mutedColor, 0x888888));

		begin(g, pos[0], pos[1], scale);
		g.fill(0, 0, w, h, bg);
		g.fill(0, 0, 2, h, Colors.opaque(accent));

		int x0 = PAD_X + 2;
		int x1 = w - PAD_X;
		int y = PAD_Y;
		if (q.showHeader) {
			g.drawString(font, title, x0, y + 1, text, true);
			g.drawString(font, countText, x1 - font.width(countText), y + 1, Colors.opaque(accent), true);
			y += rowH;
			g.fill(x0, y, x1, y + 1, Colors.argb(0xFFFFFF, 40));
			y += 2;
		}
		if (rows.isEmpty()) {
			g.drawString(font, "Queue is empty", x0, y + 1, muted, false);
			y += rowH;
		}
		for (QueueRow r : rows) {
			boolean done = r.kind() == RowKind.DONE;
			if (r.kind() == RowKind.CURRENT) {
				g.fill(2, y, w, y + rowH, Colors.argb(accent, 55));
			}
			g.drawString(font, r.name(), x0, y + 1, done ? muted : text, !done);
			if (!r.age().isEmpty()) {
				g.drawString(font, r.age(), x0 + font.width(r.name()) + 5, y + 1, muted, false);
			}
			g.drawString(font, r.amount(), x1 - font.width(r.amount()), y + 1,
					done ? muted : Colors.opaque(r.amountColor()), !done);
			y += rowH;
		}
		if (more > 0) {
			g.drawString(font, "+" + more + " more", x0, y + 1, muted, false);
		}
		end(g);
	}

	// ---- streak alert

	private static void drawAlert(GuiGraphics g, Font font, Config c, int sw, long now) {
		String text = Tracker.alertText;
		if (text == null || now >= Tracker.alertUntil) {
			return;
		}
		long left = Tracker.alertUntil - now;
		int alpha = left >= 600 ? 255 : (int) (255 * left / 600);
		if (alpha < 12) {
			return;
		}
		int color = Colors.rgb(c.alerts.color, 0xFF5555);
		float scale = c.bar.scalePercent / 100f;
		int w = font.width(text) + PAD_X * 2;
		int h = font.lineHeight + PAD_Y * 2 + 1;
		float x = Math.round((sw - w * scale) / 2f);
		float y = c.alerts.offsetY;

		begin(g, x, y, scale);
		g.fill(0, 0, w, h, Colors.argb(0x000000, alpha * 70 / 100));
		g.fill(0, h - 1, w, h, Colors.argb(color, alpha));
		g.drawString(font, text, PAD_X, PAD_Y, Colors.argb(color, alpha), true);
		end(g);
	}

	// ---- helpers

	/** Top-left corner of a box of the given (already scaled) size. Offsets are measured inward from the anchored edge. */
	private static float[] place(Config.Anchor a, int sw, int sh, float w, float h, int ox, int oy) {
		float x = a.h == 0 ? ox : a.h == 1 ? (sw - w) / 2f + ox : sw - w - ox;
		float y = a.v == 0 ? oy : a.v == 1 ? (sh - h) / 2f + oy : sh - h - oy;
		return new float[] {Math.round(x), Math.round(y)};
	}

	private static void begin(GuiGraphics g, float x, float y, float scale) {
		Matrix3x2fStack m = g.pose();
		m.pushMatrix();
		m.translate(x, y);
		m.scale(scale, scale);
	}

	private static void end(GuiGraphics g) {
		g.pose().popMatrix();
	}
}
