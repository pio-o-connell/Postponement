<%@ include file="/WEB-INF/jsp/include.jsp"%>



<form:form method="POST" action="moduleSearchResult"
	modelAttribute="module">



	<div class="moduleDropdown">
		<form:select path="moduleId" id="moduleId">
			<form:option value="">Choose module</form:option>
			<c:forEach var="option" items="${moduleOptions}">
				<form:option value="${option.key}" label="${option.value} (${option.key})"/>
			</c:forEach>
			<form:errors path="moduleId" cssClass="error"
				class="notification error" style="display:block"></form:errors>
		</form:select>
	</div>


	<input data-theme="b" type="submit" data-icon="search" value="Search" />
</form:form>

