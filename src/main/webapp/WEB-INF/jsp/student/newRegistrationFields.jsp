<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:url var="registrationOptionsUrl" value="/admin/student/registration-options"/>
<div class="form-field">
	<label for="newStudentProgramme">Programme and year</label>
	<select id="newStudentProgramme" name="programmeId" data-add-student-programme
		data-options-url="<c:out value='${registrationOptionsUrl}'/>">
		<option value="">No programme</option>
		<c:forEach var="option" items="${programmeYearOptions}">
			<option value="<c:out value='${option.key}'/>"
				${selectedProgramme eq option.key ? 'selected' : ''}><c:out value="${option.value}"/></option>
		</c:forEach>
	</select>
</div>
<div data-add-student-modules><jsp:include page="/WEB-INF/jsp/student/registrationOptions.jsp"/></div>
