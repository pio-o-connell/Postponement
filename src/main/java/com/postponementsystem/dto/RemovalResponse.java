package com.postponementsystem.dto;

/** Result of a delete: records that are still referenced by postponements are archived instead. */
public record RemovalResponse(String id, boolean archived) {
}
