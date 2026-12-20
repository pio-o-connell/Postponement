<%@ include file="/WEB-INF/jsp/include.jsp"%>

<section class="welcome-panel" aria-labelledby="welcome-heading">
	<h2 id="welcome-heading">Welcome to the Postponement system</h2>
	<p>
		A completed withdrawal form is required when applying for a postponement.
		Download the form below before starting your application.
	</p>
	<a class="button" href="<c:url value='/home/downloadForm'/>" download target="_blank">
		Download withdrawal form
	</a>
</section>
