<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2>Students</h2>
	<div class="action-pills">
		<c:url var="studentArchiveToggleUrl" value="/admin/student/listall">
			<c:param name="archived" value="${not showArchived}"/>
		</c:url>
		<c:choose>
			<c:when test="${showArchived}"><a class="pill pill-neutral" href="${studentArchiveToggleUrl}">Hide archived</a></c:when>
			<c:otherwise>
				<a class="pill pill-neutral" href="${studentArchiveToggleUrl}">Show archived</a>
				<button type="button" class="button" data-dialog="addStudent">Add New Student</button>
			</c:otherwise>
		</c:choose>
	</div>
</div>

<c:choose>
	<c:when test="${not empty students}">
		<div class="table-wrap">
			<table id="studentTable">
				<thead>
					<tr>
						<th>Student ID</th>
						<th>First name</th>
						<th>Last name</th>
						<th>Programme</th>
						<th>Email</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="student" items="${students}">
						<tr>
							<td><a href="${ctx}/admin/student/display/id/<c:out value='${student.studentId}'/>" class="ui-btn ui-corner-all"><c:out value="${student.studentId}"/></a></td>
							<td><h3><c:out value="${student.firstName}"/></h3></td>
							<td><h3><c:out value="${student.lastName}"/></h3></td>
							<td><c:choose>
								<c:when test="${not empty studentEnrolments[student.studentId]}"><c:forEach var="enrolment" items="${studentEnrolments[student.studentId]}" varStatus="status"><c:if test="${not status.first}"><br></c:if><c:out value="${enrolment.programmeName}"/> (<c:out value="${enrolment.programmeCode}"/>), Year <c:out value="${enrolment.yearNumber}"/></c:forEach></c:when>
								<c:otherwise>No programme</c:otherwise>
							</c:choose></td>
							<td><h3><c:out value="${student.email}"/></h3></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewStudent"
										data-fetch-url="${ctx}/admin/student/display/id/<c:out value='${student.studentId}'/>/registrations/view"
										data-student-id="<c:out value='${student.studentId}'/>"
										data-first-name="<c:out value='${student.firstName}'/>"
										data-last-name="<c:out value='${student.lastName}'/>"
										data-email="<c:out value='${student.email}'/>">View</button>
									<c:choose>
										<c:when test="${showArchived}">
											<form class="inline" method="post" action="${ctx}/admin/student/restore/id/<c:out value='${student.studentId}'/>">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
									<button type="button" class="pill pill-edit" data-dialog="editStudent"
										data-fetch-url="${ctx}/admin/student/display/id/<c:out value='${student.studentId}'/>/registrations/edit"
										data-student-id="<c:out value='${student.studentId}'/>"
										data-first-name="<c:out value='${student.firstName}'/>"
										data-last-name="<c:out value='${student.lastName}'/>"
										data-email="<c:out value='${student.email}'/>">Edit</button>
									<button type="button" class="pill pill-delete" data-dialog="deleteStudent"
										data-student-id="<c:out value='${student.studentId}'/>"
										data-first-name="<c:out value='${student.firstName}'/>"
										data-last-name="<c:out value='${student.lastName}'/>">Delete</button>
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
		<div class="notification warning">No students.</div>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${studentPage}" scope="request"/>
<c:set var="paginationPath" value="/admin/student/listall" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Student list pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="viewStudent" class="modal" aria-labelledby="viewStudentTitle">
	<div class="modal-head"><h2 id="viewStudentTitle">Student details</h2></div>
	<div class="modal-body">
		<dl>
			<dt>Student ID</dt><dd data-text="studentId"></dd>
			<dt>First name</dt><dd data-text="firstName"></dd>
			<dt>Last name</dt><dd data-text="lastName"></dd>
			<dt>Email</dt><dd data-text="email"></dd>
		</dl>
		<div data-fragment>Loading...</div>
	</div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addStudent" class="modal" aria-labelledby="addStudentTitle">
	<form method="post" action="${ctx}/admin/student/addNew">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addStudentTitle">Add new student</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addStudentId">Student ID</label>
				<input id="addStudentId" name="studentId" required minlength="2" maxlength="12"></div>
			<div class="form-field"><label for="addStudentFirst">First name</label>
				<input id="addStudentFirst" name="firstName" required maxlength="20"></div>
			<div class="form-field"><label for="addStudentLast">Last name</label>
				<input id="addStudentLast" name="lastName" required maxlength="30"></div>
			<div class="form-field"><label for="addStudentEmail">Email</label>
				<input id="addStudentEmail" name="email" type="email" maxlength="30"></div>
			<jsp:include page="/WEB-INF/jsp/student/newRegistrationFields.jsp"/>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editStudent" class="modal" aria-labelledby="editStudentTitle">
	<form method="post" action="${ctx}/admin/student/update" data-student-personal-form>
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="studentId">
		<div class="modal-head"><h2 id="editStudentTitle">Edit student <span data-text="studentId"></span></h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="editStudentFirst">First name</label>
				<input id="editStudentFirst" name="firstName" required maxlength="20"></div>
			<div class="form-field"><label for="editStudentLast">Last name</label>
				<input id="editStudentLast" name="lastName" required maxlength="30"></div>
			<div class="form-field"><label for="editStudentEmail">Email</label>
				<input id="editStudentEmail" name="email" type="email" maxlength="30"></div>
			<p class="hint">Save personal details and programme / module changes separately.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save personal details</button>
		</div>
	</form>
	<div class="modal-body">
		<h3>Programme / Modules</h3>
		<div data-fragment>Loading...</div>
	</div>
</dialog>

<dialog id="deleteStudent" class="modal" aria-labelledby="deleteStudentTitle">
	<form method="post" action="${ctx}/admin/student/listall" data-action-template="${ctx}/admin/student/delete/id/{studentId}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteStudentTitle">Delete student</h2></div>
		<div class="modal-body">
			<p>Are you sure you want to delete <strong><span data-text="firstName"></span> <span data-text="lastName"></span></strong>
				(<span data-text="studentId"></span>)?</p>
			<p class="hint">Students who have postponement applications are archived instead of deleted, so that decision history is preserved. Archived students can be restored.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
