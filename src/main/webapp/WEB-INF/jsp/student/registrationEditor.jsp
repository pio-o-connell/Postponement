<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:url var="studentDetailsUrl" value="/admin/student/display/id/${id}"/>
<c:choose>
	<c:when test="${registrationDialog}">
		<c:url var="programmePickerUrl" value="/admin/student/display/id/${id}/registrations/edit"/>
	</c:when>
	<c:otherwise><c:set var="programmePickerUrl" value="${studentDetailsUrl}"/></c:otherwise>
</c:choose>
<form method="get" action="<c:out value='${programmePickerUrl}'/>" class="stacked-form"
	data-registration-picker="${registrationDialog}">
	<input type="hidden" name="editRegistrations" value="true">
	<div class="form-field">
		<label for="registrationProgramme">Programme and year</label>
		<select id="registrationProgramme" name="programmeId" data-registration-programme required>
			<option value="">Select a programme and year</option>
			<c:forEach var="option" items="${programmeYearOptions}">
				<option value="<c:out value='${option.key}'/>"
					${selectedProgramme eq option.key ? 'selected' : ''}><c:out value="${option.value}"/></option>
			</c:forEach>
		</select>
	</div>
	<button type="submit" class="button button-secondary">Show modules</button>
</form>
<c:if test="${not empty selectedProgramme}">
	<c:url var="saveRegistrationsUrl" value="/admin/student/display/id/${id}/registrations"/>
	<form method="post" action="<c:out value='${saveRegistrationsUrl}'/>" class="stacked-form"
		data-registration-save="${registrationDialog}">
		<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
		<input type="hidden" name="programmeId" value="<c:out value='${selectedProgramme}'/>">
		<jsp:include page="/WEB-INF/jsp/student/registrationOptions.jsp"/>
		<c:if test="${hasRegistrations}">
			<label><input type="checkbox" name="confirmed" value="true" required>
				I confirm that the student's existing registrations will be replaced.</label>
		</c:if>
		<div><button type="submit" class="button"><c:choose>
			<c:when test="${registrationDialog}">Save Programme / Modules</c:when>
			<c:otherwise>Save</c:otherwise>
		</c:choose></button>
			<c:choose>
				<c:when test="${registrationDialog}">
					<button type="button" class="button button-secondary" data-close-dialog>Cancel</button>
				</c:when>
				<c:otherwise>
					<a class="button button-secondary" href="<c:out value='${studentDetailsUrl}'/>">Cancel</a>
				</c:otherwise>
			</c:choose>
		</div>
	</form>
</c:if>
<c:if test="${empty selectedProgramme and not registrationDialog}">
	<p><a class="button button-secondary" href="<c:out value='${studentDetailsUrl}'/>">Cancel</a></p>
</c:if>
