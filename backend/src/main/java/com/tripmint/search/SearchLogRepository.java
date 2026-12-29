package com.tripmint.search;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SearchLogRepository extends JpaRepository<SearchLog, Long> {

	List<SearchLog> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

	List<SearchLog> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

	Optional<SearchLog> findByIdAndUserId(Long id, Long userId);

	void deleteByUserId(Long userId);
}
