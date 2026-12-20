<%@ include file="/WEB-INF/jsp/include.jsp"%>
<%-- Progress of one module-level application. Only events the system actually recorded are shown as done. --%>
<ol class="progress-steps">
	<li class="done">
		<strong>Application submitted</strong>
		<small><c:choose>
			<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
			<c:otherwise>Date not recorded</c:otherwise></c:choose></small>
	</li>
	<c:choose>
		<c:when test="${not empty postponement.documentReceivedAt}">
			<li class="done"><strong>Supporting document received</strong>
				<small><fmt:formatDate value="${postponement.documentReceivedAt}" pattern="dd MMM yyyy HH:mm"/></small></li>
		</c:when>
		<c:otherwise>
			<li class="unknown"><strong>Supporting document received</strong><small>Receipt not recorded</small></li>
		</c:otherwise>
	</c:choose>
	<c:choose>
		<c:when test="${postponement.pending}">
			<li class="current"><strong>Awaiting lecturer review</strong>
				<small>Assigned to <c:out value="${empty postponement.lecturerName ? postponement.lectId : postponement.lecturerName}"/></small></li>
			<li><strong>Lecturer decision</strong><small>Not yet made</small></li>
			<li><strong>Final outcome</strong><small>Pending</small></li>
		</c:when>
		<c:when test="${postponement.withdrawn}">
			<li><strong>Awaiting lecturer review</strong><small>Withdrawn before a decision was made</small></li>
			<li><strong>Lecturer decision</strong><small>None</small></li>
			<li class="done"><strong>Final outcome: Withdrawn</strong>
				<small><c:if test="${not empty postponement.withdrawnAt}"><fmt:formatDate value="${postponement.withdrawnAt}" pattern="dd MMM yyyy HH:mm"/></c:if></small></li>
		</c:when>
		<c:otherwise>
			<li class="done"><strong>Reviewed by lecturer</strong>
				<small><c:out value="${empty postponement.decisionLecturerName ? postponement.decisionLecturerId : postponement.decisionLecturerName}"/></small></li>
			<li class="done"><strong>Lecturer decision: <c:out value="${postponement.statusLabel}"/></strong>
				<small><c:choose>
					<c:when test="${not empty postponement.decisionAt}"><fmt:formatDate value="${postponement.decisionAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
					<c:otherwise>Date not recorded</c:otherwise></c:choose></small></li>
			<li class="done"><strong>Final outcome: <c:out value="${postponement.statusLabel}"/></strong></li>
		</c:otherwise>
	</c:choose>
</ol>
