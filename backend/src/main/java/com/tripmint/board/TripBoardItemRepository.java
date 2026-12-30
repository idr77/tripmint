package com.tripmint.board;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripBoardItemRepository extends JpaRepository<TripBoardItem, Long> {

	List<TripBoardItem> findByBoardIdOrderByCreatedAtAsc(Long boardId);

	List<TripBoardItem> findByBoardIdInOrderByCreatedAtAsc(Collection<Long> boardIds);

	long countByBoardId(Long boardId);

	Optional<TripBoardItem> findByIdAndBoardId(Long id, Long boardId);
}
