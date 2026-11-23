package com.ssafy.nanum.global.common;

public record Money(long amount) implements Comparable<Money> {

	public static final Money ZERO = new Money(0);

	public Money {
		if (amount < 0) {
			throw new IllegalArgumentException("amount must not be negative");
		}
	}

	public static Money of(long amount) {
		return new Money(amount);
	}

	public Money plus(Money other) {
		return new Money(Math.addExact(amount, other.amount));
	}

	public boolean isGreaterThan(Money other) {
		return amount > other.amount;
	}

	public long differenceFrom(Money other) {
		return amount - other.amount;
	}

	@Override
	public int compareTo(Money other) {
		return Long.compare(amount, other.amount);
	}
}
