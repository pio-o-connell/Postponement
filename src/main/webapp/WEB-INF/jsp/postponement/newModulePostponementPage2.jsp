<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>Module postponement application</h2>
<p>Student: <strong><c:out value="${studentFirstName} ${studentLastName}"/></strong> (<c:out value="${studentId}"/>)</p>

<c:choose>
	<c:when test="${empty moduleList}">
		<div class="notice notice-warning">You are not registered for any modules, so there is nothing to postpone.</div>
	</c:when>
	<c:otherwise>
		<form:form method="POST" enctype="multipart/form-data" data-ajax="false" data-review-dialog="reviewSubmission"
			action="${ctx}/admin/postponement/addModulePostponementPage2" modelAttribute="postponement" cssClass="stacked-form">
			<form:errors path="*" cssClass="errorblock" element="div" />
			<form:hidden path="studentId" value="${studentId}" />
			<input type="hidden" name="paymentChoice" value="" disabled data-payment-choice>

			<div class="form-field">
				<label for="crn">Module to postpone</label>
				<select id="crn" name="crn" required>
					<option value="">Select a module</option>
					<c:forEach var="module" items="${moduleList}">
						<option value="${module.crn}" ${postponement.crn eq module.crn ? 'selected' : ''}><c:out value="${module.moduleName}"/> (<c:out value="${module.moduleCode}"/>), CRN <c:out value="${module.crn}"/> &ndash; <c:out value="${module.programmeName}"/> (<c:out value="${module.programmeCode}"/>) Year <c:out value="${module.yearNumber}"/>, <c:out value="${module.academicYear}"/> Semester <c:out value="${module.semesterNumber}"/>, <c:out value="${module.lecturerName}"/></option>
					</c:forEach>
				</select>
			</div>

			<div class="form-field">
				<label for="reason">Reason for postponement</label>
				<form:textarea path="reason" id="reason" required="required" maxlength="1000" rows="5"/>
			</div>

			<div class="form-field">
				<label for="file">Supporting documentation: completed official postponement form (PDF, up to 5 MB)</label>
				<input type="file" id="file" name="file" accept="application/pdf,.pdf" required>
			</div>

			<p class="hint">Your programme and the lecturer who will review the application are assigned automatically.</p>
			<div>
				<button type="submit" class="button" data-review-continue>Continue</button>
				<a class="button button-secondary" href="${ctx}/student/submit">Cancel</a>
			</div>
			<div data-payment-fallback hidden>
				<p>Choose how to pay. Lecturer review begins after payment is confirmed.</p>
				<button type="submit" name="paymentChoice" value="PAY_NOW" class="button">Pay &euro;50 now</button>
				<button type="submit" name="paymentChoice" value="PAY_LATER" class="button button-secondary">Skip payment and pay later</button>
			</div>
			<noscript><style>[data-payment-fallback] { display: block !important; } [data-review-continue] { display: none; }</style></noscript>
		</form:form>

		<dialog id="reviewSubmission" class="modal" aria-labelledby="reviewSubmissionTitle">
			<div class="modal-head"><h2 id="reviewSubmissionTitle">Review your application</h2></div>
			<div class="modal-body">
				<p>Please check the details below. The lecturer can review your application after payment is confirmed.</p>
				<p>If you pay later, use Pay Now in My Applications.</p>
				<dl class="detail-list">
					<dt>Student</dt><dd><c:out value="${studentFirstName} ${studentLastName}"/> (<c:out value="${studentId}"/>)</dd>
					<dt>Postponement type</dt><dd>Module postponement</dd>
					<dt>Fee</dt><dd>&euro;50.00</dd>
					<dt>Module</dt><dd data-review-from="crn"></dd>
					<dt>Reason</dt><dd data-review-from="reason" class="preserve-lines"></dd>
					<dt>Document</dt><dd data-review-from="file"></dd>
				</dl>
			</div>
			<div class="modal-actions">
				<button type="button" class="button button-secondary" data-close-dialog>Go back and edit</button>
				<button type="button" class="button" data-confirm-submit="PAY_NOW">Pay &euro;50 now</button>
				<button type="button" class="button button-secondary" data-confirm-submit="PAY_LATER">Skip payment and pay later</button>
			</div>
		</dialog>
	</c:otherwise>
</c:choose>
