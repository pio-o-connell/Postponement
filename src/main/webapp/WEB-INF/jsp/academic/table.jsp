<%@ include file="/WEB-INF/jsp/include.jsp"%>
<%-- Offering table: every academic identifier is shown; no internal database ids. --%>
<c:choose>
	<c:when test="${not empty offerings}">
		<div class="table-wrap">
			<table>
				<thead><tr><th>Programme</th><th>Year</th><th>Module</th><th>CRN</th><th>Academic year</th>
					<th>Semester</th><th>Lecturer</th></tr></thead>
				<tbody>
					<c:forEach var="o" items="${offerings}">
						<tr>
							<td><c:out value="${o.programmeName}"/> (<c:out value="${o.programmeCode}"/>)</td>
							<td>Year <c:out value="${o.yearNumber}"/></td>
							<td><c:out value="${o.moduleName}"/> (<c:out value="${o.moduleCode}"/>)</td>
							<td><c:out value="${o.crn}"/></td>
							<td><c:out value="${o.academicYear}"/></td>
							<td>Semester <c:out value="${o.semesterNumber}"/></td>
							<td><c:out value="${o.lecturerName}"/> (<c:out value="${o.lecturerId}"/>)</td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</div>
	</c:when>
	<c:otherwise><p class="muted">There are no offerings to show.</p></c:otherwise>
</c:choose>
