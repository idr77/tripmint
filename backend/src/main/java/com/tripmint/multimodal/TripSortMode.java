package com.tripmint.multimodal;

public enum TripSortMode {
	BALANCED(0.50, 0.30, 0.20),
	CHEAPEST(1.00, 0.00, 0.00),
	FASTEST(0.00, 1.00, 0.00);

	private final double priceWeight;
	private final double durationWeight;
	private final double stopsWeight;

	TripSortMode(double priceWeight, double durationWeight, double stopsWeight) {
		this.priceWeight = priceWeight;
		this.durationWeight = durationWeight;
		this.stopsWeight = stopsWeight;
	}

	public double priceWeight() {
		return priceWeight;
	}

	public double durationWeight() {
		return durationWeight;
	}

	public double stopsWeight() {
		return stopsWeight;
	}
}
