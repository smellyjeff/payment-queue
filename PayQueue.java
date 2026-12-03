package com.paymentqueue;

import java.util.ArrayList;
import java.util.List;

/**
 * The payment queue. Payments before {@link #cursor} are finished, the one at the cursor is the current
 * payment, everything after it is waiting.
 */
public final class PayQueue {
	private static final int MAX_FINISHED = 50;
	private static final int MAX_TOTAL = 500;

	public final List<Payment> items = new ArrayList<>();
	public int cursor;

	private void trimFinished() {
		while (cursor > MAX_FINISHED) {
			items.remove(0);
			cursor--;
		}
	}

	public void add(Payment p) {
		items.add(p);
		trimFinished();
		while (items.size() > MAX_TOTAL) {
			items.remove(0);
			if (cursor > 0) {
				cursor--;
			}
		}
	}

	public Payment current() {
		return cursor >= 0 && cursor < items.size() ? items.get(cursor) : null;
	}

	public int pending() {
		return Math.max(0, items.size() - cursor);
	}

	/** Finish the current payment and move to the next one. */
	public boolean next() {
		if (cursor < items.size()) {
			cursor++;
			trimFinished();
			return true;
		}
		return false;
	}

	/** Step back to the previous payment. */
	public boolean previous() {
		if (cursor > 0) {
			cursor--;
			return true;
		}
		return false;
	}

	public void clear() {
		items.clear();
		cursor = 0;
	}

	public void restore(List<Payment> saved, int savedCursor) {
		items.clear();
		if (saved != null) {
			items.addAll(saved);
		}
		cursor = Math.max(0, Math.min(savedCursor, items.size()));
	}
}
