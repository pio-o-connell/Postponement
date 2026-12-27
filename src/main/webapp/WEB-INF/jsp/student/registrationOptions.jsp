<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:choose>
	<c:when test="${empty selectedProgramme}"><p class="hint">Select a programme to see its modules.</p></c:when>
	<c:when test="${empty availableModules}"><p>No active modules are available for this programme.</p></c:when>
	<c:otherwise>
		<fieldset>
			<legend>Modules for <c:out value="${selectedProgramme}"/></legend>
			<c:forEach var="module" items="${availableModules}">
				<c:set var="moduleCrn">${module.crnNumber}</c:set>
				<div><label><input type="checkbox" name="crns" value="<c:out value='${moduleCrn}'/>"
					${selectedCrns.contains(moduleCrn) ? 'checked' : ''}>
					<c:out value="${module.moduleId}"/> - <c:out value="${module.name}"/> (CRN <c:out value="${module.crnNumber}"/>)
				</label></div>
			</c:forEach>
		</fieldset>
		<p class="hint">Select at least one module when choosing a programme.</p>
	</c:otherwise>
</c:choose>
