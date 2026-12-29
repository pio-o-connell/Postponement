<%@ include file="/WEB-INF/jsp/include.jsp"%>



<c:url var="studentDetailsUrl" value="/admin/student/display/id/${id}"/>
<table data-role="table" data-mode="" class="ui-responsive" id="myTable">
	<thead>
		<tr>
			<th data-priority="2">Student Id</th>
			<th>First name</th>
			<th>Last name</th>
			<th data-priority="3">Programme</th>
			<th data-priority="4">Email</th>
		</tr>
	</thead>
	<tbody>
		<tr>

			<td><h3><c:out value="${id}"/></h3></td>
			<td><h3><c:out value="${firstname}"/></h3></td>
			<td><h3><c:out value="${lastname}"/></h3></td>
			<c:choose>
				<c:when test="${not empty enrolments}">
					<td><c:forEach var="enrolment" items="${enrolments}" varStatus="status">
						<c:if test="${not status.first}"><br></c:if>
						<c:out value="${enrolment.programmeName}"/> (<c:out value="${enrolment.programmeCode}"/>), Year <c:out value="${enrolment.yearNumber}"/>
					</c:forEach></td>
				</c:when>
				<c:otherwise>
					<td><h3>No programme</h3></td>
				</c:otherwise>
			</c:choose>
			<td><h3><c:out value="${email}"/></h3></td>
		</tr>
	</tbody>
</table>

<c:if test="${not empty offerings}">
	<p>Registered module offerings:</p>
	<table data-role="table" id="moduleTable">
		<thead>
			<tr>
				<th>Module</th>
				<th>CRN</th>
				<th>Programme and year</th>
				<th>Academic year</th>
				<th>Semester</th>
				<th>Lecturer</th>
			</tr>
		</thead>

		<tbody>
			<c:forEach var="offering" items="${offerings}">
				<tr>
					<td><c:out value="${offering.moduleName}"/> (<c:out value="${offering.moduleCode}"/>)</td>
					<td><c:out value="${offering.crn}"/></td>
					<td><c:out value="${offering.programmeName}"/> (<c:out value="${offering.programmeCode}"/>), Year <c:out value="${offering.yearNumber}"/></td>
					<td><c:out value="${offering.academicYear}"/></td>
					<td>Semester <c:out value="${offering.semesterNumber}"/></td>
					<td><c:choose>
						<c:when test="${not empty offering.lecturerId}"><c:out value="${offering.lecturerName}"/></c:when>
						<c:otherwise>No lecturer assigned</c:otherwise>
					</c:choose></td>
				</tr>
			</c:forEach>
		</tbody>
	</table>

</c:if>
<c:if test="${empty offerings}">
	<div class="notification warning">
		<p>No modules</p>
	</div>
</c:if>

<section class="panel" id="registrationManagement">
	<h2>Edit Programme / Modules</h2>
	<c:choose>
		<c:when test="${not editingRegistrations}">
			<c:url var="editUrl" value="/admin/student/display/id/${id}">
				<c:param name="editRegistrations" value="true"/>
			</c:url>
			<a class="button" href="<c:out value='${editUrl}'/>">Edit Programme / Modules</a>
		</c:when>
		<c:otherwise>
			<jsp:include page="/WEB-INF/jsp/student/registrationEditor.jsp"/>
		</c:otherwise>
	</c:choose>
</section>

<c:if test="${not empty postponements}">
	<p>Postponements:</p>
	<table data-role="table" id="postponementTable">
		<thead>
			<tr>
				<th>Postponement Id</th>
				<th>Module Id</th>
			</tr>
		</thead>

		<tbody>
			<c:forEach var="postponement" items="${postponements}" varStatus="status">
				<tr>
					<td>${postponement.posId}</td>
					<td><a
						href="<%= request.getContextPath() %>/admin/module/list/id/${postponement.moduleId}"
						class="ui-btn ui-btn-inline ui-corner-all">${postponement.moduleId}</a></td>
				</tr>
			</c:forEach>
		</tbody>
	</table>
	<div data-role="main" class="ui-content">
		<a
			href="<%= request.getContextPath() %>/admin/postponement/advancedlist/studentId/${id}"
			class="ui-btn ui-corner-all">View this student's postponements</a>
	</div>
</c:if>
<c:if test="${empty postponements}">
	<div class="notification warning">
		<p>No postponements</p>
	</div>
</c:if>


<a href="#popupDialog" data-rel="popup" data-position-to="window"
	data-transition="pop"
	class="ui-btn ui-corner-all ui-icon-delete ui-btn-icon-left ui-btn-b">Delete
	student</a>
<div data-role="popup" id="popupDialog" data-overlay-theme="b"
	data-theme="b" data-dismissible="false">
	<div role="main" class="ui-content">
		<p>Are you sure you want to delete this student?</p>
		<a href="#"
			class="ui-btn ui-corner-all ui-shadow ui-btn-inline ui-btn-b"
			data-rel="back">Cancel</a> 			<form:form method="post" action="${pageContext.request.contextPath}/admin/student/delete/id/${id}">
				<button type="submit" class="ui-btn ui-corner-all ui-shadow ui-btn-inline ui-btn-b">Delete</button>
			</form:form>
	</div>
</div>
