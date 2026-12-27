<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:url var="registrationOptionsUrl" value="/admin/student/registration-options"/>
<div class="form-field">
	<label for="newStudentProgramme">Programme</label>
	<select id="newStudentProgramme" name="programmeId" data-add-student-programme
		data-options-url="<c:out value='${registrationOptionsUrl}'/>">
		<option value="">No programme</option>
		<c:forEach var="programme" items="${availableProgrammes}">
			<option value="<c:out value='${programme.programmeId}'/>"
				${selectedProgramme eq programme.programmeId ? 'selected' : ''}><c:out value="${programme.programmeId}"/></option>
		</c:forEach>
	</select>
</div>
<div data-add-student-modules><jsp:include page="/WEB-INF/jsp/student/registrationOptions.jsp"/></div>
