<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2><c:out value="${programme.name}"/> (<c:out value="${programme.code}"/>)</h2>
	<div class="action-pills">
		<a class="pill pill-neutral" href="${ctx}/admin/programme/listall">Back to programmes</a>
	</div>
</div>

<dl>
	<dt>Programme</dt><dd><c:out value="${programme.name}"/> (<c:out value="${programme.code}"/>)</dd>
	<dt>Number of years</dt><dd><c:out value="${programme.numYears}"/></dd>
	<dt>Programme coordinator</dt>
	<dd><c:choose>
		<c:when test="${not empty programme.coordinatorId}"><c:out value="${programme.coordinatorName}"/></c:when>
		<c:otherwise>Unassigned</c:otherwise>
	</c:choose></dd>
</dl>

<h3>Modules in this programme</h3>
<c:choose>
	<c:when test="${not empty moduleOptions}">
		<ul>
			<c:forEach var="module" items="${moduleOptions}">
				<li><c:out value="${module.name}"/> (<c:out value="${module.code}"/>)</li>
			</c:forEach>
		</ul>
	</c:when>
	<c:otherwise><div class="notification warning">No modules yet.</div></c:otherwise>
</c:choose>

<form method="post" action="${ctx}/admin/programme/display/id/<c:out value='${programme.code}'/>/modules" class="stacked-form">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="addModuleCode">Module code</label>
		<input id="addModuleCode" name="moduleCode" required maxlength="10"></div>
	<div class="form-field"><label for="addModuleName">Module name</label>
		<input id="addModuleName" name="moduleName" maxlength="100">
		<span class="hint">Only needed the first time a module code is used.</span></div>
	<button type="submit" class="button">Add module to <c:out value="${programme.code}"/></button>
</form>

<h3>Module offerings</h3>
<c:choose>
	<c:when test="${not empty offerings}">
		<div class="table-wrap">
			<table>
				<thead>
					<tr><th>Year</th><th>Module</th><th>CRN</th><th>Academic year</th><th>Semester</th><th>Lecturer</th></tr>
				</thead>
				<tbody>
					<c:forEach var="o" items="${offerings}">
						<tr>
							<td>Year <c:out value="${o.yearNumber}"/></td>
							<td><c:out value="${o.moduleName}"/> (<c:out value="${o.moduleCode}"/>)</td>
							<td><c:out value="${o.crn}"/></td>
							<td><c:out value="${o.academicYear}"/></td>
							<td>Semester <c:out value="${o.semesterNumber}"/></td>
							<td><c:choose>
								<c:when test="${not empty o.lecturerId}"><c:out value="${o.lecturerName}"/></c:when>
								<c:otherwise>No lecturer assigned</c:otherwise>
							</c:choose></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><div class="notification warning">No module offerings yet. Create them on the Modules screen.</div></c:otherwise>
</c:choose>
