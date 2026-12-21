package com.postponementsystem.dto;

import java.util.List;

/** Identifiers of the records created by a request. */
public record CreatedIdsResponse(List<Integer> ids) {
}
