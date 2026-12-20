<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message}">
	<div class="notice" role="status"><c:out value="${message}"/></div>
</c:if>

<h2>Review application</h2>
<div class="panel">
	<dl class="detail-list">
		<dt>Student</dt><dd><c:out value="${empty postponement.studentName ? postponement.studentId : postponement.studentName}"/> (<c:out value="${postponement.studentId}"/>)</dd>
		<dt>Student email</dt><dd><c:choose>
			<c:when test="${not empty postponement.studentEmail}"><a href="mailto:<c:out value='${postponement.studentEmail}'/>"><c:out value="${postponement.studentEmail}"/></a></c:when>
			<c:otherwise>Not recorded</c:otherwise></c:choose></dd>
		<dt>Programme</dt><dd><c:out value="${postponement.programmeId}"/></dd>
		<dt>Module</dt><dd><c:out value="${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}"/></dd>
		<dt>Type</dt><dd><c:out value="${postponement.programmeApplication ? 'Programme postponement (this module)' : 'Module postponement'}"/></dd>
		<dt>Assigned lecturer</dt><dd><c:out value="${empty postponement.lecturerName ? postponement.lectId : postponement.lecturerName}"/></dd>
		<dt>Submitted</dt><dd><c:choose>
			<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
			<c:otherwise>Not recorded</c:otherwise></c:choose></dd>
		<dt>Status</dt><dd><span class="status status-${fn:toLowerCase(postponement.statusLabel)}"><c:out value="${postponement.statusLabel}"/></span></dd>
		<dt>Student's reason</dt><dd><c:out value="${empty postponement.reason ? 'Not recorded' : postponement.reason}"/></dd>
		<dt>Supporting document</dt><dd><a href="${ctx}/admin/postponement/downloadForm/id/${postponement.posId}" target="_blank">Download supporting document</a></dd>
		<c:if test="${postponement.approved or postponement.rejected}">
			<dt>Decided by</dt><dd><c:out value="${empty postponement.decisionLecturerName ? postponement.decisionLecturerId : postponement.decisionLecturerName}"/>
				<c:if test="${not empty postponement.decisionAt}"> on <fmt:formatDate value="${postponement.decisionAt}" pattern="dd MMM yyyy HH:mm"/></c:if></dd>
			<c:if test="${not empty postponement.rejectionReason}"><dt>Rejection reason</dt><dd><c:out value="${postponement.rejectionReason}"/></dd></c:if>
		</c:if>
	</dl>
</div>

<c:choose>
	<c:when test="${canDecide}">
		<div class="panel">
			<h3>Your decision</h3>
			<form method="post" action="${ctx}/admin/postponement/modify/id/${postponement.posId}/decision" class="stacked-form">
				<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
				<div class="form-field">
					<label for="approval">Decision</label>
					<select id="approval" name="approval" data-reject-toggle="rejectionReason">
						<option value="True">Approve</option>
						<option value="Rejected">Reject</option>
					</select>
				</div>
				<div class="form-field">
					<label for="rejectionReason">Reason (required when rejecting)</label>
					<textarea id="rejectionReason" name="rejectionReason" maxlength="1000"></textarea>
				</div>
				<div>
					<button type="submit" class="button">Submit decision</button>
					<a class="button button-secondary" href="${ctx}/lecturer/pending">Cancel</a>
				</div>
			</form>
		</div>
	</c:when>
	<c:otherwise>
		<div class="notice notice-warning">
			<c:choose>
				<c:when test="${postponement.pending}">You can view this application but it is not assigned to you for decision.</c:when>
				<c:otherwise>This application has already been processed and cannot be decided again.</c:otherwise>
			</c:choose>
		</div>
	</c:otherwise>
</c:choose>

<div class="panel">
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
</div>
