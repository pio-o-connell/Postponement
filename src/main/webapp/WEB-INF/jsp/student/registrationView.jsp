<%@ include file="/WEB-INF/jsp/include.jsp"%>

<dl>
	<dt>Programme</dt>
	<dd>
		<c:choose>
			<c:when test="${not empty enrolments}">
				<c:forEach var="enrolment" items="${enrolments}" varStatus="status"><c:if test="${not status.first}">, </c:if><c:out value="${enrolment.programmeName}"/> (<c:out value="${enrolment.programmeCode}"/>), Year <c:out value="${enrolment.yearNumber}"/></c:forEach>
			</c:when>
			<c:otherwise>No programme</c:otherwise>
		</c:choose>
	</dd>
	<dt>Module offerings</dt>
	<dd>
		<c:choose>
			<c:when test="${not empty offerings}">
				<ul><c:forEach var="offering" items="${offerings}">
					<li><c:out value="${offering.moduleName}"/> (<c:out value="${offering.moduleCode}"/>),
						CRN <c:out value="${offering.crn}"/>, Year <c:out value="${offering.yearNumber}"/>,
						<c:out value="${offering.academicYear}"/> semester <c:out value="${offering.semesterNumber}"/>,
						<c:choose>
							<c:when test="${not empty offering.lecturerId}">lecturer <c:out value="${offering.lecturerName}"/></c:when>
							<c:otherwise>no lecturer assigned</c:otherwise>
						</c:choose></li>
				</c:forEach></ul>
			</c:when>
			<c:otherwise>No modules</c:otherwise>
		</c:choose>
	</dd>
</dl>
