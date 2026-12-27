<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="panel">
	<c:choose>
		<c:when test="${verified}">
			<h2>Payment successful</h2>
			<p>Your payment has been confirmed. View your application for its current status.</p>
		</c:when>
		<c:when test="${verificationFailed}">
			<h2>Payment verification failed</h2>
			<p class="notice notice-warning">We could not verify this checkout. Your application is saved.
				Check your payment status or contact support before attempting another payment.</p>
		</c:when>
		<c:otherwise>
			<h2>Payment not confirmed</h2>
			<p class="notice notice-warning">This checkout is not yet confirmed. Your application is saved.
				Check your payment status or contact support before attempting another payment.</p>
		</c:otherwise>
	</c:choose>
	<c:if test="${not empty payment}">
		<dl class="detail-list">
			<dt>Application reference</dt><dd><c:out value="${applicationType}"/>-<c:out value="${applicationId}"/></dd>
			<dt>Fee</dt><dd>&euro;<fmt:formatNumber value="${payment.amountMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></dd>
			<dt>Currency</dt><dd><c:out value="${payment.currency}"/></dd>
			<dt>Payment status</dt><dd><c:out value="${payment.paymentStatus}"/></dd>
			<dt>Payment date</dt><dd><c:choose><c:when test="${not empty payment.paidAt}"><fmt:formatDate value="${payment.paidAt}" pattern="dd MMM yyyy HH:mm"/></c:when><c:otherwise>Not confirmed</c:otherwise></c:choose></dd>
		</dl>
	</c:if>
	<a class="button" href="${ctx}/student/applications">View my applications</a>
</div>
