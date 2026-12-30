package com.tripmint.board;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripBoardRepository extends JpaRepository<TripBoard, Long> {

	List<TripBoard> findByUserIdOrderByCreatedAtDesc(Long userId);

	long countByUserId(Long userId);

	Optional<TripBoard> findByShareToken(String shareToken);
}
