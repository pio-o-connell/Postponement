package com.postponementsystem.dto;

import java.util.List;

public class PagedResult<T> {
	public static final int PAGE_SIZE = 10;

	private final List<T> content;
	private final int page;
	private final int pageSize;
	private final long totalElements;

	public PagedResult(List<T> content, int page, int pageSize, long totalElements) {
		this.content = content;
		this.page = page;
		this.pageSize = pageSize;
		this.totalElements = totalElements;
	}

	public List<T> getContent() {
		return content;
	}

	public int getPage() {
		return page;
	}

	public int getPageSize() {
		return pageSize;
	}

	public long getTotalElements() {
		return totalElements;
	}

	public int getTotalPages() {
		return pageSize == 0 ? 0 : (int) ((totalElements + pageSize - 1) / pageSize);
	}

	public int getFirstElement() {
		return totalElements == 0 ? 0 : (page * pageSize) + 1;
	}

	public int getLastElement() {
		long last = (long) (page + 1) * pageSize;
		return (int) Math.min(last, totalElements);
	}

	public boolean isHasPrevious() {
		return page > 0;
	}

	public boolean isHasNext() {
		return page + 1 < getTotalPages();
	}
}
