<%@ include file="/WEB-INF/jsp/include.jsp"%>
<!DOCTYPE html>
<html lang="en">
<head>
	<meta charset="UTF-8">
	<meta name="viewport" content="width=device-width, initial-scale=1">
	<meta name="_csrf" content="<c:out value='${_csrf.token}'/>">
	<meta name="_csrf_header" content="<c:out value='${_csrf.headerName}'/>">
	<sec:authorize access="isAuthenticated()"><meta name="notifications-enabled" content="true"></sec:authorize>
	<title><c:out value="${layoutTitle}" /> | Postponement</title>
	<link rel="icon" type="image/jpeg" href="<c:url value="/resources/images/favicon-2.jpg" />">
	<link href="<c:url value="/resources/css/Group2.css" />" rel="stylesheet">
	<script src="<c:url value="/resources/js/admin.js" />" postpone></script>
	<script src="<c:url value="/resources/js/postponement-api.js" />" defer></script></head>
<body data-context-path="<c:out value='${pageContext.request.contextPath}'/>">
	<div class="site-shell">
		<jsp:include page="/WEB-INF/jsp/templating/header.jsp" />

		<main id="main-content" class="site-content" tabindex="-1">
			<div class="page-heading">
				<p class="page-eyebrow">Postponement system</p>
				<h1><c:out value="${layoutTitle}" /></h1>
			</div>
			<jsp:include page="/WEB-INF/jsp/templating/flash.jsp" />
			<div id="notificationNotice" class="notice" role="status" aria-live="polite" hidden></div>
			<div class="page-body">
				<jsp:include page="${layoutBody}" />
			</div>
		</main>

		<jsp:include page="/WEB-INF/jsp/templating/footer.jsp" />
	</div>
</body>
</html>
