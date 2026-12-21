package com.postponementsystem.dto;

import java.time.Instant;

import com.postponementsystem.domain.PostponementHistory;

/** JSON view of one entry in a postponement's history. */
public record HistoryDto(int id, int postponementId, String eventType, String actor, String previousValue,
		String newValue, String reason, Instant createdAt) {

	public static HistoryDto from(PostponementHistory h) {
		return new HistoryDto(h.getHistoryId(), h.getPosId(), h.getEventType(), h.getActor(), h.getPreviousValue(),
				h.getNewValue(), h.getReason(), PostponementDto.instant(h.getCreatedAt()));
	}
}
