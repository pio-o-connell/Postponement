<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>Payments</h2>
<div class="choice-grid">
	<div class="choice-card"><strong>&euro;<fmt:formatNumber value="${totalCollectedMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></strong>Total successful payments</div>
	<div class="choice-card"><strong>&euro;<fmt:formatNumber value="${totalRefundedMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></strong>Total refunds</div>
	<div class="choice-card"><strong><c:out value="${outstandingCount}"/></strong>Outstanding payments</div>
	<div class="choice-card"><strong><c:out value="${failedCount}"/></strong>Failed/expired/cancelled</div>
	<div class="choice-card"><strong><c:out value="${awaitingConfirmationCount}"/></strong>Awaiting confirmation</div>
</div>

<form method="get" action="${ctx}/admin/payments" class="panel">
	<label>Student <input type="text" name="studentId"></label>
	<label>Application reference <input type="text" name="applicationReference"></label>
	<label>Application type <select name="applicationType"><option value="">Any</option><option>MODULE</option><option>PROGRAMME</option></select></label>
	<label>Payment status <select name="paymentStatus"><option value="">Any</option><option>PENDING</option><option>PROCESSING</option><option>SUCCEEDED</option><option>FAILED</option><option>EXPIRED</option><option>CANCELLED</option></select></label>
	<label>Refund status <select name="refundStatus"><option value="">Any</option><option>PENDING</option><option>PROCESSING</option><option>SUCCEEDED</option><option>FAILED</option></select></label>
	<label>From <input type="date" name="from"></label>
	<label>To <input type="date" name="to"></label>
	<button type="submit" class="button">Search</button>
</form>

<div class="table-wrap">
	<table>
		<thead><tr><th>Payment</th><th>Application</th><th>Student</th><th>Type</th><th>Amount</th><th>Payment status</th><th>Paid at</th><th>Action</th></tr></thead>
		<tbody>
			<c:forEach var="payment" items="${payments}">
				<tr>
					<td><c:out value="${payment.paymentId}"/></td>
					<td><c:out value="${payment.applicationId}"/></td>
					<td><c:out value="${payment.studentId}"/></td>
					<td><c:out value="${payment.applicationType}"/></td>
					<td>&euro;<fmt:formatNumber value="${payment.amountMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></td>
					<td><c:out value="${payment.paymentStatus}"/></td>
					<td><c:choose><c:when test="${not empty payment.paidAt}"><fmt:formatDate value="${payment.paidAt}" pattern="dd MMM yyyy HH:mm"/></c:when><c:otherwise>&ndash;</c:otherwise></c:choose></td>
					<td><a class="pill pill-view" href="${ctx}/admin/payments/${payment.paymentId}">View</a></td>
				</tr>
			</c:forEach>
		</tbody>
	</table>
</div>
