<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2>Modules</h2>
	<div class="action-pills">
		<c:url var="moduleArchiveToggleUrl" value="/admin/module/listall">
			<c:param name="archived" value="${not showArchived}"/>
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
	<c:when test="${not empty offerings}">
		<div class="table-wrap">
			<table id="myTable">
				<thead>
					<tr>
						<th>Programme</th>
						<th>Year</th>
						<th>Module</th>
						<th>CRN</th>
						<th>Academic year</th>
						<th>Semester</th>
						<th>Lecturer</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="o" items="${offerings}">
						<c:set var="lecturerLabel" value="${empty o.lecturerId ? 'Unassigned' : o.lecturerName}"/>
						<tr>
							<td><c:out value="${o.programmeName}"/> (<c:out value="${o.programmeCode}"/>)</td>
							<td>Year <c:out value="${o.yearNumber}"/></td>
							<td><h3><c:out value="${o.moduleName}"/> (<c:out value="${o.moduleCode}"/>)</h3></td>
							<td><h3><c:out value="${o.crn}"/></h3></td>
							<td><c:out value="${o.academicYear}"/></td>
							<td>Semester <c:out value="${o.semesterNumber}"/></td>
							<td><c:choose>
								<c:when test="${not empty o.lecturerId}"><c:out value="${o.lecturerName}"/></c:when>
								<c:otherwise><span class="status status-pending">Unassigned</span></c:otherwise>
							</c:choose></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewModule"
										data-programme-label="<c:out value='${o.programmeName} (${o.programmeCode})'/>"
										data-year-label="Year <c:out value='${o.yearNumber}'/>"
										data-module-label="<c:out value='${o.moduleName} (${o.moduleCode})'/>"
										data-crn-number="<c:out value='${o.crn}'/>"
										data-academic-year="<c:out value='${o.academicYear}'/>"
										data-semester-label="Semester <c:out value='${o.semesterNumber}'/>"
										data-lecturer-name="<c:out value='${lecturerLabel}'/>">View</button>
									<c:choose>
										<c:when test="${showArchived}">
											<form class="inline" method="post" action="${ctx}/admin/module/restore/crn/${o.crn}">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
									<button type="button" class="pill pill-edit" data-dialog="editModule"
										data-programme-label="<c:out value='${o.programmeName} (${o.programmeCode})'/>"
										data-year-label="Year <c:out value='${o.yearNumber}'/>"
										data-module-label="<c:out value='${o.moduleName} (${o.moduleCode})'/>"
										data-crn-number="<c:out value='${o.crn}'/>"
										data-lect-id="<c:out value='${o.lecturerId}'/>"
										data-semester="<c:out value='${o.academicYear}|${o.semesterNumber}'/>">Edit</button>
									<button type="button" class="pill pill-delete" data-dialog="deleteModule"
										data-module-label="<c:out value='${o.moduleName} (${o.moduleCode})'/>"
										data-programme-label="<c:out value='${o.programmeName} (${o.programmeCode})'/>"
										data-year-label="Year <c:out value='${o.yearNumber}'/>"
										data-crn-number="<c:out value='${o.crn}'/>">Delete</button>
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
			<dt>Programme</dt><dd data-text="programmeLabel"></dd>
			<dt>Programme year</dt><dd data-text="yearLabel"></dd>
			<dt>Module</dt><dd data-text="moduleLabel"></dd>
			<dt>CRN</dt><dd data-text="crnNumber"></dd>
			<dt>Academic year</dt><dd data-text="academicYear"></dd>
			<dt>Semester</dt><dd data-text="semesterLabel"></dd>
			<dt>Lecturer</dt><dd data-text="lecturerName"></dd>
		</dl>
	</div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addModule" class="modal" aria-labelledby="addModuleTitle">
	<form method="post" action="${ctx}/admin/module/addModule" id="addModuleForm">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addModuleTitle">Add new module</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addModuleProgramme">Programme</label>
				<select id="addModuleProgramme" name="programme" required>
					<c:forEach var="p" items="${choices.programmes}">
						<option value="<c:out value='${p.code}'/>" data-years="${p.numYears}"><c:out value="${p.name}"/> (<c:out value="${p.code}"/>)</option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addModuleYear">Programme year</label>
				<select id="addModuleYear" name="year" required></select></div>
			<div class="form-field"><label for="addModuleCode">Module</label>
				<select id="addModuleCode" name="module" required>
					<c:forEach var="m" items="${choices.modules}">
						<option value="<c:out value='${m.code}'/>" data-programme="<c:out value='${m.programmeCode}'/>"><c:out value="${m.name}"/> (<c:out value="${m.code}"/>)</option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addModuleCrn">CRN</label>
				<input id="addModuleCrn" name="crnNumber" type="number" min="1" required></div>
			<div class="form-field"><label for="addModuleSemester">Academic year and semester</label>
				<select id="addModuleSemester" name="semester" required>
					<c:forEach var="s" items="${choices.semesters}">
						<option value="<c:out value='${s.academicYear}|${s.semesterNumber}'/>"><c:out value="${s.academicYear}"/> &ndash; Semester <c:out value="${s.semesterNumber}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="addModuleLecturer">Lecturer</label>
				<select id="addModuleLecturer" name="lectId" required>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select></div>
			<p class="hint" id="addModuleSummary" role="status"></p>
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
		<input type="hidden" name="crnNumber">
		<div class="modal-head"><h2 id="editModuleTitle">Edit CRN <span data-text="crnNumber"></span></h2></div>
		<div class="modal-body">
			<dl>
				<dt>Programme</dt><dd data-text="programmeLabel"></dd>
				<dt>Programme year</dt><dd data-text="yearLabel"></dd>
				<dt>Module</dt><dd data-text="moduleLabel"></dd>
			</dl>
			<div class="form-field"><label for="editModuleLecturer">Lecturer</label>
				<select id="editModuleLecturer" name="lectId">
					<option value="">Unassigned</option>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select>
				<span class="hint">Existing applications keep the lecturer they were assigned to.</span></div>
			<div class="form-field"><label for="editModuleSemester">Academic year and semester</label>
				<select id="editModuleSemester" name="semester" required>
					<c:forEach var="s" items="${choices.semesters}">
						<option value="<c:out value='${s.academicYear}|${s.semesterNumber}'/>"><c:out value="${s.academicYear}"/> &ndash; Semester <c:out value="${s.semesterNumber}"/></option>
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
	<form method="post" action="${ctx}/admin/module/listall" data-action-template="${ctx}/admin/module/delete/crn/{crnNumber}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteModuleTitle">Delete module</h2></div>
		<div class="modal-body">
			<p>Are you sure you want to delete <strong><span data-text="moduleLabel"></span></strong>,
				CRN <span data-text="crnNumber"></span> (<span data-text="programmeLabel"></span>, <span data-text="yearLabel"></span>)?</p>
			<p class="hint">Offerings that have registrations or postponement applications are archived instead of deleted so that history is preserved; archived offerings can be restored.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>

<script>
(function () {
	var form = document.getElementById('addModuleForm');
	if (!form) { return; }
	var programme = form.querySelector('#addModuleProgramme');
	var year = form.querySelector('#addModuleYear');
	var module = form.querySelector('#addModuleCode');
	var summary = form.querySelector('#addModuleSummary');

	function label(select) {
		var option = select.options[select.selectedIndex];
		return option ? option.textContent.trim() : '';
	}
	function refresh() {
		var years = parseInt(programme.options[programme.selectedIndex].getAttribute('data-years'), 10) || 0;
		var keep = year.value;
		year.innerHTML = '';
		for (var i = 1; i <= years; i++) {
			var option = document.createElement('option');
			option.value = i;
			option.textContent = 'Year ' + i;
			year.appendChild(option);
		}
		if (keep && keep <= years) { year.value = keep; }
		var code = programme.value;
		Array.prototype.forEach.call(module.options, function (option) {
			var match = option.getAttribute('data-programme') === code;
			option.hidden = !match;
			option.disabled = !match;
		});
		if (module.options[module.selectedIndex] && module.options[module.selectedIndex].disabled) {
			var first = Array.prototype.find.call(module.options, function (option) { return !option.disabled; });
			module.value = first ? first.value : '';
		}
		var crn = form.querySelector('[name="crnNumber"]').value;
		summary.textContent = 'This will create CRN ' + (crn || '(enter a CRN)') + ': ' + label(module)
			+ ' in ' + label(programme) + ', ' + label(year) + ', ' + label(form.querySelector('#addModuleSemester'))
			+ ', taught by ' + label(form.querySelector('#addModuleLecturer')) + '.';
	}
	form.addEventListener('change', refresh);
	form.addEventListener('input', refresh);
	document.addEventListener('click', function (event) {
		if (event.target.closest('[data-dialog="addModule"]')) { setTimeout(refresh, 0); }
	});
	refresh();
})();
</script>
