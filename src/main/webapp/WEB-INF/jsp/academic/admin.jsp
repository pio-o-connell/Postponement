<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<p class="hint">Every offering is identified by its programme, year, module, CRN, academic year, semester and lecturer.
	Nothing is inferred from a code or name: 	you choose each value and confirm it before it is saved. <a href="${ctx}/admin/academic/setup">Academic setup</a> | <a href="${ctx}/admin/academic/assignments">Lecturer assignments</a></p>

<form method="get" action="${ctx}/admin/academic" class="toolbar">
	<label for="programmeFilter">Show offerings for programme</label>
	<select id="programmeFilter" name="programme" onchange="this.form.submit()">
		<option value="">Choose a programme</option>
		<c:forEach var="p" items="${choices.programmes}">
			<option value="<c:out value='${p.code}'/>" ${p.code eq selectedProgramme ? 'selected' : ''}><c:out value="${p.name}"/> (<c:out value="${p.code}"/>)</option>
		</c:forEach>
	</select>
	<noscript><button type="submit" class="button">Show</button></noscript>
</form>

<%@ include file="/WEB-INF/jsp/academic/table.jsp"%>

<c:choose>
	<c:when test="${not empty review}">
		<h2>Confirm new offering</h2>
		<div class="notice" role="status">
			<p>The system is about to create this offering:</p>
			<ul>
				<li>Programme: <strong><c:out value="${review.programme}"/></strong>, year <strong><c:out value="${review.year}"/></strong></li>
				<li>Module: <strong><c:out value="${review.module}"/></strong></li>
				<li>CRN: <strong><c:out value="${review.crn}"/></strong></li>
				<li>Semester: <strong><c:out value="${review.semesterLabel}"/></strong></li>
				<li>Lecturer: <strong><c:out value="${review.lecturerName}"/> (<c:out value="${review.lecturer}"/>)</strong></li>
			</ul>
		</div>
		<form method="post" action="${ctx}/admin/academic/offering">
			<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
			<input type="hidden" name="programme" value="<c:out value='${review.programme}'/>">
			<input type="hidden" name="year" value="<c:out value='${review.year}'/>">
			<input type="hidden" name="module" value="<c:out value='${review.module}'/>">
			<input type="hidden" name="semester" value="<c:out value='${review.semester}'/>">
			<input type="hidden" name="crn" value="<c:out value='${review.crn}'/>">
			<input type="hidden" name="lecturer" value="<c:out value='${review.lecturer}'/>">
			<button type="submit" class="button">Confirm and save</button>
			<a class="button button-secondary" href="${ctx}/admin/academic?programme=<c:out value='${review.programme}'/>">Cancel</a>
		</form>
	</c:when>
	<c:otherwise>
		<h2>Add a module offering</h2>
		<form method="get" action="${ctx}/admin/academic/offering/review">
			<div class="form-field"><label for="offProgramme">Programme</label>
				<select id="offProgramme" name="programme" required>
					<c:forEach var="p" items="${choices.programmes}">
						<option value="<c:out value='${p.code}'/>" ${p.code eq selectedProgramme ? 'selected' : ''}><c:out value="${p.name}"/> (<c:out value="${p.code}"/>, <c:out value="${p.numYears}"/> years)</option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="offYear">Programme year</label>
				<input id="offYear" name="year" type="number" min="1" required></div>
			<div class="form-field"><label for="offModule">Module (only modules of the chosen programme are accepted)</label>
				<select id="offModule" name="module" required>
					<c:forEach var="m" items="${choices.modules}">
						<option value="<c:out value='${m.code}'/>"><c:out value="${m.programmeCode}"/> &ndash; <c:out value="${m.name}"/> (<c:out value="${m.code}"/>)</option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="offSemester">Academic year and semester</label>
				<select id="offSemester" name="semester" required>
					<c:forEach var="s" items="${choices.semesters}">
						<option value="<c:out value='${s.academicYear}|${s.semesterNumber}'/>"><c:out value="${s.academicYear}"/> &ndash; Semester <c:out value="${s.semesterNumber}"/></option>
					</c:forEach>
				</select></div>
			<div class="form-field"><label for="offCrn">CRN</label>
				<input id="offCrn" name="crn" type="number" min="1" required></div>
			<div class="form-field"><label for="offLecturer">Lecturer</label>
				<select id="offLecturer" name="lecturer" required>
					<c:forEach var="l" items="${lecturers}">
						<option value="<c:out value='${l.lectId}'/>"><c:out value="${l.firstName}"/> <c:out value="${l.lastName}"/> (<c:out value="${l.lectId}"/>)</option>
					</c:forEach>
				</select></div>
			<button type="submit" class="button">Review</button>
		</form>
	</c:otherwise>
</c:choose>
