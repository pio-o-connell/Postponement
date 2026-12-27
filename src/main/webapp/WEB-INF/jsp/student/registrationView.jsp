<%@ include file="/WEB-INF/jsp/include.jsp"%>

<dl>
	<dt>Programme</dt>
	<dd>
		<c:choose>
			<c:when test="${not empty programmes}">
				<c:forEach var="programme" items="${programmes}" varStatus="status"><c:if test="${not status.first}">, </c:if><c:out value="${programme}"/></c:forEach>
			</c:when>
			<c:otherwise>No programme</c:otherwise>
		</c:choose>
	</dd>
	<dt>Modules</dt>
	<dd>
		<c:choose>
			<c:when test="${not empty modules}">
				<ul><c:forEach var="module" items="${modules}">
					<li><c:out value="${module.moduleId}"/> - <c:out value="${module.name}"/> (CRN <c:out value="${module.crnNumber}"/>)<c:if test="${not empty module.archivedAt}"> (archived)</c:if></li>
				</c:forEach></ul>
			</c:when>
			<c:otherwise>No modules</c:otherwise>
		</c:choose>
	</dd>
</dl>
