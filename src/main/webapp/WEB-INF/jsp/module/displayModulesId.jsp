<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="toolbar">
	<h2>Module <c:out value="${id}"/></h2>
	<div class="action-pills"><a class="pill pill-neutral" href="${ctx}/admin/module/listall">Back to modules</a></div>
</div>

<c:choose>
	<c:when test="${not empty offerings}">
		<div class="table-wrap">
			<table id="myTable">
				<thead>
					<tr>
						<th>Programme</th><th>Year</th><th>Module</th><th>CRN</th>
						<th>Academic year</th><th>Semester</th><th>Lecturer</th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="o" items="${offerings}">
						<tr>
							<td><c:out value="${o.programmeName}"/> (<c:out value="${o.programmeCode}"/>)</td>
							<td>Year <c:out value="${o.yearNumber}"/></td>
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
	<c:otherwise><div class="notification warning">No active offerings of module <c:out value="${id}"/>.</div></c:otherwise>
</c:choose>

<c:if test="${not empty postponements}">
	<a href="${ctx}/postponement/list/moduleId/<c:out value='${id}'/>" class="button">View postponements from this module</a>
</c:if>
<c:if test="${empty postponements}">
	<div class="notification warning"><p>No postponements from this module</p></div>
</c:if>
