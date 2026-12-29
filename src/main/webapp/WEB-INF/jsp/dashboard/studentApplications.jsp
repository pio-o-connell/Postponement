<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="paymentRequired" value="${false}"/>
<c:forEach var="application" items="${programmeApplications}">
	<c:if test="${application.withdrawable and application.paymentStatus ne 'SUCCEEDED'}">
		<c:set var="paymentRequired" value="${true}"/>
	</c:if>
</c:forEach>
<c:forEach var="postponement" items="${moduleApplications}">
	<c:if test="${postponement.pending and postponement.paymentStatus ne 'SUCCEEDED'}">
		<c:set var="paymentRequired" value="${true}"/>
	</c:if>
</c:forEach>

<div class="toolbar">
	<h2>My postponement applications</h2>
	<c:if test="${not empty moduleApplications or not empty programmeApplications}">
		<button type="button" id="refreshApplications" class="button button-secondary js-only" hidden>Refresh status</button>
	</c:if>
	<a class="button" href="${ctx}/student/submit">Submit a postponement</a>
</div>
<div id="apiNotice" class="notice" role="status" aria-live="polite" hidden></div>
<c:if test="${paymentRequired}">
	<div id="paymentRequiredNotice" class="notice notice-warning" role="status">
		<strong>Payment required</strong>
		<p>A pending application on this page cannot proceed to lecturer review until payment has been successfully completed.</p>
	</div>
</c:if>

<h3>Programme applications</h3>
<c:choose>
	<c:when test="${not empty programmeApplications}">
		<div class="table-wrap">
			<table id="programmeApplicationsTable">
				<thead><tr><th>Type</th><th>Programme</th><th>Modules</th><th>Submitted</th><th>Fee</th><th>Payment status</th><th>Status</th><th>Document</th><th>Actions</th></tr></thead>
				<tbody>
					<c:forEach var="application" items="${programmeApplications}">
						<tr data-group-id="${application.groupId}">
							<td>Programme</td>
							<td><c:out value="${application.programmeId}"/></td>
							<td><c:out value="${application.moduleCount}"/>:
								<c:out value="${application.approvedCount}"/> approved,
								<c:out value="${application.pendingCount}"/> pending,
								<c:out value="${application.rejectedCount}"/> rejected<c:if test="${application.withdrawnCount > 0}">,
								<c:out value="${application.withdrawnCount}"/> withdrawn</c:if></td>
							<td><c:choose>
								<c:when test="${not empty application.submittedAt}"><fmt:formatDate value="${application.submittedAt}" pattern="dd MMM yyyy"/></c:when>
								<c:otherwise><span class="muted">Not recorded</span></c:otherwise></c:choose></td>
							<td>&euro;<c:choose><c:when test="${application.feeMinor ne null}">${application.feeMinor / 100}</c:when><c:otherwise>100.00</c:otherwise></c:choose></td>
							<td><span class="status"><c:out value="${empty application.paymentStatus ? 'PENDING' : application.paymentStatus}"/></span></td>
							<td data-status-cell><span class="status status-${fn:toLowerCase(fn:substringBefore(application.overallStatus, ' '))}"><c:out value="${application.overallStatus}"/></span></td>
							<td><c:if test="${application.documentPosId > 0}"><a href="${ctx}/admin/postponement/downloadForm/id/${application.documentPosId}" target="_blank">Document</a></c:if></td>
							<td><div class="action-pills">
								<a class="pill pill-view" href="${ctx}/student/applications/group/${application.groupId}">View details</a>
								<c:if test="${application.paymentStatus ne 'SUCCEEDED'}">
									<form method="post" action="${ctx}/student/payments/pay/PROGRAMME/${application.groupId}">
										<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
										<button type="submit" class="pill pill-view">Pay Now</button>
									</form>
								</c:if>
								<c:if test="${application.paymentStatus eq 'SUCCEEDED'}">
									<a class="pill pill-view" href="${ctx}/student/payments/details/PROGRAMME/${application.groupId}">View Payment</a>
								</c:if>
								<c:if test="${application.withdrawable}">
									<button type="button" class="pill pill-delete" data-dialog="withdrawProgramme"
										data-group-id="${application.groupId}"
										data-programme-id="<c:out value='${application.programmeId}'/>">Withdraw</button>
								</c:if>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">You have not submitted a programme postponement.</p></c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${programmeApplicationPage}" scope="request"/>
<c:set var="paginationPath" value="/student/applications" scope="request"/>
<c:set var="paginationPageParameter" value="programmePage" scope="request"/>
<c:set var="paginationLabel" value="Programme application pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<h3>Module applications</h3>
<c:choose>
	<c:when test="${not empty moduleApplications}">
		<div class="table-wrap">
			<table id="moduleApplicationsTable">
				<thead><tr><th>Type</th><th>Programme</th><th>Module</th><th>Submitted</th><th>Fee</th><th>Payment status</th><th>Status</th><th>Lecturer's decision</th><th>Document</th><th>Actions</th></tr></thead>
				<tbody>
					<c:forEach var="postponement" items="${moduleApplications}">
						<tr data-module-id="${postponement.posId}">
							<td>Module</td>
							<td><c:set var="offering" value="${offeringByCrn[postponement.crn]}"/>
								<c:choose>
									<c:when test="${not empty offering}"><c:out value="${offering.programmeName}"/> (<c:out value="${offering.programmeCode}"/>), Year <c:out value="${offering.yearNumber}"/><br><span class="muted"><c:out value="${offering.academicYear}"/>, Semester <c:out value="${offering.semesterNumber}"/></span></c:when>
									<c:otherwise><c:out value="${postponement.programmeId}"/></c:otherwise>
								</c:choose></td>
							<td><c:out value="${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}"/> (<c:out value="${postponement.moduleId}"/>), CRN <c:out value="${empty postponement.crnValue ? 'not recorded' : postponement.crnValue}"/></td>
							<td><c:choose>
								<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy"/></c:when>
								<c:otherwise><span class="muted">Not recorded</span></c:otherwise></c:choose></td>
							<td>&euro;<c:choose><c:when test="${postponement.feeMinor ne null}">${postponement.feeMinor / 100}</c:when><c:otherwise>50.00</c:otherwise></c:choose></td>
							<td><span class="status"><c:out value="${empty postponement.paymentStatus ? 'PENDING' : postponement.paymentStatus}"/></span></td>
							<td data-status-cell><span class="status status-${fn:toLowerCase(postponement.statusLabel)}"><c:out value="${postponement.statusLabel}"/></span></td>
							<td data-decision-cell><c:choose>
								<c:when test="${postponement.approved}">Approved</c:when>
								<c:when test="${postponement.rejected}">Rejected<c:if test="${not empty postponement.rejectionReason}">: <c:out value="${postponement.rejectionReason}"/></c:if></c:when>
								<c:otherwise><span class="muted">&ndash;</span></c:otherwise></c:choose></td>
							<td><a href="${ctx}/admin/postponement/downloadForm/id/${postponement.posId}" target="_blank">Document</a></td>
							<td><div class="action-pills">
								<a class="pill pill-view" href="${ctx}/student/applications/id/${postponement.posId}">View details</a>
								<c:if test="${postponement.paymentStatus ne 'SUCCEEDED'}">
									<form method="post" action="${ctx}/student/payments/pay/MODULE/${postponement.posId}">
										<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
										<button type="submit" class="pill pill-view">Pay Now</button>
									</form>
								</c:if>
								<c:if test="${postponement.paymentStatus eq 'SUCCEEDED'}">
									<a class="pill pill-view" href="${ctx}/student/payments/details/MODULE/${postponement.posId}">View Payment</a>
								</c:if>
								<c:if test="${postponement.pending}">
									<button type="button" class="pill pill-delete" data-dialog="withdrawModule"
										data-id="${postponement.posId}"
										data-module-name="<c:out value='${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}'/>">Withdraw</button>
								</c:if>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">You have not submitted a module postponement.</p></c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${moduleApplicationPage}" scope="request"/>
<c:set var="paginationPath" value="/student/applications" scope="request"/>
<c:set var="paginationPageParameter" value="modulePage" scope="request"/>
<c:set var="paginationLabel" value="Module application pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="withdrawModule" class="modal" aria-labelledby="withdrawModuleTitle">
	<form method="post" action="${ctx}/student/applications" data-action-template="${ctx}/student/applications/withdraw/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="withdrawModuleTitle">Withdraw application</h2></div>
		<div class="modal-body">
			<p>Withdraw your pending postponement application for <strong data-text="moduleName"></strong>?</p>
			<p class="hint">Only pending applications can be withdrawn. The record is kept for your history.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Keep application</button>
			<button type="submit" class="button button-danger">Withdraw</button>
		</div>
	</form>
</dialog>

<dialog id="withdrawProgramme" class="modal" aria-labelledby="withdrawProgrammeTitle">
	<form method="post" action="${ctx}/student/applications" data-action-template="${ctx}/student/applications/withdraw/group/{groupId}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="withdrawProgrammeTitle">Withdraw programme application</h2></div>
		<div class="modal-body">
			<p>Withdraw the modules of your <strong data-text="programmeId"></strong> programme application that are still pending?</p>
			<p class="hint">Modules that a lecturer has already decided are not changed.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Keep application</button>
			<button type="submit" class="button button-danger">Withdraw</button>
		</div>
	</form>
</dialog>
