<%@ include file="/WEB-INF/jsp/include.jsp"%>

<h2>Lecturer dashboard</h2>
<p>Welcome, <strong><c:out value="${empty lecturerName ? lecturerId : lecturerName}"/></strong>.
	Review applications assigned to your lecturer account.</p>
<p>Pending postponement decisions: <strong><c:out value="${pendingCount}"/></strong></p>
<ul>
	<li><a href="<c:url value='/lecturer/pending'/>">Pending applications</a></li>
	<li><a href="<c:url value='/lecturer/processed'/>">Processed applications</a></li>
	<li><a href="<c:url value='/lecturer/offerings'/>">My modules</a></li>
	<li><a href="<c:url value='/lecturer/profile'/>">My profile</a></li>
</ul>

<c:if test="${not empty coordinatedProgrammes}">
	<h3>Programme coordinator</h3>
	<ul>
		<c:forEach var="p" items="${coordinatedProgrammes}">
			<li><c:out value="${p.name}"/> (<c:out value="${p.code}"/>), <c:out value="${p.numYears}"/> years</li>
		</c:forEach>
	</ul>
</c:if>

<h3>My modules</h3>
<%@ include file="/WEB-INF/jsp/academic/grouped.jsp"%>
