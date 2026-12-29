<%@ include file="/WEB-INF/jsp/include.jsp"%>

<h2>My profile</h2>
<div class="panel">
	<h3>Details</h3>
	<dl class="detail-list">
		<dt>Lecturer ID</dt><dd><c:out value="${lecturer.lectId}"/></dd>
		<dt>First name</dt><dd><c:out value="${lecturer.firstName}"/></dd>
		<dt>Last name</dt><dd><c:out value="${lecturer.lastName}"/></dd>
		<dt>Email</dt><dd><c:out value="${lecturer.email}"/></dd>
	</dl>
	<p class="hint">Lecturer records are maintained by an administrator.</p>
</div>

<div class="panel">
	<h3>Programmes you coordinate</h3>
	<c:choose>
		<c:when test="${not empty coordinatedProgrammes}">
			<ul><c:forEach var="programme" items="${coordinatedProgrammes}"><li><c:out value="${programme.name}"/> (<c:out value="${programme.code}"/>)</li></c:forEach></ul>
		</c:when>
		<c:otherwise><p class="muted">You are not assigned as a programme coordinator.</p></c:otherwise>
	</c:choose>
</div>

<div class="panel">
	<h3>Modules you are responsible for</h3>
	<c:choose>
		<c:when test="${not empty assignedModules}">
			<ul><c:forEach var="module" items="${assignedModules}"><li><c:out value="${module.moduleName}"/> (<c:out value="${module.moduleCode}"/>), CRN <c:out value="${module.crn}"/> &ndash; <c:out value="${module.programmeName}"/> (<c:out value="${module.programmeCode}"/>) Year <c:out value="${module.yearNumber}"/>, <c:out value="${module.academicYear}"/> Semester <c:out value="${module.semesterNumber}"/></li></c:forEach></ul>
		</c:when>
		<c:otherwise><p class="muted">No modules are assigned to you.</p></c:otherwise>
	</c:choose>
</div>
