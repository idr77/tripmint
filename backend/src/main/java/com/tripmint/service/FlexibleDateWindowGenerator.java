package com.tripmint.service;

import com.tripmint.model.DateSlot;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class FlexibleDateWindowGenerator {

	public static final int DEFAULT_MAX_SLOTS = 7;

	public long countSlots(LocalDate windowStartDate, LocalDate windowEndDate, Integer stayDurationDays) {
		validateInputs(windowStartDate, windowEndDate, stayDurationDays);
		long spanDays = ChronoUnit.DAYS.between(windowStartDate, windowEndDate);
		int stayDays = stayDurationDays == null ? 0 : stayDurationDays;
		return spanDays - stayDays + 1;
	}

	public List<DateSlot> generateSlots(
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			int maxSlots) {
		if (maxSlots <= 0) {
			throw new IllegalArgumentException("maxSlots must be strictly positive");
		}
		long slotCount = countSlots(windowStartDate, windowEndDate, stayDurationDays);
		if (slotCount < 1) {
			throw new IllegalArgumentException(
					"No valid date slot fits within [" + windowStartDate + ", " + windowEndDate
							+ "] for stayDurationDays=" + stayDurationDays);
		}
		if (slotCount > maxSlots) {
			throw new IllegalArgumentException(
					"Generated " + slotCount + " slots which exceeds maxSlots=" + maxSlots);
		}

		int count = Math.toIntExact(slotCount);
		List<DateSlot> slots = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			LocalDate departure = windowStartDate.plusDays(i);
			LocalDate returnDate = stayDurationDays == null ? null : departure.plusDays(stayDurationDays);
			slots.add(new DateSlot(departure, returnDate));
		}
		return List.copyOf(slots);
	}

	private static void validateInputs(
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays) {
		if (windowStartDate == null || windowEndDate == null) {
			throw new IllegalArgumentException("windowStartDate and windowEndDate are required");
		}
		if (windowEndDate.isBefore(windowStartDate)) {
			throw new IllegalArgumentException("windowEndDate must be on or after windowStartDate");
		}
		if (stayDurationDays != null && stayDurationDays < 1) {
			throw new IllegalArgumentException("stayDurationDays must be at least 1 when specified");
		}
	}
}
