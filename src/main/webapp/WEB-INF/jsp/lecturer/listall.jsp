<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message and fn:startsWith(message, 'List of')}">
	<div class="message" role="status"><h4><c:out value="${message}"/></h4></div>
</c:if>

<div class="toolbar">
	<h2>Lecturers</h2>
	<div class="action-pills">
		<c:url var="lecturerArchiveToggleUrl" value="/admin/lecturer/listall">
			<c:param name="archived" value="${not showArchived}"/>
			<c:param name="size" value="${lecturerPage.pageSize}"/>
		</c:url>
		<c:choose>
			<c:when test="${showArchived}"><a class="pill pill-neutral" href="${lecturerArchiveToggleUrl}">Hide archived</a></c:when>
			<c:otherwise>
				<a class="pill pill-neutral" href="${lecturerArchiveToggleUrl}">Show archived</a>
				<button type="button" class="button" data-dialog="addLecturer">Add New Lecturer</button>
			</c:otherwise>
		</c:choose>
	</div>
</div>

<c:choose>
	<c:when test="${not empty lecturers}">
		<div class="table-wrap">
			<table id="lecturerTable">
				<thead>
					<tr>
						<th>Lecturer ID</th>
						<th>First name</th>
						<th>Last name</th>
						<th>Email</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="lecturer" items="${lecturers}">
						<tr>
							<td><a href="${ctx}/admin/lecturer/display/id/<c:out value='${lecturer.lectId}'/>" class="ui-btn ui-corner-all"><c:out value="${lecturer.lectId}"/></a></td>
							<td><h3><c:out value="${lecturer.firstName}"/></h3></td>
							<td><h3><c:out value="${lecturer.lastName}"/></h3></td>
							<td><h3><c:out value="${lecturer.email}"/></h3></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewLecturer"
										data-lect-id="<c:out value='${lecturer.lectId}'/>"
										data-first-name="<c:out value='${lecturer.firstName}'/>"
										data-last-name="<c:out value='${lecturer.lastName}'/>"
										data-email="<c:out value='${lecturer.email}'/>">View</button>
									<c:choose>
										<c:when test="${showArchived}">
											<form class="inline" method="post" action="${ctx}/admin/lecturer/restore/id/<c:out value='${lecturer.lectId}'/>">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
									<button type="button" class="pill pill-edit" data-dialog="editLecturer"
										data-lect-id="<c:out value='${lecturer.lectId}'/>"
										data-first-name="<c:out value='${lecturer.firstName}'/>"
										data-last-name="<c:out value='${lecturer.lastName}'/>"
										data-email="<c:out value='${lecturer.email}'/>">Edit</button>
									<button type="button" class="pill pill-delete" data-dialog="deleteLecturer"
										data-lect-id="<c:out value='${lecturer.lectId}'/>"
										data-first-name="<c:out value='${lecturer.firstName}'/>"
										data-last-name="<c:out value='${lecturer.lastName}'/>">Delete</button>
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
		<div class="notification warning">No lecturers.</div>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${lecturerPage}" scope="request"/>
<c:set var="paginationPath" value="/admin/lecturer/listall" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Lecturer list pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="viewLecturer" class="modal" aria-labelledby="viewLecturerTitle">
	<div class="modal-head"><h2 id="viewLecturerTitle">Lecturer details</h2></div>
	<div class="modal-body">
		<dl>
			<dt>Lecturer ID</dt><dd data-text="lectId"></dd>
			<dt>First name</dt><dd data-text="firstName"></dd>
			<dt>Last name</dt><dd data-text="lastName"></dd>
			<dt>Email</dt><dd data-text="email"></dd>
		</dl>
	</div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addLecturer" class="modal" aria-labelledby="addLecturerTitle">
	<form method="post" action="${ctx}/admin/lecturer/addNew">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="addLecturerTitle">Add new lecturer</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addLectId">Lecturer ID</label>
				<input id="addLectId" name="lectId" required minlength="2" maxlength="4"></div>
			<div class="form-field"><label for="addLectFirst">First name</label>
				<input id="addLectFirst" name="firstName" required maxlength="20"></div>
			<div class="form-field"><label for="addLectLast">Last name</label>
				<input id="addLectLast" name="lastName" required maxlength="30"></div>
			<div class="form-field"><label for="addLectEmail">Email</label>
				<input id="addLectEmail" name="email" type="email" maxlength="30"></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editLecturer" class="modal" aria-labelledby="editLecturerTitle">
	<form method="post" action="${ctx}/admin/lecturer/update">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="lectId">
		<div class="modal-head"><h2 id="editLecturerTitle">Edit lecturer <span data-text="lectId"></span></h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="editLectFirst">First name</label>
				<input id="editLectFirst" name="firstName" required maxlength="20"></div>
			<div class="form-field"><label for="editLectLast">Last name</label>
				<input id="editLectLast" name="lastName" required maxlength="30"></div>
			<div class="form-field"><label for="editLectEmail">Email</label>
				<input id="editLectEmail" name="email" type="email" maxlength="30"></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="deleteLecturer" class="modal" aria-labelledby="deleteLecturerTitle">
	<form method="post" action="${ctx}/admin/lecturer/listall" data-action-template="${ctx}/admin/lecturer/delete/id/{lectId}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteLecturerTitle">Delete lecturer</h2></div>
		<div class="modal-body">
			<p>Are you sure you want to delete <strong><span data-text="firstName"></span> <span data-text="lastName"></span></strong>
				(<span data-text="lectId"></span>)?</p>
			<p class="hint">Modules and programmes assigned to this lecturer become unassigned. A lecturer referenced by
				postponement applications or decisions is archived instead of deleted so that history is preserved; archived lecturers can be restored.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
