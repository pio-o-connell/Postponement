<%@ include file="/WEB-INF/jsp/include.jsp"%>



<h4>${message}</h4>

<table data-role="table" data-mode="" class="ui-responsive" id="myTable">
	<thead>
		<tr>
			<th data-priority="2">Lecturer Id</th>
			<th>First name</th>
			<th>Last name</th>
			<th data-priority="3">Email</th>
		</tr>
	</thead>
	<tbody>
		<tr>
			<td><h3>${id}</h3></td>
			<td><h3>${firstname}</h3></td>
			<td><h3>${lastname}</h3></td>
			<td><h3>${email}</h3></td>
		</tr>
	</tbody>
</table>

<c:if test="${not empty postponements}">
	<div data-role="main" class="ui-content">
		<a
			href="<%= request.getContextPath() %>/admin/postponement/list/coordinatorId/${id}"
			class="ui-btn ui-corner-all">View all postponements</a>
	</div>
	<c:if test="${not empty unappPostponements}">
		<div data-role="main" class="ui-content">
			<a
				href="<%= request.getContextPath() %>/admin/postponement/list/unapproved/coordinatorId/${id}"
				class="ui-btn ui-corner-all">View all unapproved postponements</a>
		</div>
	</c:if>
</c:if>

<a href="#popupDialog" data-rel="popup" data-position-to="window"
	data-transition="pop"
	class="ui-btn ui-corner-all ui-icon-delete ui-btn-icon-left ui-btn-b">Delete
	lecturer</a>
<div data-role="popup" id="popupDialog" data-overlay-theme="b"
	data-theme="b" data-dismissible="false">
	<div role="main" class="ui-content">
		<p>Are you sure you want to delete this lecturer?</p>
		<a href="#"
			class="ui-btn ui-corner-all ui-shadow ui-btn-inline ui-btn-b"
			data-rel="back">Cancel</a> 			<form:form method="post" action="${pageContext.request.contextPath}/admin/lecturer/delete/id/${id}">
				<button type="submit" class="ui-btn ui-corner-all ui-shadow ui-btn-inline ui-btn-b">Delete</button>
			</form:form>
	</div>
</div>


