<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>Payment details</h2>
<div class="panel">
	<dl class="detail-list">
		<dt>Payment reference</dt><dd><c:out value="${payment.paymentId}"/></dd>
		<dt>Application reference</dt><dd><c:out value="${payment.applicationType}"/>-<c:out value="${payment.applicationId}"/></dd>
		<dt>Student</dt><dd><c:out value="${payment.studentId}"/></dd>
		<dt>Original amount</dt><dd>&euro;<fmt:formatNumber value="${payment.amountMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></dd>
		<dt>Currency</dt><dd><c:out value="${payment.currency}"/></dd>
		<dt>Payment status</dt><dd><c:out value="${payment.paymentStatus}"/></dd>
		<sec:authorize access="hasRole('ROLE_ADMIN')">
			<dt>Lecturer notification</dt><dd><c:out value="${payment.lecturerNotificationStatus}"/></dd>
		</sec:authorize>
		<dt>Stripe payment intent</dt><dd><c:out value="${empty payment.stripePaymentIntentId ? 'Not recorded' : payment.stripePaymentIntentId}"/></dd>
		<dt>Successful payment date</dt><dd><c:choose><c:when test="${not empty payment.paidAt}"><fmt:formatDate value="${payment.paidAt}" pattern="dd MMM yyyy HH:mm"/></c:when><c:otherwise>Not confirmed</c:otherwise></c:choose></dd>
	</dl>
</div>

<sec:authorize access="hasRole('ROLE_ADMIN')">
	<c:if test="${payment.lecturerNotificationStatus eq 'CLAIMED'}">
		<div class="panel">
			<h3>Resolve claimed lecturer notification</h3>
			<p>First stop the worker and check delivery to every lecturer. This action records your finding and does not send email.</p>
			<form method="post" action="${ctx}/admin/payments/${payment.paymentId}/notification/resolve">
				<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
				<label>Delivery result
					<select name="resolution" required>
						<option value="">Choose a result</option>
						<option value="SENT">All delivered</option>
						<option value="FAILED">Not all delivered; manual follow-up required</option>
					</select>
				</label>
				<label><input type="checkbox" name="checkedDelivery" value="true" required> The worker has stopped and I checked delivery.</label>
				<button type="submit" class="button">Record notification result</button>
			</form>
		</div>
	</c:if>
</sec:authorize>

<div class="panel">
	<h3>Payment attempts</h3>
	<table>
		<thead><tr><th>Attempt</th><th>Stripe session</th><th>Status</th><th>Created</th><sec:authorize access="hasRole('ROLE_ADMIN')"><th>Reconciliation</th></sec:authorize></tr></thead>
		<tbody>
			<c:forEach var="attempt" items="${attempts}">
				<tr><td><c:out value="${attempt.attemptId}"/></td><td><c:out value="${attempt.stripeSessionId}"/></td><td><c:out value="${attempt.attemptStatus}"/></td><td><fmt:formatDate value="${attempt.createdAt}" pattern="dd MMM yyyy HH:mm"/></td>
					<sec:authorize access="hasRole('ROLE_ADMIN')"><td>
						<c:if test="${not empty attempt.stripeSessionId}">
							<form method="post" action="${ctx}/admin/payments/${payment.paymentId}/attempts/${attempt.attemptId}/reconcile">
								<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
								<button type="submit" class="button">Check Stripe status</button>
							</form>
						</c:if>
					</td></sec:authorize>
				</tr>
			</c:forEach>
		</tbody>
	</table>
</div>

<div class="panel">
	<h3>Refund history</h3>
	<table>
		<thead><tr><th>Refund</th><th>Amount</th><th>Status</th><th>Reason</th><th>Reference</th><sec:authorize access="hasRole('ROLE_ADMIN')"><th>Reconciliation</th></sec:authorize></tr></thead>
		<tbody>
			<c:forEach var="refund" items="${refunds}">
				<tr>
					<td><c:out value="${refund.refundId}"/></td><td>&euro;<fmt:formatNumber value="${refund.amountMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/></td>
					<td><c:out value="${refund.refundStatus}"/></td><td><c:out value="${refund.refundReason}"/></td><td><c:out value="${empty refund.stripeRefundId ? 'Not recorded' : refund.stripeRefundId}"/></td>
					<sec:authorize access="hasRole('ROLE_ADMIN')">
						<td>
							<form method="post" action="${ctx}/admin/payments/${payment.paymentId}/refunds/${refund.refundId}/reconcile">
								<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
								<c:if test="${empty refund.stripeRefundId}">
									<label>Stripe refund ID <input type="text" name="stripeRefundId" required maxlength="255"></label>
								</c:if>
								<button type="submit" class="button">Check Stripe status</button>
							</form>
						</td>
					</sec:authorize>
				</tr>
			</c:forEach>
		</tbody>
	</table>
</div>

<sec:authorize access="hasRole('ROLE_ADMIN')">
	<div class="panel">
		<h3>Issue refund</h3>
		<c:if test="${payment.succeeded}">
			<form method="post" action="${ctx}/admin/payments/${payment.paymentId}/refund">
				<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
				<label><input type="radio" name="refundType" value="FULL" checked> Full refund (&euro;<fmt:formatNumber value="${payment.amountMinor / 100}" minFractionDigits="2" maxFractionDigits="2"/>)</label>
				<label><input type="radio" name="refundType" value="PARTIAL"> Partial refund</label>
				<label>Amount in cents <input type="number" name="amountMinor" min="1" max="${payment.amountMinor}"></label>
				<label>Reason <textarea name="reason" required maxlength="500"></textarea></label>
				<button type="submit" class="button button-danger">Issue refund</button>
			</form>
		</c:if>
	</div>
</sec:authorize>
