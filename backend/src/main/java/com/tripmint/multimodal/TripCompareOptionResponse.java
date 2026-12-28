package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.util.List;

public record TripCompareOptionResponse(
		String id,
		TransportMode mode,
		String provider,
		String carrierName,
		BigDecimal transportPrice,
		BigDecimal stayPrice,
		String stayLabel,
		StayEstimate stayDetails,
		BigDecimal totalTripPrice,
		String currency,
		int totalDurationMinutes,
		int stops,
		double score,
		List<TransportSegment> segments,
		List<BookingLink> bookingLinks,
		PriceType priceType,
		String originCode) {

	public TripCompareOptionResponse(
			String id,
			TransportMode mode,
			String provider,
			String carrierName,
			BigDecimal transportPrice,
			BigDecimal stayPrice,
			String stayLabel,
			StayEstimate stayDetails,
			BigDecimal totalTripPrice,
			String currency,
			int totalDurationMinutes,
			int stops,
			double score,
			List<TransportSegment> segments,
			List<BookingLink> bookingLinks,
			PriceType priceType) {
		this(
				id,
				mode,
				provider,
				carrierName,
				transportPrice,
				stayPrice,
				stayLabel,
				stayDetails,
				totalTripPrice,
				currency,
				totalDurationMinutes,
				stops,
				score,
				segments,
				bookingLinks,
				priceType,
				null);
	}

	public TripCompareOptionResponse(
			String id,
			TransportMode mode,
			String provider,
			String carrierName,
			BigDecimal transportPrice,
			BigDecimal stayPrice,
			String stayLabel,
			StayEstimate stayDetails,
			BigDecimal totalTripPrice,
			String currency,
			int totalDurationMinutes,
			int stops,
			double score,
			List<TransportSegment> segments,
			List<BookingLink> bookingLinks) {
		this(
				id,
				mode,
				provider,
				carrierName,
				transportPrice,
				stayPrice,
				stayLabel,
				stayDetails,
				totalTripPrice,
				currency,
				totalDurationMinutes,
				stops,
				score,
				segments,
				bookingLinks,
				PriceType.DEMO,
				null);
	}
}
