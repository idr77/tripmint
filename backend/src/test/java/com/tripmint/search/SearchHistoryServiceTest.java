package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.common.NotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SearchHistoryServiceTest {

	@Mock
	private SearchLogRepository searchLogRepository;

	@Test
	void mapsFixedAndFlexibleEntriesForCurrentUser() {
		SearchLog fixed = new SearchLog(
				1L, "CDG", "LIS", LocalDate.of(2027, 4, 2), LocalDate.of(2027, 4, 9),
				1, new BigDecimal("250.00"), 12, "stub", SearchMode.FIXED, null,
				CabinClass.ECONOMY, 0, new BigDecimal("148.50"));
		SearchLog flexible = new SearchLog(
				1L, "PAR", "LIS", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 10),
				2, new BigDecimal("300.00"), 4, "stub", SearchMode.FLEXIBLE, 5,
				CabinClass.BUSINESS, 1, new BigDecimal("210.00"));
		when(searchLogRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(1L))
				.thenReturn(List.of(fixed, flexible));

		SearchHistoryService service = new SearchHistoryService(searchLogRepository);
		SearchHistoryResponse response = service.list(1L);

		assertThat(response.entries()).hasSize(2);
		SearchHistoryEntryResponse fixedEntry = response.entries().get(0);
		assertThat(fixedEntry.searchMode()).isEqualTo(SearchMode.FIXED);
		assertThat(fixedEntry.departureDate()).isEqualTo(LocalDate.of(2027, 4, 2));
		assertThat(fixedEntry.returnDate()).isEqualTo(LocalDate.of(2027, 4, 9));
		assertThat(fixedEntry.windowStartDate()).isNull();
		assertThat(fixedEntry.windowEndDate()).isNull();
		assertThat(fixedEntry.stayDurationDays()).isNull();
		assertThat(fixedEntry.cabinClass()).isEqualTo(CabinClass.ECONOMY);
		assertThat(fixedEntry.maxStops()).isZero();

		SearchHistoryEntryResponse flexEntry = response.entries().get(1);
		assertThat(flexEntry.searchMode()).isEqualTo(SearchMode.FLEXIBLE);
		assertThat(flexEntry.departureDate()).isNull();
		assertThat(flexEntry.returnDate()).isNull();
		assertThat(flexEntry.windowStartDate()).isEqualTo(LocalDate.of(2027, 5, 1));
		assertThat(flexEntry.windowEndDate()).isEqualTo(LocalDate.of(2027, 5, 10));
		assertThat(flexEntry.stayDurationDays()).isEqualTo(5);
		assertThat(flexEntry.cabinClass()).isEqualTo(CabinClass.BUSINESS);
		assertThat(flexEntry.maxStops()).isEqualTo(1);
	}

	@Test
	void deletesOwnedEntryAndThrowsNotFoundForOtherUser() {
		SearchLog owned = new SearchLog(
				1L, "CDG", "LIS", LocalDate.of(2027, 4, 2), null,
				1, null, 3, "stub", SearchMode.FIXED, null, CabinClass.ECONOMY, null, new BigDecimal("120.00"));
		when(searchLogRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(owned));
		when(searchLogRepository.findByIdAndUserId(10L, 2L)).thenReturn(Optional.empty());

		SearchHistoryService service = new SearchHistoryService(searchLogRepository);
		service.delete(1L, 10L);
		verify(searchLogRepository).delete(owned);

		assertThatThrownBy(() -> service.delete(2L, 10L))
				.isInstanceOf(NotFoundException.class);
	}

	@Test
	void clearsAllEntriesForUser() {
		SearchHistoryService service = new SearchHistoryService(searchLogRepository);
		service.clearAll(42L);
		verify(searchLogRepository).deleteByUserId(42L);
	}

	@Test
	void prunesEntriesBeyondFiftyOnAuthenticatedRecord() {
		SearchLogService logService = new SearchLogService(searchLogRepository);
		FlightSearchRequest request = new FlightSearchRequest(
				"CDG", "LIS", LocalDate.of(2027, 4, 2), LocalDate.of(2027, 4, 9),
				1, new BigDecimal("250.00"), CabinClass.ECONOMY, 1);
		List<SearchLog> existing = IntStream.range(0, 52)
				.mapToObj(i -> new SearchLog(
						7L, "CDG", "LIS", LocalDate.of(2027, 4, 2), null,
						1, null, 1, "stub", SearchMode.FIXED, null, CabinClass.ECONOMY, null, null))
				.toList();
		when(searchLogRepository.save(any(SearchLog.class))).thenAnswer(inv -> inv.getArgument(0));
		when(searchLogRepository.findByUserIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(existing);

		logService.recordSearch(request, 0, null, "stub", 7L);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<SearchLog>> captor = ArgumentCaptor.forClass(List.class);
		verify(searchLogRepository).deleteAllInBatch(captor.capture());
		assertThat(captor.getValue()).hasSize(2);
	}

	@Test
	void doesNotPruneAnonymousSearches() {
		SearchLogService logService = new SearchLogService(searchLogRepository);
		FlightSearchRequest request = new FlightSearchRequest(
				"CDG", "LIS", LocalDate.of(2027, 4, 2), null,
				1, null, CabinClass.ECONOMY, null);
		when(searchLogRepository.save(any(SearchLog.class))).thenAnswer(inv -> inv.getArgument(0));

		logService.recordSearch(request, 2, new BigDecimal("99.00"), "stub", null);

		verify(searchLogRepository, never()).deleteAllInBatch(anyList());
	}
}
