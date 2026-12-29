<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<p class="hint">Create the academic structure, then enrol and register students. Registration is always for a
	visible CRN of an offering in the student's own programme.
	<a href="${ctx}/admin/academic">View offerings</a></p>

<h2>Programme</h2>
<form method="post" action="${ctx}/admin/academic/setup/programme">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="spCode">Programme code</label><input id="spCode" name="code" maxlength="20" required></div>
	<div class="form-field"><label for="spName">Programme name</label><input id="spName" name="name" maxlength="100" required></div>
	<div class="form-field"><label for="spYears">Number of years</label><input id="spYears" name="years" type="number" min="1" max="10" required></div>
	<div class="form-field"><label for="spCoord">Programme coordinator</label>
		<select id="spCoord" name="coordinator"><option value="">None</option>
			<c:forEach var="l" items="${lecturers}"><option value="<c:out value='${l.lectId}'/>"><c:out value="${l.firstName}"/> <c:out value="${l.lastName}"/> (<c:out value="${l.lectId}"/>)</option></c:forEach>
		</select></div>
	<button type="submit" class="button">Save programme</button>
</form>

<h2>Module in a programme</h2>
<form method="post" action="${ctx}/admin/academic/setup/module">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="smProg">Programme</label>
		<select id="smProg" name="programme" required>
			<c:forEach var="p" items="${choices.programmes}"><option value="<c:out value='${p.code}'/>"><c:out value="${p.name}"/> (<c:out value="${p.code}"/>)</option></c:forEach>
		</select></div>
	<div class="form-field"><label for="smCode">Module code</label><input id="smCode" name="code" maxlength="20" required></div>
	<div class="form-field"><label for="smName">Module name (used when the code is new)</label><input id="smName" name="name" maxlength="100"></div>
	<button type="submit" class="button">Add module</button>
</form>

<h2>Academic year</h2>
<form method="post" action="${ctx}/admin/academic/setup/year">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="syName">Academic year (for example 2026/27)</label><input id="syName" name="name" maxlength="20" required></div>
	<div class="form-field"><label for="syStart">Start date</label><input id="syStart" name="start" type="date" required></div>
	<div class="form-field"><label for="syEnd">End date</label><input id="syEnd" name="end" type="date" required></div>
	<button type="submit" class="button">Save academic year</button>
</form>

<h2>Semester</h2>
<form method="post" action="${ctx}/admin/academic/setup/semester">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="ssYear">Academic year</label>
		<select id="ssYear" name="year" required>
			<c:forEach var="y" items="${choices.academicYears}"><option value="<c:out value='${y}'/>"><c:out value="${y}"/></option></c:forEach>
		</select></div>
	<div class="form-field"><label for="ssNum">Semester number</label><input id="ssNum" name="number" type="number" min="1" required></div>
	<div class="form-field"><label for="ssStart">Start date</label><input id="ssStart" name="start" type="date" required></div>
	<div class="form-field"><label for="ssEnd">End date</label><input id="ssEnd" name="end" type="date" required></div>
	<button type="submit" class="button">Save semester</button>
</form>

<h2>Enrol a student on a programme</h2>
<form method="post" action="${ctx}/admin/academic/setup/enrol">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="seStudent">Student</label>
		<select id="seStudent" name="student" required>
			<c:forEach var="s" items="${students}"><option value="<c:out value='${s.studentId}'/>"><c:out value="${s.firstName}"/> <c:out value="${s.lastName}"/> (<c:out value="${s.studentId}"/>)</option></c:forEach>
		</select></div>
	<div class="form-field"><label for="seProg">Programme</label>
		<select id="seProg" name="programme" required>
			<c:forEach var="p" items="${choices.programmes}"><option value="<c:out value='${p.code}'/>"><c:out value="${p.name}"/> (<c:out value="${p.code}"/>, <c:out value="${p.numYears}"/> years)</option></c:forEach>
		</select></div>
	<div class="form-field"><label for="seYear">Programme year</label><input id="seYear" name="year" type="number" min="1" required></div>
	<button type="submit" class="button">Enrol student</button>
</form>

<h2>Register a student for a module offering</h2>
<form method="post" action="${ctx}/admin/academic/setup/register">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="form-field"><label for="srStudent">Student</label>
		<select id="srStudent" name="student" required>
			<c:forEach var="s" items="${students}"><option value="<c:out value='${s.studentId}'/>"><c:out value="${s.firstName}"/> <c:out value="${s.lastName}"/> (<c:out value="${s.studentId}"/>)</option></c:forEach>
		</select></div>
	<div class="form-field"><label for="srProg">Programme</label>
		<select id="srProg" name="programme" required>
			<c:forEach var="p" items="${choices.programmes}"><option value="<c:out value='${p.code}'/>"><c:out value="${p.name}"/> (<c:out value="${p.code}"/>)</option></c:forEach>
		</select></div>
	<div class="form-field"><label for="srCrn">CRN of the offering</label><input id="srCrn" name="crn" type="number" min="1" required></div>
	<button type="submit" class="button">Register student</button>
</form>
