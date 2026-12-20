<%@ include file="/WEB-INF/jsp/include.jsp"%>

<section class="auth-panel" aria-labelledby="login-heading">
	<p class="page-eyebrow">Account access</p>
	<h2 id="login-heading">Sign in to Postponement</h2>
	<p class="muted">Use your institutional account to submit and manage applications.</p>

	<c:if test="${not empty error}">
		<div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
	</c:if>
	<c:if test="${not empty msg}">
		<div class="alert alert-success" role="status"><c:out value="${msg}" /></div>
	</c:if>

	<form class="stacked-form" name="f" action="<c:url value='/j_spring_security_check'/>" method="POST">
		<c:if test="${not empty _csrf}">
			<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
		</c:if>
		<div class="form-field">
			<label for="username">Username</label>
			<input id="username" type="text" name="j_username" autocomplete="username" required>
		</div>
		<div class="form-field">
			<label for="password">Password</label>
			<input id="password" type="password" name="j_password" autocomplete="current-password" required>
		</div>
		<button class="button" name="submit" type="submit">Log in</button>
	</form>
</section>
