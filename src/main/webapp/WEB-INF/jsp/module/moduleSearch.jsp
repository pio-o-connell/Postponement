<%@ include file="/WEB-INF/jsp/include.jsp"%>



<form method="POST" action="moduleSearchResult">
	<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
	<div class="moduleDropdown">
		<select name="moduleId" id="moduleId">
			<option value="">Choose module</option>
			<c:forEach var="option" items="${moduleOptions}">
				<option value="${option.key}"><c:out value="${option.value}"/> (<c:out value="${option.key}"/>)</option>
			</c:forEach>
		</select>
	</div>
	<input data-theme="b" type="submit" data-icon="search" value="Search" />
</form>

