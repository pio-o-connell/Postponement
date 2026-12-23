<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message and fn:startsWith(message, 'List of')}">
	<div class="message" role="status"><h4><c:out value="${message}"/></h4></div>
</c:if>

<div class="toolbar">
	<h2>Modules</h2>
	<div class="action-pills">
		<c:url var="moduleArchiveToggleUrl" value="/admin/module/listall">
			<c:param name="archived" value="${not showArchived}"/>
			<c:param name="size" value="${modulePage.pageSize}"/>
		</c:url>
		<c:choose>
			<c:when test="${showArchived}"><a class="pill pill-neutral" href="${moduleArchiveToggleUrl}">Hide archived</a></c:when>
			<c:otherwise>
				<a class="pill pill-neutral" href="${moduleArchiveToggleUrl}">Show archived</a>
				<button type="button" class="button" data-dialog="addModule">Add New Module</button>
			</c:otherwise>
		</c:choose>
	</div>
</div>

<c:choose>
	<c:when test="${not empty modules}">
		<div class="table-wrap">
			<table id="myTable">
				<thead>
					<tr>
						<th>Module ID</th>
						<th>CRN</th>
						<th>Module name</th>
						<th>Lecturer</th>
						<th>Semester</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="module" items="${modules}">
						<c:set var="lecturerName" value=""/>
						<c:forEach var="lecturer" items="${lecturers}">
							<c:if test="${lecturer.lectId eq module.lectId}">
								<c:set var="lecturerName" value="${lecturer.firstName} ${lecturer.lastName}"/>
							</c:if>
						</c:forEach>
						<tr>
							<td><a href="${ctx}/admin/module/list/id/<c:out value='${module.moduleId}'/>" class="ui-btn ui-corner-all"><c:out value="${module.moduleId}"/></a></td>
							<td><h3><c:out value="${module.crnNumber}"/></h3></td>
							<td><h3><c:out value="${module.name}"/></h3></td>
							<td><c:choose>
								<c:when test="${not empty lecturerName}"><c:out value="${lecturerName}"/></c:when>
								<c:otherwise><span class="status status-pending">Unassigned</span></c:otherwise>
							</c:choose></td>
							<td><c:out value="${module.semesterId}"/></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewModule"
										data-module-id="<c:out value='${module.moduleId}'/>"
										data-crn-number="<c:out value='${module.crnNumber}'/>"
										data-name="<c:out value='${module.name}'/>"
										data-lecturer-name="<c:out value='${empty lecturerName ? "Unassigned" : lecturerName}'/>"
										data-semester-id="<c:out value='${module.semesterId}'/>">View</button>
									<c:choose>
										<c:when test="${showArchived}">
											<form class="inline" method="post" action="${ctx}/admin/module/restore/id/<c:out value='${module.moduleId}'/>/crn/${module.crnNumber}">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
									<button type="button" class="pill pill-edit" data-dialog="editModule"
										data-module-id="<c:out value='${module.moduleId}'/>"
										data-crn-number="<c:out value='${module.crnNumber}'/>"
										data-name="<c:out value='${module.name}'/>"
										data-lect-id="<c:out value='${module.lectId}'/>"
										data-semester-id="<c:out value='${module.semesterId}'/>">Edit</button>
									<button type="button" class="pill pill-delete" data-dialog="deleteModule"
										data-module-id="<c:out value='${module.moduleId}'/>"
										data-crn-number="<c:out value='${module.crnNumber}'/>"
										data-name="<c:out value='${module.name}'/>">Delete</button>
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
		<div class="notification warning">No modules.</div>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${modulePage}" scope="request"/>
<c:set var="paginationPath" value="/admin/module/listall" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Module list pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="viewModule" class="modal" aria-labelledby="viewModuleTitle">
	<div class="modal-head"><h2 id="viewModuleTitle">Module details</h2></div>
	<div class="modal-body">
		<dl>
			<dt>Module ID</dt><dd data-text="moduleId"></dd>
			<dt>CRN</dt><dd data-text="crnNumber"></dd>
			<dt>Name</dt><dd data-text="name"></dd>
			<dt>Lecturer</dt><dd data-text="lecturerName"></dd>
			<dt>Semester</dt><dd data-text="semesterId"></dd>
		</dl>
	</div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addModule" class="modal" aria-labelledby="addModuleTitle">
	<form method="post" action="${ctx}/admin/module/addModule">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addModuleTitle">Add new module</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addModuleId">Module ID</label>
				<input id="addModuleId" name="moduleId" required minlength="2" maxlength="10"></div>
			<div class="form-field"><label for="addModuleCrn">CRN</label>
				<input id="addModuleCrn" name="crnNumber" type="number" min="1" required></div>
			<div class="form-field"><label for="addModuleName">Module name</label>
				<input id="addModuleName" name="name" required minlength="2" maxlength="45"></div>
			<div class="form-field"><label for="addModuleLecturer">Lecturer</label>
				<select id="addModuleLecturer" name="lectId">
					<option value="">Unassigned</option>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addModuleSemester">Semester</label>
				<select id="addModuleSemester" name="semesterId" required>
					<c:forEach var="semester" items="${semesters}">
						<option value="<c:out value='${semester.semesterId}'/>"><c:out value="${semester.semesterId}"/></option>
					</c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editModule" class="modal" aria-labelledby="editModuleTitle">
	<form method="post" action="${ctx}/admin/module/update">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="moduleId">
		<input type="hidden" name="crnNumber">
		<div class="modal-head"><h2 id="editModuleTitle">Edit module <span data-text="moduleId"></span> (CRN <span data-text="crnNumber"></span>)</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="editModuleName">Module name</label>
				<input id="editModuleName" name="name" required minlength="2" maxlength="45"></div>
			<div class="form-field"><label for="editModuleLecturer">Lecturer</label>
				<select id="editModuleLecturer" name="lectId">
					<option value="">Unassigned</option>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select>
				<span class="hint">Existing applications keep the lecturer they were assigned to.</span></div>
			<div class="form-field"><label for="editModuleSemester">Semester</label>
				<select id="editModuleSemester" name="semesterId" required>
					<c:forEach var="semester" items="${semesters}">
						<option value="<c:out value='${semester.semesterId}'/>"><c:out value="${semester.semesterId}"/></option>
					</c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="deleteModule" class="modal" aria-labelledby="deleteModuleTitle">
	<form method="post" action="${ctx}/admin/module/listall" data-action-template="${ctx}/admin/module/delete/id/{moduleId}/crn/{crnNumber}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteModuleTitle">Delete module</h2></div>
		<div class="modal-body">
			<p>Are you sure you want to delete <strong><span data-text="name"></span></strong>
				(<span data-text="moduleId"></span>, CRN <span data-text="crnNumber"></span>)?</p>
			<p class="hint">Modules that have postponement applications are archived instead of deleted so that history is preserved; archived modules can be restored.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
