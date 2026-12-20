<%@ include file="/WEB-INF/jsp/include.jsp"%>




<form:form method="POST" action="addProgrammePostponementPage1"
	modelAttribute="postponement">



	<div class="addModulePostponementPositioning">
		<div class="addModulePostponementText2">
			<form:label path="studentId">
				<font size="5">Enter Student ID</font>
			</form:label>
			<form:input path="studentId" readonly="true" />
			<form:errors path="studentId" cssClass="error"
				class="notification error" style="display:block"></form:errors>

			<font color="red">${message}</font> <input data-theme="b"
				type="submit" data-icon="check" value="Submit" />
		</div>
	</div>
</form:form>