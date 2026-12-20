<%@ include file="/WEB-INF/jsp/include.jsp"%>



<h4 style="position: relative; bottom: 60px">${message}</h4>

<table style="position: relative; bottom: 80px" data-role="table"
	data-mode="" class="ui-responsive" id="myTable">
	<thead>
		<tr>
			<th data-priority="2">Student Id</th>
			<th>First name</th>
			<th>Last name</th>
			<th data-priority="3">Programme Id</th>
			<th data-priority="4">Email</th>
		</tr>
	</thead>
	<tbody>
		<tr>

			<td><h3>${id}</h3></td>
			<td><h3>${firstname}</h3></td>
			<td><h3>${lastname}</h3></td>
			<c:choose>
				<c:when test="${not empty programme}">
					<td><a
						href="<%= request.getContextPath() %>/admin/programme/display/id/${programme}"
						class="ui-btn ui-corner-all">${programme}</a></td>
				</c:when>
				<c:otherwise>
					<td><h3>No programme</h3></td>
				</c:otherwise>
			</c:choose>
			<td><h3>${email}</h3></td>
		</tr>
	</tbody>
</table>

<c:if test="${not empty modules}">
	<p style="position: relative; bottom: 90px">Modules:</p>
	<table style="position: relative; bottom: 115px" data-role="table"
		id="moduleTable">
		<thead>
			<tr>
				<th>Module Id</th>
			</tr>
		</thead>

		<tbody>
			<c:forEach var="moduleId" items="${modules}" varStatus="status">
				<tr>
					<td><a
						href="<%= request.getContextPath() %>/admin/module/list/id/${moduleId}"
						class="ui-btn ui-btn-inline ui-corner-all">${moduleId}</a></td>
				</tr>
			</c:forEach>
		</tbody>
	</table>

</c:if>
<c:if test="${empty modules}">
	<div class="notification warning">
		<p>No modules</p>
	</div>
</c:if>

<c:if test="${not empty postponements}">
	<p style="position: relative; bottom: 110px">Postponements:</p>
	<table style="position: relative; bottom: 140px" data-role="table"
		id="postponementTable">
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
	<div style="position: relative; bottom: 140px" data-role="main"
		class="ui-content">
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
