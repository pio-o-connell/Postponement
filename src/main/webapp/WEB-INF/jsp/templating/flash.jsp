<%@ include file="/WEB-INF/jsp/include.jsp"%>
<c:if test="${not empty message}">
	<c:set var="flashType" value="${empty flashType ? 'success' : flashType}"/>
	<c:set var="flashRole" value="${flashType == 'error' ? 'alert' : 'status'}"/>
	<div class="flash-notice flash-${flashType}" role="${flashRole}" aria-live="polite">
		<span class="flash-message"><c:out value="${message}"/></span>
		<button type="button" class="flash-close" data-dismiss-notice aria-label="Dismiss notification">&times;</button>
	</div>
</c:if>
