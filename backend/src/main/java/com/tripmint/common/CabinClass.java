package com.tripmint.common;

import java.util.Locale;

public enum CabinClass {
	ECONOMY,
	PREMIUM_ECONOMY,
	BUSINESS,
	FIRST;

	public String toDuffelValue() {
		return name().toLowerCase(Locale.ROOT);
	}
}
