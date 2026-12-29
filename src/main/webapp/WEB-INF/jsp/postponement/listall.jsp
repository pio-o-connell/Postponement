<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2>Postponement applications</h2>
	<div class="action-pills">
		<c:url var="postponementArchiveToggleUrl" value="/admin/postponement/listall">
			<c:param name="archived" value="${not showArchived}"/>
		</c:url>
		<c:choose>
			<c:when test="${showArchived}"><a class="pill pill-neutral" href="${postponementArchiveToggleUrl}">Hide archived</a></c:when>
			<c:otherwise><a class="pill pill-neutral" href="${postponementArchiveToggleUrl}">Show archived</a></c:otherwise>
		</c:choose>
		<button type="button" class="button" data-dialog="addPostponement">Add New Postponement</button>
	</div>
</div>

<c:choose>
	<c:when test="${not empty postponements}">
		<div class="table-wrap">
			<table id="myTable">
				<thead>
					<tr>
						<th>Application</th>
						<th>Student</th>
						<th>Programme</th>
						<th>Module</th>
						<th>Type</th>
						<th>Assigned lecturer</th>
						<th>Status</th>
						<th>Submitted</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="postponement" items="${postponements}">
						<c:set var="studentLabel" value="${empty postponement.studentName ? postponement.studentId : postponement.studentName}"/>
						<c:set var="moduleLabel" value="${empty postponement.moduleName ? postponement.moduleId : postponement.moduleName}"/>
						<c:set var="lecturerLabel" value="${empty postponement.lecturerName ? postponement.lectId : postponement.lecturerName}"/>
						<tr>
							<td><c:out value="${postponement.posId}"/></td>
							<td><c:out value="${studentLabel}"/></td>
							<td><c:out value="${postponement.programmeId}"/></td>
							<td><c:out value="${moduleLabel}"/> (<c:out value="${postponement.moduleId}"/>), CRN <c:out value="${empty postponement.crnValue ? 'not recorded' : postponement.crnValue}"/></td>
							<td><c:choose>
								<c:when test="${postponement.programmeApplication}">
									<a href="${ctx}/admin/postponement/group/${postponement.groupId}">Programme</a>
								</c:when>
								<c:otherwise>Module</c:otherwise>
							</c:choose></td>
							<td><c:out value="${lecturerLabel}"/></td>
							<td><span class="status status-${fn:toLowerCase(postponement.statusLabel)}"><c:out value="${postponement.statusLabel}"/></span>
								<c:if test="${not empty postponement.decisionAt or postponement.approved or postponement.rejected}">
									<c:if test="${not empty postponement.decisionLecturerName}"><br><small class="muted">by <c:out value="${postponement.decisionLecturerName}"/></small></c:if>
								</c:if></td>
							<td><c:choose>
								<c:when test="${not empty postponement.submittedAt}"><fmt:formatDate value="${postponement.submittedAt}" pattern="dd MMM yyyy HH:mm"/></c:when>
								<c:otherwise><span class="muted">Not recorded</span></c:otherwise>
							</c:choose></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewPostponement"
										data-fetch-url="${ctx}/admin/postponement/detail/id/${postponement.posId}">View</button>
									<c:choose>
										<c:when test="${postponement.archived}">
											<form class="inline" method="post" action="${ctx}/admin/postponement/restore/id/${postponement.posId}">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
											<button type="button" class="pill pill-edit" data-dialog="editPostponement"
												data-id="${postponement.posId}"
												data-reason="<c:out value='${postponement.reason}'/>"
												data-approval="<c:out value='${postponement.approval}'/>"
												data-rejection-reason="<c:out value='${postponement.rejectionReason}'/>"
												data-student-name="<c:out value='${studentLabel}'/>"
												data-module-name="<c:out value='${moduleLabel}'/>">Edit</button>
											<c:if test="${not postponement.withdrawn}">
												<button type="button" class="pill pill-neutral" data-dialog="reassignPostponement"
													data-id="${postponement.posId}"
													data-student-name="<c:out value='${studentLabel}'/>"
													data-module-name="<c:out value='${moduleLabel}'/>"
													data-lecturer-name="<c:out value='${lecturerLabel}'/>">Reassign</button>
											</c:if>
											<button type="button" class="pill pill-delete" data-dialog="deletePostponement"
												data-id="${postponement.posId}"
												data-student-name="<c:out value='${studentLabel}'/>"
												data-module-name="<c:out value='${moduleLabel}'/>">Delete</button>
										</c:otherwise>
									</c:choose>
								</div>
							</td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise>
		<div class="notification warning">No postponements found.</div>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${postponementPage}" scope="request"/>
<c:set var="paginationPath" value="/admin/postponement/listall" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Postponement list pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="viewPostponement" class="modal" aria-labelledby="viewPostponementTitle">
	<div class="modal-head"><h2 id="viewPostponementTitle">Application details and history</h2></div>
	<div class="modal-body"><div data-fragment>Loading...</div></div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addPostponement" class="modal" aria-labelledby="addPostponementTitle">
	<form method="post" action="${ctx}/admin/postponement/create">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addPostponementTitle">Create a postponement administratively</h2></div>
		<div class="modal-body">
			<p class="hint">The application is routed automatically to the lecturer currently assigned to the module.
				Use this only when a student cannot submit the application themselves.</p>
			<div class="form-field"><label for="addPostponementType">Type</label>
				<select id="addPostponementType" name="type">
					<option value="module">Module postponement</option>
					<option value="programme">Programme postponement (all registered modules)</option>
				</select></div>
			<div class="form-field"><label for="addPostponementRegistration">Student and module (module postponement)</label>
				<input type="search" class="search-input" placeholder="Search by name" data-filter-select="addPostponementRegistration" aria-label="Search students and modules">
				<select id="addPostponementRegistration" name="registration">
					<option value="">Select student and module</option>
					<c:forEach var="registration" items="${registrations}">
						<option value="<c:out value='${registration.choiceValue}'/>"><c:out value="${registration.studentName} - ${registration.moduleName}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addPostponementStudent">Student (programme postponement)</label>
				<select id="addPostponementStudent" name="studentId">
					<option value="">Select student</option>
					<c:forEach var="student" items="${students}">
						<option value="<c:out value='${student.studentId}'/>"><c:out value="${student.firstName} ${student.lastName}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addPostponementReason">Reason for postponement</label>
				<textarea id="addPostponementReason" name="reason" required maxlength="1000"></textarea></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Create</button>
		</div>
	</form>
</dialog>

<dialog id="editPostponement" class="modal" aria-labelledby="editPostponementTitle">
	<form method="post" action="${ctx}/admin/postponement/listall" data-action-template="${ctx}/admin/postponement/correct/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="editPostponementTitle">Edit application <span data-text="id"></span></h2></div>
		<div class="modal-body">
			<p><strong data-text="studentName"></strong> &ndash; <span data-text="moduleName"></span></p>
			<div class="notice notice-warning">Corrections never erase an academic decision: the previous value, the new value,
				who changed it and why are kept in the application history.</div>
			<div class="form-field"><label for="editPostponementReason">Student's reason</label>
				<textarea id="editPostponementReason" name="reason" maxlength="1000"></textarea></div>
			<div class="form-field"><label for="editPostponementApproval">Status</label>
				<select id="editPostponementApproval" name="approval">
					<option value="False">Pending</option>
					<option value="True">Approved</option>
					<option value="Rejected">Rejected</option>
					<option value="Withdrawn">Withdrawn</option>
				</select></div>
			<div class="form-field"><label for="editPostponementRejection">Rejection reason</label>
				<textarea id="editPostponementRejection" name="rejectionReason" maxlength="1000"></textarea></div>
			<div class="form-field"><label for="editPostponementCorrection">Reason for correcting the decision</label>
				<textarea id="editPostponementCorrection" name="correctionReason" maxlength="1000"></textarea>
				<span class="hint">Required when the status or rejection reason is changed.</span></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="reassignPostponement" class="modal" aria-labelledby="reassignPostponementTitle">
	<form method="post" action="${ctx}/admin/postponement/listall" data-action-template="${ctx}/admin/postponement/reassign/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="reassignPostponementTitle">Reassign application <span data-text="id"></span></h2></div>
		<div class="modal-body">
			<p><strong data-text="studentName"></strong> &ndash; <span data-text="moduleName"></span><br>
				Currently assigned to <strong data-text="lecturerName"></strong></p>
			<div class="form-field"><label for="reassignLecturer">New lecturer</label>
				<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="reassignLecturer" aria-label="Search lecturers">
				<select id="reassignLecturer" name="lecturerId" required>
					<option value="">Select lecturer</option>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="reassignReason">Reason for reassignment</label>
				<textarea id="reassignReason" name="reason" required maxlength="1000"></textarea></div>
			<p class="hint">The previous lecturer, new lecturer, date and time, administrator and reason are recorded. Any existing decision is kept.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Reassign</button>
		</div>
	</form>
</dialog>

<dialog id="deletePostponement" class="modal" aria-labelledby="deletePostponementTitle">
	<form method="post" action="${ctx}/admin/postponement/listall" data-action-template="${ctx}/admin/postponement/delete/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deletePostponementTitle">Delete application</h2></div>
		<div class="modal-body">
			<p>Delete application <strong data-text="id"></strong> for <strong data-text="studentName"></strong>
				(<span data-text="moduleName"></span>)?</p>
			<p class="hint">To preserve academic history the record is archived rather than physically deleted. It is hidden from
				students and lecturers and can be restored from the archived list.</p>
			<div class="form-field"><label for="deletePostponementReason">Reason (optional)</label>
				<textarea id="deletePostponementReason" name="reason" maxlength="1000"></textarea></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
