<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:if test="${not empty paginationResult}">
	<div class="pagination">
		<span class="hint">
			<c:choose>
				<c:when test="${paginationResult.totalElements == 0}">No records to display</c:when>
				<c:otherwise>Showing ${paginationResult.firstElement}-${paginationResult.lastElement} of ${paginationResult.totalElements}</c:otherwise>
			</c:choose>
		</span>
		<c:if test="${paginationResult.totalPages ne 1}">
			<nav class="pagination-links" aria-label="<c:out value='${paginationLabel}'/>">
				<c:choose>
					<c:when test="${paginationResult.hasPrevious}">
						<c:url var="previousUrl" value="${paginationPath}">
							<c:forEach items="${param}" var="queryParam">
								<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
									<c:param name="${queryParam.key}" value="${queryParam.value}"/>
								</c:if>
							</c:forEach>
							<c:param name="${paginationPageParameter}" value="${paginationResult.page - 1}"/>
						</c:url>
						<a href="${previousUrl}" aria-label="Previous page" title="Previous page">&larr;</a>
					</c:when>
					<c:otherwise><span class="disabled" aria-disabled="true" aria-label="Previous page" title="Previous page">&larr;</span></c:otherwise>
				</c:choose>
				<c:choose>
					<c:when test="${paginationResult.hasNext}">
						<c:url var="nextUrl" value="${paginationPath}">
							<c:forEach items="${param}" var="queryParam">
								<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
									<c:param name="${queryParam.key}" value="${queryParam.value}"/>
								</c:if>
							</c:forEach>
							<c:param name="${paginationPageParameter}" value="${paginationResult.page + 1}"/>
						</c:url>
						<a href="${nextUrl}" aria-label="Next page" title="Next page">&rarr;</a>
					</c:when>
					<c:otherwise><span class="disabled" aria-disabled="true" aria-label="Next page" title="Next page">&rarr;</span></c:otherwise>
				</c:choose>
			</nav>
		</c:if>
	</div>
</c:if>
<c:remove var="paginationResult" scope="request"/>
<c:remove var="paginationPath" scope="request"/>
<c:remove var="paginationPageParameter" scope="request"/>
<c:remove var="paginationLabel" scope="request"/>
