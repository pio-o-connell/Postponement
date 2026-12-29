<%@ include file="/WEB-INF/jsp/include.jsp"%>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<h2>Programme postponement application</h2>
<p>Student: <strong><c:out value="${studentFirstName} ${studentLastName}"/></strong> (<c:out value="${studentId}"/>)</p>

<c:choose>
	<c:when test="${empty studentProgramme or empty moduleList}">
		<c:if test="${not programmeRegistrationNotice}">
			<div class="notice notice-warning">No programme registration with modules was found for your account.</div>
		</c:if>
	</c:when>
	<c:otherwise>
		<div class="panel">
			<p>Your programme: <strong><c:out value="${studentProgramme}"/></strong></p>
			<p>A programme postponement covers all of the modules you are registered for. They will be submitted together as one application,
				and each module is reviewed by its own lecturer:</p>
			<ul>
				<c:forEach var="module" items="${moduleList}"><li><c:out value="${module.moduleName}"/> (<c:out value="${module.moduleCode}"/>), CRN <c:out value="${module.crn}"/>, <c:out value="${module.academicYear}"/> Semester <c:out value="${module.semesterNumber}"/>, <c:out value="${module.lecturerName}"/></li></c:forEach>
			</ul>
		</div>

		<form:form method="POST" enctype="multipart/form-data" data-ajax="false" data-review-dialog="reviewSubmission"
			action="${ctx}/admin/postponement/addProgrammePostponementPage2" modelAttribute="postponement" cssClass="stacked-form">
			<form:errors path="*" cssClass="errorblock" element="div" />
			<form:hidden path="studentId" value="${studentId}" />
			<input type="hidden" name="paymentChoice" value="" disabled data-payment-choice>

			<div class="form-field">
				<label for="reason">Reason for postponement</label>
				<form:textarea path="reason" id="reason" required="required" maxlength="1000" rows="5"/>
			</div>

			<div class="form-field">
				<label for="file">Supporting documentation: completed official postponement form (PDF, up to 5 MB)</label>
				<input type="file" id="file" name="file" accept="application/pdf,.pdf" required>
			</div>

			<div>
				<button type="submit" class="button" data-review-continue>Continue</button>
				<a class="button button-secondary" href="${ctx}/student/submit">Cancel</a>
			</div>
			<div data-payment-fallback hidden>
				<p>Choose how to pay. Lecturer review begins after payment is confirmed.</p>
				<button type="submit" name="paymentChoice" value="PAY_NOW" class="button">Pay &euro;100 now</button>
				<button type="submit" name="paymentChoice" value="PAY_LATER" class="button button-secondary">Skip payment and pay later</button>
			</div>
			<noscript><style>[data-payment-fallback] { display: block !important; } [data-review-continue] { display: none; }</style></noscript>
		</form:form>

		<dialog id="reviewSubmission" class="modal" aria-labelledby="reviewSubmissionTitle">
			<div class="modal-head"><h2 id="reviewSubmissionTitle">Review your application</h2></div>
			<div class="modal-body">
				<p>Please check the details below. Lecturers can review the application after payment is confirmed.</p>
				<p>If you pay later, use Pay Now in My Applications.</p>
				<dl class="detail-list">
					<dt>Student</dt><dd><c:out value="${studentFirstName} ${studentLastName}"/> (<c:out value="${studentId}"/>)</dd>
					<dt>Postponement type</dt><dd>Programme postponement</dd>
					<dt>Fee</dt><dd>&euro;100.00</dd>
					<dt>Programme</dt><dd><c:out value="${studentProgramme}"/></dd>
					<dt>Modules</dt><dd><c:forEach var="module" items="${moduleList}" varStatus="loop"><c:out value="${module.moduleName}"/> (<c:out value="${module.moduleCode}"/>), CRN <c:out value="${module.crn}"/><c:if test="${not loop.last}">; </c:if></c:forEach></dd>
					<dt>Reason</dt><dd data-review-from="reason" class="preserve-lines"></dd>
					<dt>Document</dt><dd data-review-from="file"></dd>
				</dl>
			</div>
			<div class="modal-actions">
				<button type="button" class="button button-secondary" data-close-dialog>Go back and edit</button>
				<button type="button" class="button" data-confirm-submit="PAY_NOW">Pay &euro;100 now</button>
				<button type="button" class="button button-secondary" data-confirm-submit="PAY_LATER">Skip payment and pay later</button>
			</div>
		</dialog>
	</c:otherwise>
</c:choose>
