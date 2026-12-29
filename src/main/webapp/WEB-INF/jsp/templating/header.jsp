<%@ include file="/WEB-INF/jsp/include.jsp"%>

<header class="site-header">
	<div class="brand">
		<a class="brand-link" href="<c:url value='/home'/>">
			<img src="<c:url value='/resources/images/cit-logo.png'/>" alt="Cork Institute of Technology">
			<span>
				<strong>Postponement</strong>
				<small>Student application system</small>
			</span>
		</a>
	</div>

	<nav class="site-nav" aria-label="Main navigation">
		<sec:authorize access="isAnonymous()">
			<a href="<c:url value='/home'/>" ${activeNav eq 'home' ? 'class="active" aria-current="page"' : ''}>Home</a>
		</sec:authorize>
		<sec:authorize access="hasRole('ROLE_ADMIN')">
			<a href="<c:url value='/admin/dashboard'/>" ${activeNav eq 'admin-dashboard' ? 'class="active" aria-current="page"' : ''}>Home</a>
			<a href="<c:url value='/admin/postponement/listall'/>" ${activeNav eq 'admin-postponements' ? 'class="active" aria-current="page"' : ''}>Postponements</a>
			<a href="<c:url value='/admin/student/listall'/>" ${activeNav eq 'admin-students' ? 'class="active" aria-current="page"' : ''}>Students</a>
			<a href="<c:url value='/admin/lecturer/listall'/>" ${activeNav eq 'admin-lecturers' ? 'class="active" aria-current="page"' : ''}>Lecturers</a>
			<a href="<c:url value='/admin/module/listall'/>" ${activeNav eq 'admin-modules' ? 'class="active" aria-current="page"' : ''}>Modules</a>
			<a href="<c:url value='/admin/programme/listall'/>" ${activeNav eq 'admin-programmes' ? 'class="active" aria-current="page"' : ''}>Programmes</a>
			<a href="<c:url value='/admin/users'/>" ${activeNav eq 'admin-users' ? 'class="active" aria-current="page"' : ''}>Users</a>
			<a href="<c:url value='/admin/assignments'/>" ${activeNav eq 'admin-assignments' ? 'class="active" aria-current="page"' : ''}>Assignments</a>
			<a href="<c:url value='/admin/academic'/>" ${activeNav eq 'admin-academic' ? 'class="active" aria-current="page"' : ''}>Offerings</a>
		</sec:authorize>
		<sec:authorize access="hasRole('ROLE_LECTURER') and !hasRole('ROLE_ADMIN')">
			<a href="<c:url value='/lecturer/dashboard'/>" ${activeNav eq 'lecturer-dashboard' ? 'class="active" aria-current="page"' : ''}>Home</a>
			<a href="<c:url value='/lecturer/pending'/>" ${activeNav eq 'lecturer-pending' ? 'class="active" aria-current="page"' : ''}>Pending Applications</a>
			<a href="<c:url value='/lecturer/offerings'/>" ${activeNav eq 'lecturer-offerings' ? 'class="active" aria-current="page"' : ''}>My Offerings</a>
			<a href="<c:url value='/lecturer/processed'/>" ${activeNav eq 'lecturer-processed' ? 'class="active" aria-current="page"' : ''}>Processed Applications</a>
			<a href="<c:url value='/lecturer/profile'/>" ${activeNav eq 'lecturer-profile' ? 'class="active" aria-current="page"' : ''}>My Profile</a>
		</sec:authorize>
		<sec:authorize access="hasRole('ROLE_USER') and !hasRole('ROLE_ADMIN') and !hasRole('ROLE_LECTURER')">
			<a href="<c:url value='/student/dashboard'/>" ${activeNav eq 'student-dashboard' ? 'class="active" aria-current="page"' : ''}>Home</a>
			<a href="<c:url value='/student/submit'/>" ${activeNav eq 'student-submit' ? 'class="active" aria-current="page"' : ''}>Submit Postponement</a>
			<a href="<c:url value='/student/registrations'/>" ${activeNav eq 'student-registrations' ? 'class="active" aria-current="page"' : ''}>My Registered Modules</a>
			<a href="<c:url value='/student/applications'/>" ${activeNav eq 'student-applications' ? 'class="active" aria-current="page"' : ''}>My Postponement Applications</a>
			<a href="<c:url value='/student/profile'/>" ${activeNav eq 'student-profile' ? 'class="active" aria-current="page"' : ''}>My Profile</a>
		</sec:authorize>
	</nav>

	<div class="account-bar">
		<sec:authorize access="isAuthenticated()">
			<span class="account-name">Signed in as <strong><sec:authentication property="name" /></strong></span>
			<%-- Exactly one badge, chosen by priority Administrator, Lecturer, Student from the authenticated authorities. --%>
			<sec:authorize access="hasRole('ROLE_ADMIN')"><span class="role-badge">Administrator</span></sec:authorize>
			<sec:authorize access="hasRole('ROLE_LECTURER') and !hasRole('ROLE_ADMIN')"><span class="role-badge">Lecturer</span></sec:authorize>
			<sec:authorize access="hasRole('ROLE_USER') and !hasRole('ROLE_ADMIN') and !hasRole('ROLE_LECTURER')"><span class="role-badge">Student</span></sec:authorize>
			<form:form action="${pageContext.request.contextPath}/j_spring_security_logout" method="post">
				<button type="submit" class="button button-secondary">Log out</button>
			</form:form>
		</sec:authorize>
		<sec:authorize access="isAnonymous()">
			<a class="button button-secondary" href="<c:url value='/login'/>">Log in</a>
		</sec:authorize>
	</div>
</header>
