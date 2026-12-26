<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="panel">
	<c:choose>
		<c:when test="${verified}">
			<h2>Payment successful</h2>
			<p>Your postponement application has been submitted successfully and is awaiting academic review.</p>
		</c:when>
		<c:otherwise>
			<h2>Payment outstanding</h2>
			<p class="notice notice-warning"><strong>Payment outstanding - Your application cannot proceed.</strong>
				Your application is saved, but it has not yet been submitted for academic review.</p>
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
