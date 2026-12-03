package com.paymentqueue;

/** Running totals for one gambling session. */
public final class Session {
	public long startTime;
	public long endTime;
	public long received;
	public long sent;
	public int countIn;
	public int countOut;
	/** Payments you sent in a row without receiving one in between. */
	public int sendStreak;

	public long net() {
		return received - sent;
	}

	public int count() {
		return countIn + countOut;
	}

	public void add(Payment p) {
		if (startTime == 0) {
			startTime = p.time;
		}
		if (p.direction == Payment.Direction.IN) {
			received += p.amount;
			countIn++;
			sendStreak = 0;
		} else {
			sent += p.amount;
			countOut++;
			sendStreak++;
		}
	}
}
