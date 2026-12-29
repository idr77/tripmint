package com.tripmint.multimodal;

/**
 * Classifies how reliable/fresh an option's price is (PRD-F8 §3.1).
 * Helps the UI avoid silently mixing real-time fares with schedule-based estimates.
 */
public enum PriceType {
	LIVE,
	SANDBOX,
	ESTIMATED,
	DEMO
}
