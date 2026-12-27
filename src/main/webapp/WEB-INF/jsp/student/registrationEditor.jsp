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
		<label for="registrationProgramme">Programme</label>
		<select id="registrationProgramme" name="programmeId" data-registration-programme required>
			<option value="">Select a programme</option>
			<c:forEach var="option" items="${availableProgrammes}">
				<option value="<c:out value='${option.programmeId}'/>"
					${selectedProgramme eq option.programmeId ? 'selected' : ''}><c:out value="${option.programmeId}"/></option>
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
		<fieldset>
			<legend>Modules for <c:out value="${selectedProgramme}"/></legend>
			<c:if test="${empty availableModules}"><p>No active modules are available for this programme.</p></c:if>
			<c:forEach var="module" items="${availableModules}">
				<div>
					<label>
						<input type="checkbox" name="crns" value="${module.crnNumber}"
							${selectedCrns.contains(module.crnNumber) ? 'checked' : ''}>
						<c:out value="${module.moduleId}"/> - <c:out value="${module.name}"/> (CRN <c:out value="${module.crnNumber}"/>)
					</label>
				</div>
			</c:forEach>
		</fieldset>
		<p class="hint">Select at least one module to establish the student's programme.</p>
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
