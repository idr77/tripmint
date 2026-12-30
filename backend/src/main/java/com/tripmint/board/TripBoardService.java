package com.tripmint.board;

import com.tripmint.common.ConflictException;
import com.tripmint.common.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TripBoardService {

	static final int MAX_BOARDS_PER_USER = 10;
	static final int MAX_ITEMS_PER_BOARD = 6;

	private final TripBoardRepository tripBoardRepository;
	private final TripBoardItemRepository tripBoardItemRepository;
	private final Clock clock;

	public TripBoardService(
			TripBoardRepository tripBoardRepository,
			TripBoardItemRepository tripBoardItemRepository,
			Clock clock) {
		this.tripBoardRepository = tripBoardRepository;
		this.tripBoardItemRepository = tripBoardItemRepository;
		this.clock = clock;
	}

	public List<TripBoardResponse> listBoards(Long userId) {
		List<TripBoard> boards = tripBoardRepository.findByUserIdOrderByCreatedAtDesc(userId);
		if (boards.isEmpty()) {
			return List.of();
		}
		List<Long> boardIds = boards.stream().map(TripBoard::getId).toList();
		Map<Long, List<TripBoardItem>> itemsByBoardId = tripBoardItemRepository
				.findByBoardIdInOrderByCreatedAtAsc(boardIds)
				.stream()
				.collect(Collectors.groupingBy(TripBoardItem::getBoardId));
		return boards.stream()
				.map(board -> TripBoardResponse.from(
						board, itemsByBoardId.getOrDefault(board.getId(), List.of())))
				.toList();
	}

	@Transactional
	public TripBoardResponse createBoard(Long userId, CreateBoardRequest request) {
		if (tripBoardRepository.countByUserId(userId) >= MAX_BOARDS_PER_USER) {
			throw new ConflictException(
					"Maximum number of trip boards (%d) reached".formatted(MAX_BOARDS_PER_USER));
		}
		String shareToken = UUID.randomUUID().toString().replace("-", "");
		TripBoard board = new TripBoard(userId, request.title().trim(), shareToken, clock.instant());
		TripBoard saved = tripBoardRepository.save(board);
		return TripBoardResponse.from(saved, List.of());
	}

	@Transactional
	public TripBoardItemResponse addItem(Long userId, Long boardId, AddBoardItemRequest request) {
		TripBoard board = requireOwned(userId, boardId);
		if (tripBoardItemRepository.countByBoardId(board.getId()) >= MAX_ITEMS_PER_BOARD) {
			throw new ConflictException(
					"Maximum number of items (%d) per board reached".formatted(MAX_ITEMS_PER_BOARD));
		}
		TripBoardItem item = new TripBoardItem(
				board.getId(),
				request.label(),
				request.mode(),
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				request.carrierName(),
				request.totalPrice(),
				request.currency(),
				request.durationMinutes(),
				request.stops(),
				request.co2Kg(),
				request.bookingUrl(),
				clock.instant());
		return TripBoardItemResponse.from(tripBoardItemRepository.save(item));
	}

	@Transactional
	public void removeItem(Long userId, Long boardId, Long itemId) {
		TripBoard board = requireOwned(userId, boardId);
		TripBoardItem item = tripBoardItemRepository.findByIdAndBoardId(itemId, board.getId())
				.orElseThrow(() -> new NotFoundException("Board item not found"));
		tripBoardItemRepository.delete(item);
	}

	@Transactional
	public void deleteBoard(Long userId, Long boardId) {
		TripBoard board = requireOwned(userId, boardId);
		tripBoardRepository.delete(board);
	}

	public TripBoardResponse getPublicBoard(String shareToken) {
		TripBoard board = tripBoardRepository.findByShareToken(shareToken)
				.orElseThrow(() -> new NotFoundException("Trip board not found"));
		List<TripBoardItem> items = tripBoardItemRepository.findByBoardIdOrderByCreatedAtAsc(board.getId());
		return TripBoardResponse.from(board, items);
	}

	private TripBoard requireOwned(Long userId, Long boardId) {
		return tripBoardRepository.findById(boardId)
				.filter(board -> board.getUserId().equals(userId))
				.orElseThrow(() -> new NotFoundException("Trip board not found"));
	}
}
