<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:choose>
	<c:when test="${studentView}"><p><a href="${ctx}/student/applications">&larr; Back to my applications</a></p></c:when>
	<c:when test="${lecturerView}"><p><a href="${ctx}/lecturer/pending">&larr; Back to pending applications</a></p></c:when>
	<c:otherwise><p><a href="${ctx}/admin/postponement/listall">&larr; Back to postponements</a></p></c:otherwise>
</c:choose>

<div class="toolbar">
	<h2>Programme postponement application</h2>
	<c:if test="${not studentView and not lecturerView}">
		<button type="button" class="button" data-dialog="reassignCoordinator">Reassign oversight</button>
	</c:if>
</div>
<div class="panel">
	<dl class="detail-list">
		<dt>Student</dt><dd><c:out value="${application.studentName}"/> (<c:out value="${application.studentId}"/>)</dd>
		<dt>Programme</dt><dd><c:out value="${application.programmeId}"/></dd>
		<dt>Programme coordinator</dt><dd><c:out value="${empty application.coordinatorName ? 'Not recorded' : application.coordinatorName}"/></dd>
		<dt>Overall status</dt><dd><span class="status status-${fn:toLowerCase(fn:substringBefore(application.overallStatus, ' '))}"><c:out value="${application.overallStatus}"/></span></dd>
		<dt>Student's reason</dt><dd><c:out value="${empty application.reason ? 'Not recorded' : application.reason}"/></dd>
		<c:if test="${application.documentPosId > 0}">
			<dt>Supporting document</dt><dd><a href="${ctx}/admin/postponement/downloadForm/id/${application.documentPosId}" target="_blank">Download</a></dd>
		</c:if>
	</dl>
	<div class="summary">
		<span class="status status-approved"><c:out value="${application.approvedCount}"/> approved</span>
		<span class="status status-pending"><c:out value="${application.pendingCount}"/> pending</span>
		<span class="status status-rejected"><c:out value="${application.rejectedCount}"/> rejected</span>
		<c:if test="${application.withdrawnCount > 0}"><span class="status status-withdrawn"><c:out value="${application.withdrawnCount}"/> withdrawn</span></c:if>
	</div>
</div>

<div class="panel">
	<h3>Progress</h3>
	<ol class="progress-steps">
		<li class="done"><strong>Programme application submitted</strong>
			<small><c:choose>
				<c:when test="${not empty application.submittedAt}"><fmt:formatDate value="${application.submittedAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
				<c:otherwise>Date not recorded</c:otherwise></c:choose></small></li>
		<c:choose>
			<c:when test="${not empty application.documentReceivedAt}">
				<li class="done"><strong>Supporting document received</strong>
					<small><fmt:formatDate value="${application.documentReceivedAt}" pattern="dd MMM yyyy HH:mm"/></small></li>
			</c:when>
			<c:otherwise><li class="unknown"><strong>Supporting document received</strong><small>Receipt not recorded</small></li></c:otherwise>
		</c:choose>
		<c:choose>
			<c:when test="${application.pendingCount > 0}">
				<li class="current"><strong>Lecturer review</strong>
					<small><c:out value="${application.pendingCount}"/> of <c:out value="${fn:length(application.modules)}"/> modules awaiting review</small></li>
				<li><strong>Individual module decisions</strong>
					<small><c:out value="${application.approvedCount + application.rejectedCount}"/> of <c:out value="${fn:length(application.modules)}"/> decided</small></li>
				<li><strong>Overall programme outcome</strong><small>Pending</small></li>
			</c:when>
			<c:otherwise>
				<li class="done"><strong>Lecturer review</strong><small>Complete</small></li>
				<li class="done"><strong>Individual module decisions</strong>
					<small><c:out value="${application.approvedCount + application.rejectedCount}"/> decided</small></li>
				<li class="done"><strong>Overall programme outcome: <c:out value="${application.overallStatus}"/></strong></li>
			</c:otherwise>
		</c:choose>
	</ol>
</div>

<div class="panel">
	<h3>Module decisions</h3>
	<p class="hint">Each module is decided separately by its own lecturer. Approving or rejecting one module does not decide the others.</p>
	<div class="table-wrap">
		<table id="moduleDecisionsTable">
			<thead><tr><th>Programme year</th><th>Module</th><th>Semester</th><th>Assigned lecturer</th><th>Decision</th><th>Comments</th><th>Decided</th></tr></thead>
			<tbody>
				<c:forEach var="module" items="${application.modules}">
					<c:set var="offering" value="${offeringByCrn[module.crn]}"/>
					<tr>
						<td><c:choose>
							<c:when test="${not empty offering}"><c:out value="${offering.programmeName}"/> (<c:out value="${offering.programmeCode}"/>), Year <c:out value="${offering.yearNumber}"/></c:when>
							<c:otherwise><c:out value="${application.programmeId}"/></c:otherwise></c:choose></td>
						<td><c:out value="${empty module.moduleName ? module.moduleId : module.moduleName}"/> (<c:out value="${module.moduleId}"/>), CRN <c:out value="${empty module.crnValue ? 'not recorded' : module.crnValue}"/></td>
						<td><c:choose>
							<c:when test="${not empty offering}"><c:out value="${offering.academicYear}"/>, Semester <c:out value="${offering.semesterNumber}"/></c:when>
							<c:otherwise><span class="muted">Not recorded</span></c:otherwise></c:choose></td>
						<td><c:out value="${empty module.lecturerName ? module.lectId : module.lecturerName}"/></td>
						<td><span class="status status-${fn:toLowerCase(module.statusLabel)}"><c:out value="${module.statusLabel}"/></span></td>
						<td><c:out value="${module.rejectionReason}"/></td>
						<td><c:choose>
							<c:when test="${not empty module.decisionAt}"><fmt:formatDate value="${module.decisionAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
							<c:otherwise><span class="muted">&ndash;</span></c:otherwise></c:choose></td>
					</tr>
				</c:forEach>
			</tbody>
		</table>
	</div>
</div>

<c:if test="${not studentView and not lecturerView}">
	<dialog id="reassignCoordinator" class="modal" aria-labelledby="reassignCoordinatorTitle">
		<form method="post" action="${ctx}/admin/postponement/group/${application.groupId}/coordinator">
			<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
			<div class="modal-head"><h2 id="reassignCoordinatorTitle">Reassign oversight of this application</h2></div>
			<div class="modal-body">
				<p>Currently overseen by <strong><c:out value="${empty application.coordinatorName ? 'nobody' : application.coordinatorName}"/></strong>.
					Module lecturers and decisions are not affected.</p>
				<div class="form-field"><label for="groupCoordinator">New programme coordinator</label>
					<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="groupCoordinator" aria-label="Search lecturers">
					<select id="groupCoordinator" name="lecturerId" required>
						<option value="">Select lecturer</option>
						<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
					</select></div>
				<div class="form-field"><label for="groupCoordinatorReason">Reason for reassignment</label>
					<textarea id="groupCoordinatorReason" name="reason" required maxlength="1000"></textarea></div>
			</div>
			<div class="modal-actions">
				<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
				<button type="submit" class="button">Reassign</button>
			</div>
		</form>
	</dialog>
</c:if>

<c:if test="${studentView and application.withdrawable}">
	<button type="button" class="button button-danger" data-dialog="withdrawGroup" data-group-id="${application.groupId}">Withdraw pending modules</button>
	<dialog id="withdrawGroup" class="modal" aria-labelledby="withdrawGroupTitle">
		<form method="post" action="${ctx}/student/applications" data-action-template="${ctx}/student/applications/withdraw/group/{groupId}">
			<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
			<div class="modal-head"><h2 id="withdrawGroupTitle">Withdraw programme application</h2></div>
			<div class="modal-body"><p>Withdraw the modules that are still pending? Modules already decided are not changed.</p></div>
			<div class="modal-actions">
				<button type="button" class="button button-secondary" data-close-dialog>Keep application</button>
				<button type="submit" class="button button-danger">Withdraw</button>
			</div>
		</form>
	</dialog>
</c:if>
