<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>My profile</h2>
<div class="panel">
	<h3>Personal details</h3>
	<dl class="detail-list">
		<dt>Student ID</dt><dd><c:out value="${student.studentId}"/></dd>
		<dt>First name</dt><dd><c:out value="${student.firstName}"/></dd>
		<dt>Last name</dt><dd><c:out value="${student.lastName}"/></dd>
		<dt>Email</dt><dd><c:out value="${student.email}"/></dd>
	</dl>
	<p class="hint">Your name and student number are maintained by the college administration. You can update your email address.</p>
	<form method="post" action="${ctx}/student/profile" class="stacked-form">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="form-field">
			<label for="profileEmail">Email address</label>
			<input id="profileEmail" name="email" type="email" maxlength="30" required value="<c:out value='${student.email}'/>">
		</div>
		<div><button type="submit" class="button">Update email</button></div>
	</form>
</div>

<div class="panel">
	<h3>Current academic registration</h3>
	<p>Programme: <strong><c:out value="${empty programmeId ? 'Not registered' : programmeId}"/></strong></p>
	<c:choose>
		<c:when test="${not empty registeredModules}">
			<div class="table-wrap">
				<table id="registeredModulesTable">
					<thead><tr><th>Module</th><th>CRN</th><th>Programme</th><th>Academic year</th><th>Semester</th><th>Lecturer</th></tr></thead>
					<tbody>
						<c:forEach var="module" items="${registeredModules}">
							<tr><td><c:out value="${module.moduleName}"/> (<c:out value="${module.moduleCode}"/>)</td><td><c:out value="${module.crn}"/></td><td><c:out value="${module.programmeName}"/> (<c:out value="${module.programmeCode}"/>) Year <c:out value="${module.yearNumber}"/></td><td><c:out value="${module.academicYear}"/></td><td>Semester <c:out value="${module.semesterNumber}"/></td><td><c:out value="${module.lecturerName}"/></td></tr>
						</c:forEach>
					</tbody>
				</table>
			</div>
		</c:when>
		<c:otherwise><p class="muted">You are not registered for any modules.</p></c:otherwise>
	</c:choose>
</div>
