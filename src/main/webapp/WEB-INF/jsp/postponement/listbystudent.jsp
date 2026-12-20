<%@ include file="/WEB-INF/jsp/include.jsp"%>




<script type="text/javascript">
document.addEventListener("DOMContentLoaded", function() {
	var button = document.getElementById("search");
	if (!button) { return; }
	button.addEventListener("click", function() {
		var studentId = document.getElementById("studentId").value;
		var url = "/admin/postponement/advancedlist/studentId/" + studentId;
		location.href = "<%= request.getContextPath() %>" + url;
	});
});
</script>



<form action="" method="GET">
	Please Enter Student Id: <input type="text" id="studentId"
		name="studentId" maxlength="10"> <br /> <input data-theme="b"
		class="ui-btn ui-corner-all ui-shadow ui-btn-inline ui-btn-b"
		type="button" data-icon="check" value="Search" id="search" />
</form>

