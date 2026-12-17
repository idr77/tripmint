package com.tripmint.alert;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavedSearchRepository extends JpaRepository<SavedSearch, Long> {

	List<SavedSearch> findByUserIdOrderByCreatedAtDesc(Long userId);

	long countByUserId(Long userId);

	/** Active searches, oldest first, bounded via the supplied {@link Pageable} (scheduler batch). */
	List<SavedSearch> findByActiveTrueOrderByIdAsc(Pageable pageable);
}
