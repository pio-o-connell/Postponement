<%@ include file="/WEB-INF/jsp/include.jsp"%>

<section class="welcome-panel" aria-labelledby="student-welcome">
	<h2 id="student-welcome">Welcome, <c:out value="${empty studentName ? studentId : studentName}"/></h2>
	<p>Student ID: <strong><c:out value="${studentId}"/></strong></p>
	<p>
		Submit a postponement application, track its progress and see the decisions made by your lecturers.
		A completed official postponement form is required with every application.
	</p>
	<p>
		<a class="button" href="<c:url value='/home/downloadForm'/>" download target="_blank">Download the official postponement form</a>
		<a class="button button-secondary" href="<c:url value='/student/submit'/>">Submit a postponement</a>
	</p>
</section>

<h3>My programme</h3>
<c:choose>
	<c:when test="${not empty enrolments}">
		<c:forEach var="e" items="${enrolments}">
			<dl>
				<dt>Programme</dt><dd><c:out value="${e.programmeName}"/> (<c:out value="${e.programmeCode}"/>)</dd>
				<dt>Programme year</dt><dd>Year <c:out value="${e.yearNumber}"/></dd>
			</dl>
		</c:forEach>
	</c:when>
	<c:otherwise><div class="notification warning">You are not enrolled on a programme yet.</div></c:otherwise>
</c:choose>

<h3>My registered modules</h3>
<c:choose>
	<c:when test="${not empty offerings}">
		<div class="table-wrap">
			<table>
				<thead><tr><th>Module</th><th>CRN</th><th>Academic year</th><th>Semester</th><th>Lecturer</th></tr></thead>
				<tbody>
					<c:forEach var="o" items="${offerings}">
						<tr>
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
	<c:otherwise><div class="notification warning">You have no registered modules.</div></c:otherwise>
</c:choose>

<h3>My applications</h3>
<p>Outstanding postponement applications: <strong><c:out value="${pendingApplications}"/></strong></p>
<c:if test="${not empty recentDecisions}">
	<ul>
		<c:forEach var="p" items="${recentDecisions}">
			<li><c:out value="${p.moduleName}"/> (<c:out value="${p.moduleId}"/>), CRN <c:out value="${p.crn}"/>: <c:out value="${p.statusLabel}"/></li>
		</c:forEach>
	</ul>
</c:if>
