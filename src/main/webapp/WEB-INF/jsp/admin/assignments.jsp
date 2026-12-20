<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message}">
	<div class="notice" role="status"><c:out value="${message}"/></div>
</c:if>
<c:if test="${unassignedProgrammes > 0 or unassignedModules > 0}">
	<div class="notice notice-warning" role="alert">
		<strong>Assignments are missing.</strong>
		Students cannot submit postponements for
		<c:out value="${unassignedProgrammes}"/> unassigned programme(s) and
		<c:out value="${unassignedModules}"/> unassigned module(s) until an assignment is configured below.
	</div>
</c:if>
<p class="hint">New applications use the current assignment. Applications that have already been submitted keep their assigned lecturer
	unless you explicitly reassign them on the Postponements screen.</p>

<%-- ===== Programme assignments ===== --%>
<div class="toolbar">
	<h2>Programme assignments</h2>
	<button type="button" class="button" data-dialog="addProgrammeAssignment">Add New Programme Assignment</button>
</div>
<c:choose>
	<c:when test="${not empty programmeAssignments}">
		<div class="table-wrap">
			<table id="programmeAssignmentsTable">
				<thead><tr><th>Programme</th><th>Assigned lecturer (programme coordinator)</th><th>Actions</th></tr></thead>
				<tbody>
					<c:forEach var="assignment" items="${programmeAssignments}">
						<tr>
							<td><c:out value="${assignment.programmeId}"/> <span class="hint">(<c:out value="${assignment.yearCount}"/> year record<c:if test="${assignment.yearCount != 1}">s</c:if>)</span></td>
							<td><c:choose>
								<c:when test="${assignment.assigned}"><c:out value="${assignment.coordinatorName}"/></c:when>
								<c:when test="${assignment.mixed}"><span class="status status-pending">Different coordinators per year &ndash; choose one</span></c:when>
								<c:otherwise><span class="status status-pending">Not assigned</span></c:otherwise></c:choose></td>
							<td><div class="action-pills">
								<button type="button" class="pill pill-view" data-dialog="viewProgrammeAssignment"
									data-programme-id="<c:out value='${assignment.programmeId}'/>"
									data-coordinator-name="<c:out value='${assignment.assigned ? assignment.coordinatorName : "Not assigned"}'/>">View</button>
								<button type="button" class="pill pill-edit" data-dialog="editProgrammeAssignment"
									data-programme-id="<c:out value='${assignment.programmeId}'/>"
									data-lecturer-id="<c:out value='${assignment.coordinatorId}'/>">Edit</button>
								<c:if test="${assignment.assigned}">
									<button type="button" class="pill pill-delete" data-dialog="removeProgrammeAssignment"
										data-programme-id="<c:out value='${assignment.programmeId}'/>"
										data-coordinator-name="<c:out value='${assignment.coordinatorName}'/>">Delete</button>
								</c:if>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">There are no programmes.</p></c:otherwise>
</c:choose>

<%-- ===== Module assignments ===== --%>
<div class="toolbar" style="margin-top:28px">
	<h2>Module assignments</h2>
	<button type="button" class="button" data-dialog="addModuleAssignment">Add New Module Assignment</button>
</div>
<form method="get" action="${ctx}/admin/assignments" class="toolbar">
	<span>
		<label for="programmeFilter">Filter by programme</label>
		<select id="programmeFilter" name="programme" onchange="this.form.submit()">
			<option value="">All programmes</option>
			<c:forEach var="programme" items="${programmeAssignments}">
				<option value="<c:out value='${programme.programmeId}'/>" ${programme.programmeId eq selectedProgramme ? 'selected' : ''}><c:out value="${programme.programmeId}"/></option>
			</c:forEach>
		</select>
		<noscript><button type="submit" class="button button-secondary">Filter</button></noscript>
	</span>
</form>
<c:choose>
	<c:when test="${not empty moduleAssignments}">
		<div class="table-wrap">
			<table id="moduleAssignmentsTable">
				<thead><tr><th>Programme</th><th>Module</th><th>Assigned lecturer</th><th>Actions</th></tr></thead>
				<tbody>
					<c:forEach var="assignment" items="${moduleAssignments}">
						<tr>
							<td><c:out value="${assignment.programmeId}"/></td>
							<td><c:out value="${assignment.moduleName}"/></td>
							<td><c:choose>
								<c:when test="${assignment.assigned}"><c:out value="${assignment.lecturerName}"/></c:when>
								<c:otherwise><span class="status status-pending">Not assigned</span></c:otherwise></c:choose></td>
							<td><div class="action-pills">
								<button type="button" class="pill pill-view" data-dialog="viewModuleAssignment"
									data-programme-id="<c:out value='${assignment.programmeId}'/>"
									data-module-name="<c:out value='${assignment.moduleName}'/>"
									data-lecturer-name="<c:out value='${assignment.assigned ? assignment.lecturerName : "Not assigned"}'/>">View</button>
								<button type="button" class="pill pill-edit" data-dialog="editModuleAssignment"
									data-crn="${assignment.crnNumber}"
									data-programme-id="<c:out value='${assignment.programmeId}'/>"
									data-module-name="<c:out value='${assignment.moduleName}'/>"
									data-lecturer-id="<c:out value='${assignment.lecturerId}'/>">Edit</button>
								<c:if test="${assignment.assigned}">
									<button type="button" class="pill pill-delete" data-dialog="removeModuleAssignment"
										data-crn="${assignment.crnNumber}"
										data-module-name="<c:out value='${assignment.moduleName}'/>"
										data-lecturer-name="<c:out value='${assignment.lecturerName}'/>">Delete</button>
								</c:if>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">There are no modules for this selection.</p></c:otherwise>
</c:choose>

<%-- ===== Popups ===== --%>
<dialog id="viewProgrammeAssignment" class="modal" aria-labelledby="vpaTitle">
	<div class="modal-head"><h2 id="vpaTitle">Programme assignment</h2></div>
	<div class="modal-body"><dl>
		<dt>Programme</dt><dd data-text="programmeId"></dd>
		<dt>Programme coordinator</dt><dd data-text="coordinatorName"></dd>
	</dl></div>
	<div class="modal-actions"><button type="button" class="button button-secondary" data-close-dialog>Close</button></div>
</dialog>

<dialog id="addProgrammeAssignment" class="modal" aria-labelledby="apaTitle">
	<form method="post" action="${ctx}/admin/assignments/programme/assign">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="apaTitle">Add programme assignment</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="apaProgramme">Programme</label>
				<select id="apaProgramme" name="programmeId" required>
					<option value="">Select programme</option>
					<c:forEach var="assignment" items="${programmeAssignments}">
						<option value="<c:out value='${assignment.programmeId}'/>"><c:out value="${assignment.programmeId}"/><c:if test="${assignment.assigned}"> (currently <c:out value="${assignment.coordinatorName}"/>)</c:if></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="apaLecturer">Lecturer</label>
				<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="apaLecturer" aria-label="Search lecturers">
				<select id="apaLecturer" name="lecturerId" required>
					<option value="">Select lecturer</option>
					<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editProgrammeAssignment" class="modal" aria-labelledby="epaTitle">
	<form method="post" action="${ctx}/admin/assignments/programme/assign">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="programmeId">
		<div class="modal-head"><h2 id="epaTitle">Change coordinator for <span data-text="programmeId"></span></h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="epaLecturer">Assigned lecturer</label>
				<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="epaLecturer" aria-label="Search lecturers">
				<select id="epaLecturer" name="lecturerId" required>
					<option value="">Select lecturer</option>
					<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="removeProgrammeAssignment" class="modal" aria-labelledby="rpaTitle">
	<form method="post" action="${ctx}/admin/assignments/programme/remove">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="programmeId">
		<div class="modal-head"><h2 id="rpaTitle">Remove programme assignment</h2></div>
		<div class="modal-body">
			<p>Remove <strong data-text="coordinatorName"></strong> as coordinator of <strong data-text="programmeId"></strong>?</p>
			<p class="hint">Programme postponements cannot be submitted for this programme until a coordinator is assigned. Existing applications are not changed.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Remove</button>
		</div>
	</form>
</dialog>

<dialog id="viewModuleAssignment" class="modal" aria-labelledby="vmaTitle">
	<div class="modal-head"><h2 id="vmaTitle">Module assignment</h2></div>
	<div class="modal-body"><dl>
		<dt>Programme</dt><dd data-text="programmeId"></dd>
		<dt>Module</dt><dd data-text="moduleName"></dd>
		<dt>Assigned lecturer</dt><dd data-text="lecturerName"></dd>
	</dl></div>
	<div class="modal-actions"><button type="button" class="button button-secondary" data-close-dialog>Close</button></div>
</dialog>

<dialog id="addModuleAssignment" class="modal" aria-labelledby="amaTitle">
	<form method="post" action="${ctx}/admin/assignments/module/assign">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="filter" value="<c:out value='${selectedProgramme}'/>">
		<div class="modal-head"><h2 id="amaTitle">Add module assignment</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="amaModule">Module</label>
				<input type="search" class="search-input" placeholder="Search modules by name" data-filter-select="amaModule" aria-label="Search modules">
				<select id="amaModule" name="crn" required>
					<option value="">Select module</option>
					<c:forEach var="assignment" items="${allModuleAssignments}">
						<option value="${assignment.crnNumber}"><c:out value="${assignment.programmeId} - ${assignment.moduleName}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="amaLecturer">Lecturer</label>
				<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="amaLecturer" aria-label="Search lecturers">
				<select id="amaLecturer" name="lecturerId" required>
					<option value="">Select lecturer</option>
					<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editModuleAssignment" class="modal" aria-labelledby="emaTitle">
	<form method="post" action="${ctx}/admin/assignments/module/assign">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="filter" value="<c:out value='${selectedProgramme}'/>">
		<input type="hidden" name="crn">
		<div class="modal-head"><h2 id="emaTitle">Change lecturer for <span data-text="moduleName"></span></h2></div>
		<div class="modal-body">
			<p class="hint">Programme: <span data-text="programmeId"></span></p>
			<div class="form-field"><label for="emaLecturer">Assigned lecturer</label>
				<input type="search" class="search-input" placeholder="Search lecturers by name" data-filter-select="emaLecturer" aria-label="Search lecturers">
				<select id="emaLecturer" name="lecturerId" required>
					<option value="">Select lecturer</option>
					<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="removeModuleAssignment" class="modal" aria-labelledby="rmaTitle">
	<form method="post" action="${ctx}/admin/assignments/module/remove">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="filter" value="<c:out value='${selectedProgramme}'/>">
		<input type="hidden" name="crn">
		<div class="modal-head"><h2 id="rmaTitle">Remove module assignment</h2></div>
		<div class="modal-body">
			<p>Remove <strong data-text="lecturerName"></strong> from <strong data-text="moduleName"></strong>?</p>
			<p class="hint">Postponements for this module cannot be submitted until a lecturer is assigned. Existing applications are not changed.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Remove</button>
		</div>
	</form>
</dialog>
