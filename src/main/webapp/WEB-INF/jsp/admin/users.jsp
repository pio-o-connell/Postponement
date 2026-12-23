<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2>User accounts and roles</h2>
	<button type="button" class="button" data-dialog="addUser">Add New User</button>
</div>
<p class="hint">Roles are read from the account's authorities when a user logs in; users never choose their own role.
	An account's username is the student or lecturer ID.</p>

<form method="get" action="${ctx}/admin/users" class="toolbar">
	<div class="form-field">
		<label for="userSearch">Search username</label>
		<input id="userSearch" name="search" value="<c:out value='${search}'/>">
	</div>
	<label for="pageSize">Page size</label>
	<select id="pageSize" name="size">
		<c:forEach var="option" items="10,25,50">
			<option value="${option}"<c:if test="${userPage.pageSize == option}"> selected</c:if>>${option}</option>
		</c:forEach>
	</select>
	<button type="submit" class="button">Apply</button>
</form>

<c:choose>
	<c:when test="${not empty users}">
		<div class="table-wrap">
			<table id="usersTable">
				<thead><tr><th>Username</th><th>Person</th><th>Role</th><th>Enabled</th><th>Actions</th></tr></thead>
				<tbody>
					<c:forEach var="user" items="${users}">
						<c:set var="personName" value=""/>
						<c:forEach var="student" items="${students}"><c:if test="${student.studentId eq user.username}"><c:set var="personName" value="${student.firstName} ${student.lastName}"/></c:if></c:forEach>
						<c:forEach var="lecturer" items="${lecturers}"><c:if test="${lecturer.lectId eq user.username}"><c:set var="personName" value="${lecturer.firstName} ${lecturer.lastName}"/></c:if></c:forEach>
						<tr>
							<td><c:out value="${user.username}"/></td>
							<td><c:out value="${empty personName ? '-' : personName}"/></td>
							<td><c:out value="${user.roleLabel}"/></td>
							<td><c:out value="${user.enabled ? 'Yes' : 'No'}"/></td>
							<td><div class="action-pills">
								<button type="button" class="pill pill-view" data-dialog="viewUser"
									data-username="<c:out value='${user.username}'/>"
									data-person-name="<c:out value='${empty personName ? "-" : personName}'/>"
									data-role-label="<c:out value='${user.roleLabel}'/>"
									data-enabled-label="<c:out value='${user.enabled ? "Yes" : "No"}'/>">View</button>
								<button type="button" class="pill pill-edit" data-dialog="editUser"
									data-id="${user.userId}"
									data-username="<c:out value='${user.username}'/>"
									data-enabled="${user.enabled}"
									data-roles="<c:out value='${user.rolesCsv}'/>">Edit</button>
								<button type="button" class="pill pill-delete" data-dialog="deleteUser"
									data-id="${user.userId}"
									data-username="<c:out value='${user.username}'/>">Delete</button>
							</div></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><div class="notification warning">No user accounts.</div></c:otherwise>
</c:choose>

<c:if test="${not empty userPage}">
	<nav class="pagination" aria-label="User account pagination">
		<span class="hint">
			<c:choose>
				<c:when test="${userPage.totalElements == 0}">No matching accounts</c:when>
				<c:otherwise>Showing ${userPage.firstElement}-${userPage.lastElement} of ${userPage.totalElements}</c:otherwise>
			</c:choose>
		</span>
		<div class="pagination-links">
			<c:if test="${userPage.hasPrevious}">
				<c:url var="previousUrl" value="/admin/users">
					<c:param name="search" value="${search}"/><c:param name="size" value="${userPage.pageSize}"/><c:param name="page" value="${userPage.page - 1}"/>
				</c:url>
				<a href="${previousUrl}">Previous</a>
			</c:if>
			<c:forEach begin="0" end="${userPage.totalPages - 1}" var="pageNumber">
				<c:choose>
					<c:when test="${pageNumber == userPage.page}"><span class="current" aria-current="page">${pageNumber + 1}</span></c:when>
					<c:otherwise>
						<c:url var="pageUrl" value="/admin/users">
							<c:param name="search" value="${search}"/><c:param name="size" value="${userPage.pageSize}"/><c:param name="page" value="${pageNumber}"/>
						</c:url>
						<a href="${pageUrl}">${pageNumber + 1}</a>
					</c:otherwise>
				</c:choose>
			</c:forEach>
			<c:if test="${userPage.hasNext}">
				<c:url var="nextUrl" value="/admin/users">
					<c:param name="search" value="${search}"/><c:param name="size" value="${userPage.pageSize}"/><c:param name="page" value="${userPage.page + 1}"/>
				</c:url>
				<a href="${nextUrl}">Next</a>
			</c:if>
		</div>
	</nav>
</c:if>

<dialog id="viewUser" class="modal" aria-labelledby="viewUserTitle">
	<div class="modal-head"><h2 id="viewUserTitle">Account details</h2></div>
	<div class="modal-body"><dl>
		<dt>Username</dt><dd data-text="username"></dd>
		<dt>Person</dt><dd data-text="personName"></dd>
		<dt>Role</dt><dd data-text="roleLabel"></dd>
		<dt>Enabled</dt><dd data-text="enabledLabel"></dd>
	</dl></div>
	<div class="modal-actions"><button type="button" class="button button-secondary" data-close-dialog>Close</button></div>
</dialog>

<dialog id="addUser" class="modal" aria-labelledby="addUserTitle">
	<form method="post" action="${ctx}/admin/users/create">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addUserTitle">Add new user account</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addUserPerson">Student or lecturer</label>
				<select id="addUserPerson" name="person" data-person-select>
					<option value="">Other (enter a username below)</option>
					<optgroup label="Students">
						<c:forEach var="student" items="${students}"><option value="<c:out value='${student.studentId}'/>" data-role="ROLE_USER"><c:out value="${student.firstName} ${student.lastName}"/></option></c:forEach>
					</optgroup>
					<optgroup label="Lecturers">
						<c:forEach var="lecturer" items="${lecturers}"><option value="<c:out value='${lecturer.lectId}'/>" data-role="ROLE_LECTURER"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option></c:forEach>
					</optgroup>
				</select></div>
			<div class="form-field"><label for="addUserName">Username (only when not selecting a person)</label>
				<input id="addUserName" name="username" maxlength="45"></div>
			<div class="form-field"><label for="addUserPassword">Password (at least 6 characters)</label>
				<input id="addUserPassword" name="password" type="password" minlength="6" required autocomplete="new-password"></div>
			<div class="form-field"><span>Roles</span>
				<div class="checkbox-row">
					<label><input type="checkbox" name="roles" value="ROLE_USER"> Student</label>
					<label><input type="checkbox" name="roles" value="ROLE_LECTURER"> Lecturer</label>
					<label><input type="checkbox" name="roles" value="ROLE_ADMIN"> Administrator</label>
				</div></div>
			<label><input type="checkbox" name="enabled" checked> Account enabled</label>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editUser" class="modal" aria-labelledby="editUserTitle">
	<form method="post" action="${ctx}/admin/users" data-action-template="${ctx}/admin/users/update/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="editUserTitle">Edit account <span data-text="username"></span></h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="editUserName">Username</label>
				<input id="editUserName" name="username" required maxlength="45"></div>
			<div class="form-field"><label for="editUserPassword">New password (leave blank to keep the current one)</label>
				<input id="editUserPassword" name="password" type="password" autocomplete="new-password"></div>
			<div class="form-field"><span>Roles</span>
				<div class="checkbox-row">
					<label><input type="checkbox" name="roles" value="ROLE_USER"> Student</label>
					<label><input type="checkbox" name="roles" value="ROLE_LECTURER"> Lecturer</label>
					<label><input type="checkbox" name="roles" value="ROLE_ADMIN"> Administrator</label>
				</div></div>
			<label><input type="checkbox" name="enabled"> Account enabled</label>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="deleteUser" class="modal" aria-labelledby="deleteUserTitle">
	<form method="post" action="${ctx}/admin/users" data-action-template="${ctx}/admin/users/delete/id/{id}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteUserTitle">Delete account</h2></div>
		<div class="modal-body">
			<p>Delete the account <strong data-text="username"></strong>?</p>
			<p class="hint">The user will no longer be able to log in. Student and lecturer records and applications are not affected.
				You cannot delete your own account or the last administrator.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
