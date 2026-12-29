<%@ include file="/WEB-INF/jsp/include.jsp"%>
<%-- Offerings grouped by academic year and semester; every academic identifier is shown, no internal ids. --%>
<c:choose>
	<c:when test="${not empty offeringGroups}">
		<c:forEach var="group" items="${offeringGroups}">
			<h3><c:out value="${group.key}"/></h3>
			<div class="table-wrap">
				<table>
					<thead><tr><th>Module</th><th>Programme</th><th>Year</th><th>CRN</th></tr></thead>
					<tbody>
						<c:forEach var="o" items="${group.value}">
							<tr>
								<td><c:out value="${o.moduleName}"/> (<c:out value="${o.moduleCode}"/>)</td>
								<td><c:out value="${o.programmeName}"/> (<c:out value="${o.programmeCode}"/>)</td>
								<td>Year <c:out value="${o.yearNumber}"/></td>
								<td><c:out value="${o.crn}"/></td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</div>
		</c:forEach>
	</c:when>
	<c:otherwise><p class="muted">No module offerings are assigned to you.</p></c:otherwise>
</c:choose>
