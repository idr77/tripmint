package com.tripmint.alert;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

	/** Aggregated unread count per saved search, used to enrich the list without N+1 queries. */
	interface UnreadCountRow {
		Long getSavedSearchId();

		long getUnreadCount();
	}

	List<PriceAlert> findByUserIdOrderByTriggeredAtDesc(Long userId);

	List<PriceAlert> findByUserIdAndReadFalseOrderByTriggeredAtDesc(Long userId);

	long countByUserIdAndReadFalse(Long userId);

	long countBySavedSearchIdAndReadFalse(Long savedSearchId);

	Optional<PriceAlert> findTopBySavedSearchIdOrderByTriggeredAtDesc(Long savedSearchId);

	@Query("""
			SELECT a.savedSearchId AS savedSearchId, COUNT(a) AS unreadCount
			FROM PriceAlert a
			WHERE a.savedSearchId IN :ids AND a.read = false
			GROUP BY a.savedSearchId
			""")
	List<UnreadCountRow> countUnreadBySavedSearchIds(@Param("ids") List<Long> ids);
}
