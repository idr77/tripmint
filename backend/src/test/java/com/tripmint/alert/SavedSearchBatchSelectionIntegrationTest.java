package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import com.tripmint.user.AppUser;
import com.tripmint.user.UserRepository;
import com.tripmint.user.UserRole;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SavedSearchBatchSelectionIntegrationTest {

	private static final int BATCH_SIZE = 50;

	@Autowired
	private SavedSearchService savedSearchService;

	@Autowired
	private SavedSearchRepository savedSearchRepository;

	@Autowired
	private PriceAlertRepository priceAlertRepository;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	void cleanUp() {
		priceAlertRepository.deleteAll();
		savedSearchRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void prioritizesNeverCheckedSearchesThenOldestCheckedAndRotatesAcrossCycles() {
		AppUser user = userRepository.save(new AppUser(
				"alice@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		Instant now = Instant.now();

		// 50 already-checked searches with increasing lastCheckedAt times (ids 1..50)
		List<SavedSearch> checked = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			SavedSearch search = fixedSearch(user.getId(), "Checked " + i);
			search.setLastCheckedAt(now.minus(Duration.ofMinutes(50 - i)));
			checked.add(savedSearchRepository.save(search));
		}
		List<Long> checkedIds = checked.stream().map(SavedSearch::getId).toList();

		// 5 never-checked searches created last (higher ids 51..55)
		List<SavedSearch> neverChecked = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			neverChecked.add(savedSearchRepository.save(fixedSearch(user.getId(), "New " + i)));
		}
		List<Long> neverCheckedIds = neverChecked.stream().map(SavedSearch::getId).toList();

		List<SavedSearch> firstBatch = savedSearchService.findActiveBatch(BATCH_SIZE);

		assertThat(firstBatch).hasSize(BATCH_SIZE);
		assertThat(firstBatch.subList(0, 5))
				.extracting(SavedSearch::getId)
				.containsExactlyElementsOf(neverCheckedIds);
		assertThat(firstBatch.subList(5, BATCH_SIZE))
				.extracting(SavedSearch::getId)
				.containsExactlyElementsOf(checkedIds.subList(0, 45));

		// Simulate the scheduler recording checks for the whole first batch.
		Instant nextCheck = now.plusSeconds(60);
		firstBatch.forEach(search -> search.setLastCheckedAt(nextCheck));
		savedSearchRepository.saveAll(firstBatch);

		List<SavedSearch> secondBatch = savedSearchService.findActiveBatch(BATCH_SIZE);

		assertThat(secondBatch).hasSize(BATCH_SIZE);
		// The 5 previously-starved searches (newest checked before) are now the oldest and selected.
		assertThat(secondBatch.subList(0, 5))
				.extracting(SavedSearch::getId)
				.containsExactlyElementsOf(checkedIds.subList(45, 50));
	}

	private static SavedSearch fixedSearch(Long userId, String label) {
		return new SavedSearch(
				userId, label, SearchMode.FIXED, "PAR", "LIS",
				LocalDate.now(ZoneOffset.UTC).plusDays(20), null,
				null, null, null, 1, CabinClass.ECONOMY, 0,
				new BigDecimal("100.00"), Instant.now());
	}
}
