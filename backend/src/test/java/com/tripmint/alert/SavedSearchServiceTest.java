package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.common.NotFoundException;
import com.tripmint.search.SearchMode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SavedSearchServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	private SavedSearchRepository savedSearchRepository;
	private PriceAlertRepository priceAlertRepository;
	private SavedSearchService service;

	@BeforeEach
	void setUp() {
		savedSearchRepository = mock(SavedSearchRepository.class);
		priceAlertRepository = mock(PriceAlertRepository.class);
		service = new SavedSearchService(savedSearchRepository, priceAlertRepository, CLOCK);
	}

	@Test
	void rejectsCreationWhenQuotaReached() {
		when(savedSearchRepository.countByUserId(7L)).thenReturn(20L);

		assertThatThrownBy(() -> service.create(7L, fixedRequest()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Maximum number of saved searches (20) reached");
		verify(savedSearchRepository, never()).save(any());
	}

	@Test
	void createsFixedSearchAndMapsResponseFields() {
		when(savedSearchRepository.countByUserId(7L)).thenReturn(0L);
		when(savedSearchRepository.save(any(SavedSearch.class))).thenAnswer(invocation -> {
			SavedSearch saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 42L);
			return saved;
		});

		SavedSearchResponse response = service.create(7L, fixedRequest());

		assertThat(response.id()).isEqualTo(42L);
		assertThat(response.label()).isEqualTo("Trip");
		assertThat(response.searchMode()).isEqualTo(SearchMode.FIXED);
		assertThat(response.origin()).isEqualTo("PAR");
		assertThat(response.destination()).isEqualTo("LIS");
		assertThat(response.departureDate()).isEqualTo(LocalDate.of(2027, 3, 10));
		assertThat(response.passengers()).isEqualTo(1);
		assertThat(response.cabinClass()).isEqualTo(CabinClass.ECONOMY);
		assertThat(response.targetPrice()).isEqualByComparingTo("160.00");
		assertThat(response.active()).isTrue();
		assertThat(response.unreadAlertsCount()).isZero();
		assertThat(response.createdAt()).isEqualTo(NOW);
	}

	@Test
	void patchAndDeleteReturnNotFoundForAnotherUsersResource() {
		when(savedSearchRepository.findById(99L)).thenReturn(Optional.of(savedSearch(99L, 8L)));

		assertThatThrownBy(() -> service.patch(7L, 99L, new SavedSearchPatchRequest("New", null, null)))
				.isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> service.delete(7L, 99L))
				.isInstanceOf(NotFoundException.class);
		verify(savedSearchRepository, never()).delete(any());
	}

	private static SavedSearchRequest fixedRequest() {
		return new SavedSearchRequest(
				"Trip", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				null, null, null, 1, CabinClass.ECONOMY, 0, new BigDecimal("160.00"));
	}

	private static SavedSearch savedSearch(Long id, Long userId) {
		SavedSearch saved = new SavedSearch(
				userId, "Trip", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				null, null, null, 1, CabinClass.ECONOMY, 0, new BigDecimal("160.00"), NOW);
		ReflectionTestUtils.setField(saved, "id", id);
		return saved;
	}
}
