<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message and fn:startsWith(message, 'List of')}">
	<h4><c:out value="${message}"/></h4>
</c:if>

<div class="toolbar">
	<h2>Programmes</h2>
	<div class="action-pills">
		<c:url var="programmeArchiveToggleUrl" value="/admin/programme/listall">
			<c:param name="archived" value="${not showArchived}"/>
			<c:param name="size" value="${programmePage.pageSize}"/>
		</c:url>
		<c:choose>
			<c:when test="${showArchived}"><a class="pill pill-neutral" href="${programmeArchiveToggleUrl}">Hide archived</a></c:when>
			<c:otherwise>
				<a class="pill pill-neutral" href="${programmeArchiveToggleUrl}">Show archived</a>
				<button type="button" class="button" data-dialog="addProgramme">Add New Programme</button>
			</c:otherwise>
		</c:choose>
	</div>
</div>

<c:choose>
	<c:when test="${not empty programmes}">
		<div class="table-wrap">
			<table id="myTable">
				<thead>
					<tr>
						<th>Programme ID</th>
						<th>Number of years</th>
						<th>Programme year</th>
						<th>Coordinator</th>
						<th>Actions</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="programme" items="${programmes}">
						<c:set var="coordinatorName" value=""/>
						<c:forEach var="lecturer" items="${lecturers}">
							<c:if test="${lecturer.lectId eq programme.coordinatorId}">
								<c:set var="coordinatorName" value="${lecturer.firstName} ${lecturer.lastName}"/>
							</c:if>
						</c:forEach>
						<tr>
							<td><a href="${ctx}/admin/programme/display/id/<c:out value='${programme.programmeId}'/>" class="ui-btn ui-corner-all"><c:out value="${programme.programmeId}"/></a></td>
							<td><h3><c:out value="${programme.numYears}"/></h3></td>
							<td><h3><c:out value="${programme.progYear}"/></h3></td>
							<td><c:choose>
								<c:when test="${not empty coordinatorName}"><c:out value="${coordinatorName}"/></c:when>
								<c:otherwise><span class="status status-pending">Unassigned</span></c:otherwise>
							</c:choose></td>
							<td>
								<div class="action-pills">
									<button type="button" class="pill pill-view" data-dialog="viewProgramme"
										data-programme-id="<c:out value='${programme.programmeId}'/>"
										data-num-years="<c:out value='${programme.numYears}'/>"
										data-prog-year="<c:out value='${programme.progYear}'/>"
										data-coordinator-name="<c:out value='${empty coordinatorName ? "Unassigned" : coordinatorName}'/>">View</button>
									<c:choose>
										<c:when test="${showArchived}">
											<form class="inline" method="post" action="${ctx}/admin/programme/restore/<c:out value='${programme.programmeId}'/>">
												<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
												<button type="submit" class="pill pill-neutral">Restore</button>
											</form>
										</c:when>
										<c:otherwise>
									<button type="button" class="pill pill-edit" data-dialog="editProgramme"
										data-programme-id="<c:out value='${programme.programmeId}'/>"
										data-num-years="<c:out value='${programme.numYears}'/>"
										data-prog-year="<c:out value='${programme.progYear}'/>"
										data-coordinator-id="<c:out value='${programme.coordinatorId}'/>">Edit</button>
									<button type="button" class="pill pill-delete" data-dialog="deleteProgramme"
										data-programme-id="<c:out value='${programme.programmeId}'/>">Delete</button>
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
		<div class="notification warning">No Programmes.</div>
	</c:otherwise>
</c:choose>

<c:set var="paginationResult" value="${programmePage}" scope="request"/>
<c:set var="paginationPath" value="/admin/programme/listall" scope="request"/>
<c:set var="paginationPageParameter" value="page" scope="request"/>
<c:set var="paginationLabel" value="Programme list pagination" scope="request"/>
<jsp:include page="/WEB-INF/jsp/templating/pagination.jsp"/>

<dialog id="viewProgramme" class="modal" aria-labelledby="viewProgrammeTitle">
	<div class="modal-head"><h2 id="viewProgrammeTitle">Programme details</h2></div>
	<div class="modal-body">
		<dl>
			<dt>Programme ID</dt><dd data-text="programmeId"></dd>
			<dt>Number of years</dt><dd data-text="numYears"></dd>
			<dt>Programme year</dt><dd data-text="progYear"></dd>
			<dt>Coordinator</dt><dd data-text="coordinatorName"></dd>
		</dl>
	</div>
	<div class="modal-actions">
		<button type="button" class="button button-secondary" data-close-dialog>Close</button>
	</div>
</dialog>

<dialog id="addProgramme" class="modal" aria-labelledby="addProgrammeTitle">
	<form method="post" action="${ctx}/admin/programme/addProg">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="progYear" value="1">
		<div class="modal-head"><h2 id="addProgrammeTitle">Add new programme</h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="addProgrammeId">Programme ID (for example KCLDC)</label>
				<input id="addProgrammeId" name="programmeId" required minlength="5" maxlength="8"></div>
			<div class="form-field"><label for="addProgrammeYears">Number of years</label>
				<input id="addProgrammeYears" name="numYears" type="number" min="1" max="5" value="1" required></div>
			<div class="form-field"><label for="addProgrammeCoordinator">Programme coordinator</label>
				<select id="addProgrammeCoordinator" name="coordinatorId" required>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save</button>
		</div>
	</form>
</dialog>

<dialog id="editProgramme" class="modal" aria-labelledby="editProgrammeTitle">
	<form method="post" action="${ctx}/admin/programme/update">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="programmeId">
		<div class="modal-head"><h2 id="editProgrammeTitle">Edit programme <span data-text="programmeId"></span></h2></div>
		<div class="modal-body">
			<div class="form-field"><label for="editProgrammeYears">Number of years</label>
				<input id="editProgrammeYears" name="numYears" type="number" min="1" max="5" required></div>
			<div class="form-field"><label for="editProgrammeYear">Programme year</label>
				<input id="editProgrammeYear" name="progYear" type="number" min="1" max="10" required></div>
			<div class="form-field"><label for="editProgrammeCoordinator">Programme coordinator</label>
				<select id="editProgrammeCoordinator" name="coordinatorId">
					<option value="">Unassigned</option>
					<c:forEach var="lecturer" items="${lecturers}">
						<option value="<c:out value='${lecturer.lectId}'/>"><c:out value="${lecturer.firstName} ${lecturer.lastName}"/></option>
					</c:forEach>
				</select>
				<span class="hint">Existing applications keep the lecturer they were assigned to.</span></div>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button">Save changes</button>
		</div>
	</form>
</dialog>

<dialog id="deleteProgramme" class="modal" aria-labelledby="deleteProgrammeTitle">
	<form method="post" action="${ctx}/admin/programme/listall" data-action-template="${ctx}/admin/programme/delete/{programmeId}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<div class="modal-head"><h2 id="deleteProgrammeTitle">Delete programme</h2></div>
		<div class="modal-body">
			<p>Are you sure you want to delete programme <strong><span data-text="programmeId"></span></strong>?</p>
			<p class="hint">Programmes that have postponement applications are archived instead of deleted so that history is preserved; archived programmes can be restored.</p>
		</div>
		<div class="modal-actions">
			<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
			<button type="submit" class="button button-danger">Delete</button>
		</div>
	</form>
</dialog>
