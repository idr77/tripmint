package com.tripmint.multimodal;

public enum TripSortMode {
	BALANCED(0.50, 0.30, 0.20, 0.00),
	CHEAPEST(1.00, 0.00, 0.00, 0.00),
	FASTEST(0.00, 1.00, 0.00, 0.00),
	GREEN(0.20, 0.20, 0.10, 0.50);

	private final double priceWeight;
	private final double durationWeight;
	private final double stopsWeight;
	private final double co2Weight;

	TripSortMode(double priceWeight, double durationWeight, double stopsWeight, double co2Weight) {
		this.priceWeight = priceWeight;
		this.durationWeight = durationWeight;
		this.stopsWeight = stopsWeight;
		this.co2Weight = co2Weight;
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

	public double co2Weight() {
		return co2Weight;
	}
}
