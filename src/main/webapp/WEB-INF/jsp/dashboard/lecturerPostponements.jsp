<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div id="apiNotice" class="notice" role="status" aria-live="polite" hidden></div>

<h2><c:choose><c:when test="${processedView}">Processed applications</c:when><c:otherwise>Pending applications</c:otherwise></c:choose></h2>
<p class="hint">Only applications assigned to you are shown. For programme postponements you see the individual module applications assigned to you.</p>

<c:choose>
	<c:when test="${not empty postponements}">
		<div class="table-wrap">
			<table id="lecturerApplicationsTable">
				<thead>
					<tr>
						<th>Student</th>
						<th>Programme</th>
						<th>Module</th>
						<th>Type</th>
						<th>Submitted</th>
						<th>Payment status</th>
						<th>Status</th>
						<c:if test="${processedView}"><th>Decided</th></c:if>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="postponement" items="${postponements}">
						<tr data-posting-id="${postponement.posId}">
							<td><c:out value="${empty postponement.studentName ? postponement.studentId : postponement.studentName}"/></td>
							<td><c:set var="offering" value="${offeringByCrn[postponement.crn]}"/>
								<c:choose>
									<c:when test="${not empty offering}"><c:out value="${offering.programmeName}"/> (<c:out value="${offering.programmeCode}"/>), Year <c:out value="${offering.yearNumber}"/><br><span class="muted"><c:out value="${offering.academicYear}"/>, Semester <c:out value="${offering.semesterNumber}"/></span></c:when>
									<c:otherwise><c:out value="${postponement.programmeId}"/></c:otherwise>
								</c:choose></td>
							<td><c:out value="${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}"/> (<c:out value="${postponement.moduleId}"/>), CRN <c:out value="${empty postponement.crnValue ? 'not recorded' : postponement.crnValue}"/></td>
							<td><c:out value="${postponement.programmeApplication ? 'Programme (module)' : 'Module'}"/></td>
							<td><c:choose>
								<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy"/></c:when>
								<c:otherwise><span class="muted">Not recorded</span></c:otherwise></c:choose></td>
							<td><span class="status"><c:out value="${empty postponement.paymentStatus ? 'PENDING' : postponement.paymentStatus}"/></span></td>
							<td data-status-cell><span class="status status-${fn:toLowerCase(postponement.statusLabel)}"><c:out value="${postponement.statusLabel}"/></span></td>
							<c:if test="${processedView}">
								<td><c:if test="${not empty postponement.decisionAt}"><fmt:formatDate value="${postponement.decisionAt}" pattern="dd MMM yyyy HH:mm"/></c:if></td>
							</c:if>
							<td><div class="action-pills">
								<a class="pill ${postponement.pending ? 'pill-edit' : 'pill-view'}" href="${ctx}/admin/postponement/modify/id/${postponement.posId}"><c:out value="${postponement.pending ? 'Review' : 'View'}"/></a>
								<%-- Asynchronous actions (REST API); hidden until postponement-api.js enables them. --%>
								<button type="button" class="pill pill-neutral js-only" hidden data-api-details="${postponement.posId}" aria-expanded="false">Details</button>
								<c:if test="${postponement.pending}">
									<button type="button" class="pill pill-view js-only" hidden data-api-decision="APPROVED">Quick approve</button>
									<button type="button" class="pill pill-delete js-only" hidden data-api-decision="REJECTED">Quick reject</button>
								</c:if>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
		<dialog id="rejectDialog" class="modal" aria-labelledby="rejectDialogTitle">
			<form method="dialog">
				<div class="modal-head"><h2 id="rejectDialogTitle">Reject application</h2></div>
				<div class="modal-body">
					<p>Reject the application of <strong data-text="student"></strong>? The student will see your reason.</p>
					<label for="rejectReason">Reason</label>
					<textarea id="rejectReason" rows="4" maxlength="1000"></textarea>
					<p class="notice notice-warning" data-error role="alert"></p>
				</div>
				<div class="modal-actions">
					<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
					<button type="submit" class="button button-danger">Reject</button>
				</div>
			</form>
		</dialog>
	</c:when>
	<c:otherwise>
		<p class="muted">No applications are available for this view.</p>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${postponementPage}" scope="request"/>
<c:set var="paginationPath" value="${processedView ? '/lecturer/processed' : '/lecturer/pending'}" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Lecturer application pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<c:if test="${not processedView}">
	<h3>Programme applications you coordinate</h3>
	<p class="hint">Oversight only: you can see every module decision, but you can decide only the modules assigned to you.</p>
	<c:choose>
		<c:when test="${not empty oversightApplications}">
			<div class="table-wrap">
				<table id="oversightTable">
					<thead><tr><th>Student</th><th>Programme</th><th>Modules</th><th>Status</th><th>Actions</th></tr></thead>
					<tbody>
						<c:forEach var="application" items="${oversightApplications}">
							<tr>
								<td><c:out value="${application.studentName}"/></td>
								<td><c:out value="${application.programmeId}"/></td>
								<td><c:out value="${application.approvedCount}"/> approved, <c:out value="${application.pendingCount}"/> pending, <c:out value="${application.rejectedCount}"/> rejected</td>
								<td><span class="status status-${fn:toLowerCase(fn:substringBefore(application.overallStatus, ' '))}"><c:out value="${application.overallStatus}"/></span></td>
								<td><div class="action-pills"><a class="pill pill-view" href="${ctx}/lecturer/applications/group/${application.groupId}">View</a></div></td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</div>
		</c:when>
		<c:otherwise><p class="muted">No programme applications are assigned to your oversight.</p></c:otherwise>
	</c:choose>
	<c:set var="paginationResult" value="${oversightApplicationPage}" scope="request"/>
	<c:set var="paginationPath" value="/lecturer/pending" scope="request"/>
	<c:set var="paginationPageParameter" value="oversightPage" scope="request"/>
	<c:set var="paginationLabel" value="Programme oversight pagination" scope="request"/>
	<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>
</c:if>
