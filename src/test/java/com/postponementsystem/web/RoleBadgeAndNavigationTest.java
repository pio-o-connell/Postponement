package com.postponementsystem.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

import com.postponementsystem.domain.Postponement;
import com.postponementsystem.domain.ProgrammeApplication;

public class RoleBadgeAndNavigationTest {

	private String header() throws Exception {
		return new String(Files.readAllBytes(Paths.get("src/main/webapp/WEB-INF/jsp/templating/header.jsp")))
				.replaceAll("\\s+", " ");
	}

	@Test
	public void exactlyOneRoleBadgeIsChosenByPriority() throws Exception {
		String header = header();
		assertTrue(header.contains(
				"<sec:authorize access=\"hasRole('ROLE_ADMIN')\"><span class=\"role-badge\">Administrator</span>"));
		assertTrue(header.contains("<sec:authorize access=\"hasRole('ROLE_LECTURER') and !hasRole('ROLE_ADMIN')\">"
				+ "<span class=\"role-badge\">Lecturer</span>"));
		assertTrue(header.contains("<sec:authorize access=\"hasRole('ROLE_USER') and !hasRole('ROLE_ADMIN') "
				+ "and !hasRole('ROLE_LECTURER')\"><span class=\"role-badge\">Student</span>"));
		assertEquals(3, header.split("class=\"role-badge\"", -1).length - 1);
	}

	@Test
	public void guestsSeeALogInButton() throws Exception {
		assertTrue(header().contains("<sec:authorize access=\"isAnonymous()\"> "
				+ "<a class=\"button button-secondary\" href=\"<c:url value='/login'/>\">Log in</a>"));
	}

	@Test
	public void navigationFollowsTheSpecifiedOrder() throws Exception {
		String header = header();
		assertInOrder(header, ">Home</a> <a href=\"<c:url value='/student/submit'/>\"",
				"My Postponement Applications", "My Profile");
		assertInOrder(header, "/lecturer/dashboard", "Pending Applications", "Processed Applications");
		assertInOrder(header, ">Postponements</a>", ">Students</a>", ">Lecturers</a>", ">Modules</a>",
				">Programmes</a>", ">Users</a>", ">Assignments</a>");
	}

	private void assertInOrder(String text, String... parts) {
		int position = -1;
		for (String part : parts) {
			int found = text.indexOf(part, position + 1);
			assertTrue("Missing or out of order: " + part, found > position);
			position = found;
		}
	}

	@Test
	public void programmeStatusIsNeverApprovedWhileDecisionsAreOutstanding() {
		ProgrammeApplication application = new ProgrammeApplication();
		application.getModules().add(module(Postponement.APPROVED));
		application.getModules().add(module(Postponement.PENDING));
		assertEquals("In progress", application.getOverallStatus());
		application.getModules().get(1).setApproval(Postponement.APPROVED);
		assertEquals("Approved", application.getOverallStatus());
		application.getModules().get(0).setApproval(Postponement.REJECTED);
		assertEquals("Decided (partly approved)", application.getOverallStatus());
		application.getModules().get(1).setApproval(Postponement.REJECTED);
		assertEquals("Rejected", application.getOverallStatus());
		assertFalse(application.isWithdrawable());
	}

	private Postponement module(String approval) {
		Postponement postponement = new Postponement();
		postponement.setApproval(approval);
		return postponement;
	}
}
