<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty message}">
	<div class="notice" role="status"><c:out value="${message}"/></div>
</c:if>

<h2>Submit a postponement</h2>
<p>Choose the type of application. You do not need to enter any identifiers: your programme, modules and the
	responsible lecturers are looked up automatically. A completed official postponement form (PDF) must be uploaded.</p>

<div class="choice-grid">
	<a class="choice-card" href="${ctx}/admin/postponement/addModulePostponementPage1">
		<strong>Module postponement</strong>
		Postpone one of the modules you are currently registered for (maximum of three module postponements).
	</a>
	<a class="choice-card" href="${ctx}/admin/postponement/addProgrammePostponementPage1">
		<strong>Programme postponement</strong>
		Postpone your whole programme: every registered module is included in one application (maximum of one).
	</a>
</div>
<p><a href="${ctx}/home/downloadForm" download target="_blank">Download the official postponement form</a></p>
