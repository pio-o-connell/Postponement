<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<p class="hint">Programme coordinators and module offering lecturers. Reassigning a lecturer changes only the lecturer of that CRN;
	the module, programme year and semester are not edited. <a href="${ctx}/admin/academic">Module offerings</a></p>

<form method="get" action="${ctx}/admin/academic/assignments" class="toolbar">
	<label for="programmeFilter">Programme</label>
	<select id="programmeFilter" name="programme" onchange="this.form.submit()">
		<option value="">Choose a programme</option>
		<c:forEach var="p" items="${choices.programmes}">
			<option value="<c:out value='${p.code}'/>" ${p.code eq selectedProgramme ? 'selected' : ''}><c:out value="${p.name}"/> (<c:out value="${p.code}"/>)</option>
		</c:forEach>
	</select>
	<noscript><button type="submit" class="button">Show</button></noscript>
</form>

<c:if test="${not empty programmeRow}">
	<h2>Programme coordinator</h2>
	<p><c:out value="${programmeRow.name}"/> (<c:out value="${programmeRow.code}"/>): 
		<c:choose>
			<c:when test="${not empty programmeRow.coordinatorId}"><strong><c:out value="${programmeRow.coordinatorName}"/></strong> (<c:out value="${programmeRow.coordinatorId}"/>)</c:when>
			<c:otherwise><span class="status status-pending">No coordinator assigned</span></c:otherwise>
		</c:choose>
		<a href="${ctx}/admin/programme/display/id/${programmeRow.code}">Edit programme</a></p>
</c:if>

<c:if test="${not empty selectedProgramme}">
	<h2>Module offerings and lecturers</h2>
	<c:if test="${unassignedCount > 0}">
		<div class="notice notice-warning" role="status"><c:out value="${unassignedCount}"/> offering(s) have no lecturer assigned.</div>
	</c:if>
	<c:choose>
		<c:when test="${not empty offerings}">
			<div class="table-wrap">
				<table>
					<thead><tr><th>Year</th><th>Module</th><th>CRN</th><th>Academic year</th><th>Semester</th><th>Lecturer</th><th>Reassign</th></tr></thead>
					<tbody>
						<c:forEach var="o" items="${offerings}">
							<tr>
								<td>Year <c:out value="${o.yearNumber}"/></td>
								<td><c:out value="${o.moduleName}"/> (<c:out value="${o.moduleCode}"/>)</td>
								<td><c:out value="${o.crn}"/></td>
								<td><c:out value="${o.academicYear}"/></td>
								<td>Semester <c:out value="${o.semesterNumber}"/></td>
								<td><c:choose>
									<c:when test="${empty o.lecturerId}"><span class="status status-pending">Unassigned</span></c:when>
									<c:otherwise><c:out value="${o.lecturerName}"/> (<c:out value="${o.lecturerId}"/>)</c:otherwise>
								</c:choose></td>
								<td>
									<form method="post" action="${ctx}/admin/academic/assignments/reassign">
										<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
										<input type="hidden" name="programme" value="<c:out value='${selectedProgramme}'/>">
										<input type="hidden" name="crn" value="<c:out value='${o.crn}'/>">
										<input type="hidden" name="academicYear" value="<c:out value='${o.academicYear}'/>">
										<input type="hidden" name="semester" value="<c:out value='${o.semesterNumber}'/>">
										<select name="lecturer" aria-label="Lecturer for CRN ${o.crn}">
											<option value="">Unassigned</option>
											<c:forEach var="l" items="${lecturers}">
												<option value="<c:out value='${l.lectId}'/>" ${l.lectId eq o.lecturerId ? 'selected' : ''}><c:out value="${l.firstName}"/> <c:out value="${l.lastName}"/> (<c:out value="${l.lectId}"/>)</option>
											</c:forEach>
										</select>
										<button type="submit" class="pill pill-view">Save</button>
									</form>
								</td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</div>
		</c:when>
		<c:otherwise><p class="muted">This programme has no offerings yet.</p></c:otherwise>
	</c:choose>
</c:if>
