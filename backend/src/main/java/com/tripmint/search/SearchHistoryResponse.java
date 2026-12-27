package com.tripmint.search;

import java.util.List;

public record SearchHistoryResponse(List<SearchHistoryEntryResponse> entries) {
}
