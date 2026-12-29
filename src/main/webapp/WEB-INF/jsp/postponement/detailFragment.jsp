<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8"%>
<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<dl class="detail-list">
	<dt>Application</dt><dd><c:out value="${postponement.posId}"/> (<c:out value="${postponement.programmeApplication ? 'Programme' : 'Module'}"/>)</dd>
	<dt>Student</dt><dd><c:out value="${empty postponement.studentName ? postponement.studentId : postponement.studentName}"/></dd>
	<dt>Programme</dt><dd><c:out value="${postponement.programmeId}"/></dd>
	<dt>Module</dt><dd><c:out value="${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}"/></dd>
	<%@ include file="/WEB-INF/jsp/academic/postponementContext.jsp"%>
	<dt>Assigned lecturer</dt><dd><c:out value="${empty postponement.lecturerName ? postponement.lectId : postponement.lecturerName}"/></dd>
	<dt>Status</dt><dd><span class="status status-${fn:toLowerCase(postponement.statusLabel)}"><c:out value="${postponement.statusLabel}"/></span></dd>
	<dt>Student's reason</dt><dd><c:out value="${empty postponement.reason ? 'Not recorded' : postponement.reason}"/></dd>
	<c:if test="${postponement.approved or postponement.rejected}">
		<dt>Decided by</dt><dd><c:out value="${empty postponement.decisionLecturerName ? postponement.decisionLecturerId : postponement.decisionLecturerName}"/>
			<c:if test="${not empty postponement.decisionAt}"> on <fmt:formatDate value="${postponement.decisionAt}" pattern="dd MMM yyyy HH:mm"/></c:if></dd>
		<c:if test="${not empty postponement.rejectionReason}"><dt>Rejection reason</dt><dd><c:out value="${postponement.rejectionReason}"/></dd></c:if>
	</c:if>
	<dt>Submitted</dt><dd><c:choose>
		<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
		<c:otherwise>Not recorded</c:otherwise></c:choose></dd>
	<dt>Document</dt><dd><a href="${ctx}/admin/postponement/downloadForm/id/${postponement.posId}" target="_blank">Download supporting document</a></dd>
	<c:if test="${postponement.archived}">
		<dt>Archived</dt><dd><fmt:formatDate value="${postponement.archivedAt}" pattern="dd MMM yyyy HH:mm"/> by <c:out value="${postponement.archivedBy}"/></dd>
	</c:if>
</dl>

<h3>History</h3>
<c:choose>
	<c:when test="${not empty history}">
		<div class="table-wrap">
			<table>
				<thead><tr><th>When</th><th>Event</th><th>By</th><th>Change</th><th>Reason</th></tr></thead>
				<tbody>
					<c:forEach var="entry" items="${history}">
						<tr>
							<td><fmt:formatDate value="${entry.createdAt}" pattern="dd MMM yyyy HH:mm"/></td>
							<td><c:out value="${fn:replace(fn:toLowerCase(entry.eventType), '_', ' ')}"/></td>
							<td><c:out value="${entry.actor}"/></td>
							<td><c:if test="${not empty entry.previousValue}"><c:out value="${entry.previousValue}"/> &rarr; </c:if><c:out value="${entry.newValue}"/></td>
							<td><c:out value="${entry.reason}"/></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">No history has been recorded for this application.</p></c:otherwise>
</c:choose>
