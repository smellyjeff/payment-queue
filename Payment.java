package com.paymentqueue;

/** One payment seen in chat. */
public final class Payment {
	public enum Direction {
		/** Someone paid you. */
		IN,
		/** You paid someone. */
		OUT
	}

	public Direction direction = Direction.IN;
	public String player = "";
	public long amount;
	public long time;

	public Payment() {
	}

	public Payment(Direction direction, String player, long amount, long time) {
		this.direction = direction;
		this.player = player;
		this.amount = amount;
		this.time = time;
	}
}
