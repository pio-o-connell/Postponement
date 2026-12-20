package com.postponementsystem.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class ActiveNavigationInterceptorTest {

	private String activeFor(String contextPath, String uri) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
		request.setContextPath(contextPath);
		new ActiveNavigationInterceptor().preHandle(request, new MockHttpServletResponse(), null);
		return (String) request.getAttribute(ActiveNavigationInterceptor.ATTRIBUTE);
	}

	@Test
	public void studentPages() throws Exception {
		assertEquals("student-dashboard", activeFor("/app", "/app/student/dashboard"));
		assertEquals("student-applications", activeFor("/app", "/app/student/applications"));
		assertEquals("student-applications", activeFor("/app", "/app/student/applications/group/3"));
		assertEquals("student-submit", activeFor("/app", "/app/student/submit"));
		assertEquals("student-submit", activeFor("/app", "/app/admin/postponement/addModulePostponementPage1"));
		assertEquals("student-submit", activeFor("/app", "/app/admin/postponement/addModulePostponementPage2"));
		assertEquals("student-submit", activeFor("/app", "/app/admin/postponement/addProgrammePostponementPage1"));
		assertEquals("student-profile", activeFor("/app", "/app/student/profile"));
	}

	@Test
	public void lecturerPages() throws Exception {
		assertEquals("lecturer-dashboard", activeFor("", "/lecturer/dashboard"));
		assertEquals("lecturer-pending", activeFor("", "/lecturer/pending"));
		assertEquals("lecturer-pending", activeFor("", "/lecturer/applications/group/2"));
		assertEquals("lecturer-processed", activeFor("", "/lecturer/processed"));
		assertEquals("lecturer-profile", activeFor("", "/lecturer/profile"));
	}

	@Test
	public void administratorPagesIncludingSubPages() throws Exception {
		assertEquals("admin-dashboard", activeFor("/app", "/app/admin/dashboard"));
		assertEquals("admin-users", activeFor("/app", "/app/admin/users"));
		assertEquals("admin-assignments", activeFor("/app", "/app/admin/assignments"));
		assertEquals("admin-students", activeFor("/app", "/app/admin/student/listall"));
		assertEquals("admin-students", activeFor("/app", "/app/admin/student/display/id/5"));
		assertEquals("admin-lecturers", activeFor("/app", "/app/admin/lecturer/addNew"));
		assertEquals("admin-modules", activeFor("/app", "/app/admin/module/listall"));
		assertEquals("admin-programmes", activeFor("/app", "/app/admin/programme/ofStudent"));
		assertEquals("admin-postponements", activeFor("/app", "/app/admin/postponement/listall"));
		assertEquals("admin-postponements", activeFor("/app", "/app/admin/postponement/modify/id/3"));
	}

	@Test
	public void homeAndSessionIdSuffix() throws Exception {
		assertEquals("home", activeFor("/app", "/app/home"));
		assertEquals("home", activeFor("/app", "/app/"));
		assertEquals("student-dashboard", activeFor("/app", "/app/student/dashboard;jsessionid=ABC"));
	}

	@Test
	public void unrelatedOrOverlappingPathsActivateNothing() throws Exception {
		assertNull(activeFor("/app", "/app/login"));
		assertNull(activeFor("/app", "/app/admin/students"));
		assertNull(activeFor("/app", "/app/admin/modulesearch"));
		assertNull(activeFor("/app", "/app/student/dashboard/extra"));
		assertNull(activeFor("/app", "/app/home/downloadForm"));
	}

	@Test
	public void staleKeyIsClearedForPagesWithoutNavigationItem() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login");
		request.setAttribute(ActiveNavigationInterceptor.ATTRIBUTE, "home");
		new ActiveNavigationInterceptor().preHandle(request, new MockHttpServletResponse(), null);
		assertNull(request.getAttribute(ActiveNavigationInterceptor.ATTRIBUTE));
	}

	@Test
	public void headerMarksActiveLinkAccessibly() throws Exception {
		String header = new String(Files.readAllBytes(
				Paths.get("src/main/webapp/WEB-INF/jsp/templating/header.jsp")));
		for (String key : new String[] { "home", "student-dashboard", "student-applications", "student-submit",
				"student-profile", "lecturer-dashboard", "lecturer-pending", "lecturer-processed",
				"lecturer-profile", "admin-dashboard", "admin-students", "admin-lecturers", "admin-modules",
				"admin-programmes", "admin-postponements", "admin-users", "admin-assignments" }) {
			assertTrue("Missing nav key " + key, header.contains("activeNav eq '" + key + "' ? 'class=\"active\" aria-current=\"page\"'"));
		}
	}
}
