<%@ include file="/WEB-INF/jsp/include.jsp"%>
<%-- Module code, CRN and (when the postponement is linked to a registration) year, academic year and semester. --%>
<dt>Module code</dt><dd><c:out value="${postponement.moduleId}"/></dd>
<dt>CRN</dt><dd><c:out value="${empty postponement.crnValue ? 'Not recorded' : postponement.crnValue}"/></dd>
<c:if test="${not empty academicContext}">
	<dt>Programme year</dt><dd>Year <c:out value="${academicContext.yearNumber}"/> of <c:out value="${academicContext.programmeName}"/> (<c:out value="${academicContext.programmeCode}"/>)</dd>
	<dt>Academic year</dt><dd><c:out value="${academicContext.academicYear}"/></dd>
	<dt>Semester</dt><dd>Semester <c:out value="${academicContext.semesterNumber}"/></dd>
</c:if>
