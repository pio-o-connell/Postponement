<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>Administrator dashboard</h2>
<p>Manage the application's records, lecturer assignments and user accounts. Academic decisions are made by lecturers.</p>
<div class="choice-grid">
	<a class="choice-card" href="${ctx}/admin/postponement/listall"><strong>Postponements</strong>View, create, correct, reassign and archive applications.</a>
	<a class="choice-card" href="${ctx}/admin/payments"><strong>Payments</strong>View transactions, payment attempts and refunds.</a>
	<a class="choice-card" href="${ctx}/admin/student/listall"><strong>Students</strong>Manage student records.</a>
	<a class="choice-card" href="${ctx}/admin/lecturer/listall"><strong>Lecturers</strong>Manage lecturer records.</a>
	<a class="choice-card" href="${ctx}/admin/module/listall"><strong>Modules</strong>Manage modules.</a>
	<a class="choice-card" href="${ctx}/admin/programme/listall"><strong>Programmes</strong>Manage programmes.</a>
	<a class="choice-card" href="${ctx}/admin/users"><strong>Users</strong>Manage user accounts and roles.</a>
	<a class="choice-card" href="${ctx}/admin/assignments"><strong>Assignments</strong>Assign programme coordinators and module lecturers.</a>
</div>
