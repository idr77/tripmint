package com.tripmint.alert;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SavedSearchRepository extends JpaRepository<SavedSearch, Long> {

	List<SavedSearch> findByUserIdOrderByCreatedAtDesc(Long userId);

	long countByUserId(Long userId);

	/**
	 * Scheduler batch: active searches ordered for fair rotation — never-checked searches first
	 * (portable NULLS FIRST via {@code CASE} for both H2 and PostgreSQL), then least recently
	 * checked, then {@code id} as a deterministic tie-breaker. Bounded via the supplied
	 * {@link Pageable}.
	 */
	@Query("""
			SELECT s FROM SavedSearch s
			WHERE s.active = true
			ORDER BY CASE WHEN s.lastCheckedAt IS NULL THEN 0 ELSE 1 END ASC,
			         s.lastCheckedAt ASC,
			         s.id ASC
			""")
	List<SavedSearch> findActiveBatchOrderByLastChecked(Pageable pageable);
}
