package com.tripmint.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripmint.model.DateSlot;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlexibleDateWindowGeneratorTest {

	private final FlexibleDateWindowGenerator generator = new FlexibleDateWindowGenerator();

	@Test
	void generatesSingleSlotForOneWaySingleDayWindow() {
		LocalDate day = LocalDate.of(2026, 12, 10);

		List<DateSlot> slots = generator.generateSlots(day, day, null, 7);

		assertThat(slots).containsExactly(new DateSlot(day, null));
		assertThat(generator.countSlots(day, day, null)).isEqualTo(1);
	}

	@Test
	void generatesSevenSlotsForSevenDayOneWayWindow() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 16);

		List<DateSlot> slots = generator.generateSlots(start, end, null, 7);

		assertThat(slots).hasSize(7);
		assertThat(slots.getFirst()).isEqualTo(new DateSlot(start, null));
		assertThat(slots.getLast()).isEqualTo(new DateSlot(end, null));
	}

	@Test
	void generatesExactRoundTripSlotsWithinReturnInclusiveWindow() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 20);

		List<DateSlot> slots = generator.generateSlots(start, end, 5, 7);

		assertThat(slots).containsExactly(
				new DateSlot(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 15)),
				new DateSlot(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 16)),
				new DateSlot(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 17)),
				new DateSlot(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 18)),
				new DateSlot(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 19)),
				new DateSlot(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 20)));
	}

	@Test
	void generatesOneSlotWhenWindowExactlyEqualsStayDuration() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 15);

		List<DateSlot> slots = generator.generateSlots(start, end, 5, 7);

		assertThat(slots).containsExactly(new DateSlot(start, end));
	}

	@Test
	void rejectsWhenWindowEndIsBeforeWindowStart() {
		LocalDate start = LocalDate.of(2026, 12, 15);
		LocalDate end = LocalDate.of(2026, 12, 10);

		assertThatThrownBy(() -> generator.generateSlots(start, end, null, 7))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("windowEndDate");
	}

	@Test
	void rejectsWhenStayDurationExceedsWindowSpan() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 13);

		assertThatThrownBy(() -> generator.generateSlots(start, end, 5, 7))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("No valid date slot");
	}

	@Test
	void rejectsWhenGeneratedSlotsExceedMaxSlots() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 17);

		assertThatThrownBy(() -> generator.generateSlots(start, end, null, 7))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("exceeds maxSlots=7");
	}

	@Test
	void rejectsNonPositiveStayDuration() {
		LocalDate start = LocalDate.of(2026, 12, 10);
		LocalDate end = LocalDate.of(2026, 12, 12);

		assertThatThrownBy(() -> generator.generateSlots(start, end, 0, 7))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("stayDurationDays");
	}
}
