<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:choose>
	<c:when test="${empty selectedProgramme}"><p class="hint">Select a programme and year to see its module offerings.</p></c:when>
	<c:when test="${empty availableOfferings}"><p>No active module offerings are available for <c:out value="${selectedProgrammeLabel}"/>.</p></c:when>
	<c:otherwise>
		<fieldset>
			<legend>Module offerings for <c:out value="${selectedProgrammeLabel}"/></legend>
			<c:forEach var="offering" items="${availableOfferings}">
				<div><label><input type="checkbox" name="crns" value="${offering.crn}"
					${selectedCrns.contains(offering.crn) ? 'checked' : ''}>
					<c:out value="${offering.moduleName}"/> (<c:out value="${offering.moduleCode}"/>),
					CRN <c:out value="${offering.crn}"/>, <c:out value="${offering.academicYear}"/>
					semester <c:out value="${offering.semesterNumber}"/>,
					<c:choose>
						<c:when test="${not empty offering.lecturerId}">lecturer <c:out value="${offering.lecturerName}"/></c:when>
						<c:otherwise>no lecturer assigned</c:otherwise>
					</c:choose>
				</label></div>
			</c:forEach>
		</fieldset>
		<p class="hint">The student will be placed in <strong><c:out value="${selectedProgrammeLabel}"/></strong> and registered for the ticked offerings.</p>
	</c:otherwise>
</c:choose>
