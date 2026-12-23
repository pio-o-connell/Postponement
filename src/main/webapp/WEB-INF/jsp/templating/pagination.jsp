<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:if test="${not empty paginationResult}">
	<c:url var="paginationAction" value="${paginationPath}"/>
	<div class="pagination">
		<span class="hint">
			<c:choose>
				<c:when test="${paginationResult.totalElements == 0}">No records to display</c:when>
				<c:otherwise>Showing ${paginationResult.firstElement}-${paginationResult.lastElement} of ${paginationResult.totalElements}</c:otherwise>
			</c:choose>
		</span>
		<form method="get" action="${paginationAction}">
			<c:forEach items="${param}" var="queryParam">
				<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
					<input type="hidden" name="<c:out value='${queryParam.key}'/>" value="<c:out value='${queryParam.value}'/>">
				</c:if>
			</c:forEach>
			<input type="hidden" name="<c:out value='${paginationPageParameter}'/>" value="0">
			<label>Page size
				<select name="size">
					<option value="10"<c:if test="${paginationResult.pageSize == 10}"> selected</c:if>>10</option>
					<option value="25"<c:if test="${paginationResult.pageSize == 25}"> selected</c:if>>25</option>
					<option value="50"<c:if test="${paginationResult.pageSize == 50}"> selected</c:if>>50</option>
				</select>
			</label>
			<button type="submit" class="button button-secondary">Apply</button>
		</form>
		<c:if test="${paginationResult.totalPages > 0}">
			<nav aria-label="<c:out value='${paginationLabel}'/>">
				<div class="pagination-links">
					<c:if test="${paginationResult.hasPrevious}">
						<c:url var="previousUrl" value="${paginationPath}">
							<c:forEach items="${param}" var="queryParam">
								<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
									<c:param name="${queryParam.key}" value="${queryParam.value}"/>
								</c:if>
							</c:forEach>
							<c:param name="${paginationPageParameter}" value="${paginationResult.page - 1}"/>
							<c:param name="size" value="${paginationResult.pageSize}"/>
						</c:url>
						<a href="${previousUrl}">Previous</a>
					</c:if>
					<c:forEach begin="0" end="${paginationResult.totalPages - 1}" var="pageNumber">
						<c:choose>
							<c:when test="${pageNumber == paginationResult.page}">
								<span class="current" aria-current="page">${pageNumber + 1}</span>
							</c:when>
							<c:otherwise>
								<c:url var="numberedPageUrl" value="${paginationPath}">
									<c:forEach items="${param}" var="queryParam">
										<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
											<c:param name="${queryParam.key}" value="${queryParam.value}"/>
										</c:if>
									</c:forEach>
									<c:param name="${paginationPageParameter}" value="${pageNumber}"/>
									<c:param name="size" value="${paginationResult.pageSize}"/>
								</c:url>
								<a href="${numberedPageUrl}">${pageNumber + 1}</a>
							</c:otherwise>
						</c:choose>
					</c:forEach>
					<c:if test="${paginationResult.hasNext}">
						<c:url var="nextUrl" value="${paginationPath}">
							<c:forEach items="${param}" var="queryParam">
								<c:if test="${queryParam.key ne paginationPageParameter and queryParam.key ne 'size'}">
									<c:param name="${queryParam.key}" value="${queryParam.value}"/>
								</c:if>
							</c:forEach>
							<c:param name="${paginationPageParameter}" value="${paginationResult.page + 1}"/>
							<c:param name="size" value="${paginationResult.pageSize}"/>
						</c:url>
						<a href="${nextUrl}">Next</a>
					</c:if>
				</div>
			</nav>
		</c:if>
	</div>
</c:if>
<c:remove var="paginationResult" scope="request"/>
<c:remove var="paginationPath" scope="request"/>
<c:remove var="paginationPageParameter" scope="request"/>
<c:remove var="paginationLabel" scope="request"/>
