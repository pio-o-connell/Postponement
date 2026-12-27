package com.postponementsystem.security;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.springframework.util.AntPathMatcher;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Verifies the URL authorisation rules of spring-security.xml for the role-separated areas.
 * Navigation links are never the only protection: every route must resolve to a server-side rule.
 */
public class UrlSecurityRulesTest {

	private static final String ADMIN = "hasRole('ROLE_ADMIN')";
	private static final String STUDENT = "hasRole('ROLE_USER')";
	private static final String LECTURER_OR_ADMIN = "hasAnyRole('ROLE_LECTURER','ROLE_ADMIN')";

	private final AntPathMatcher matcher = new AntPathMatcher();

	private String accessFor(String path) throws Exception {
		Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new File("src/main/webapp/WEB-INF/spring-security.xml"));
		NodeList chains = document.getElementsByTagName("security:http");
		List<Element> candidates = new ArrayList<Element>();
		for (int i = 0; i < chains.getLength(); i++) {
			candidates.add((Element) chains.item(i));
		}
		Element chain = null;
		for (Element candidate : candidates) {
			String pattern = candidate.getAttribute("pattern");
			if (!pattern.isEmpty() && matcher.match(pattern, path)) {
				chain = candidate;
				break;
			}
		}
		if (chain == null) {
			for (Element candidate : candidates) {
				if (candidate.getAttribute("pattern").isEmpty()) {
					chain = candidate;
				}
			}
		}
		NodeList rules = chain.getElementsByTagName("security:intercept-url");
		for (int i = 0; i < rules.getLength(); i++) {
			Element rule = (Element) rules.item(i);
			if (matcher.match(rule.getAttribute("pattern"), path)) {
				return rule.getAttribute("access");
			}
		}
		return "none";
	}

	@Test
	public void assignmentsUsersAndRecordManagementAreAdministratorOnly() throws Exception {
		for (String path : new String[] { "/admin/dashboard", "/admin/assignments",
				"/admin/assignments/module/assign", "/admin/assignments/programme/remove", "/admin/users",
				"/admin/users/create", "/admin/users/delete/id/3", "/admin/postponement/listall",
				"/admin/postponement/create", "/admin/postponement/correct/id/1", "/admin/postponement/reassign/id/1",
				"/admin/postponement/delete/id/1", "/admin/postponement/restore/id/1", "/admin/postponement/detail/id/1",
				"/admin/postponement/group/2", "/admin/student/update", "/admin/student/display/id/R1",
				"/admin/student/display/id/R1/registrations", "/admin/student/display/id/R1/registrations/edit",
				"/admin/student/display/id/R1/registrations/view", "/admin/student/registration-options",
				"/admin/lecturer/update",
				"/admin/module/update", "/admin/programme/update", "/admin/student/delete/id/R1" }) {
			assertEquals(path, ADMIN, accessFor(path));
		}
	}

	@Test
	public void studentPortalIsStudentOnly() throws Exception {
		for (String path : new String[] { "/student/dashboard", "/student/submit", "/student/applications",
				"/student/applications/id/4", "/student/applications/group/2",
				"/student/applications/withdraw/id/4", "/student/profile" }) {
			assertEquals(path, STUDENT, accessFor(path));
		}
		for (String path : new String[] { "/admin/postponement/addModulePostponementPage1",
				"/admin/postponement/addModulePostponementPage2", "/admin/postponement/addProgrammePostponementPage1",
				"/admin/postponement/addProgrammePostponementPage2" }) {
			assertEquals(path, STUDENT, accessFor(path));
		}
	}

	@Test
	public void lecturerAreaAndDecisionsAreForLecturersAndAdministrators() throws Exception {
		for (String path : new String[] { "/lecturer/dashboard", "/lecturer/pending", "/lecturer/processed",
				"/lecturer/profile", "/lecturer/applications/group/2", "/admin/postponement/modify/id/1",
				"/admin/postponement/modify/id/1/decision" }) {
			assertEquals(path, LECTURER_OR_ADMIN, accessFor(path));
		}
	}

	@Test
	public void unknownRoutesAreDenied() throws Exception {
		assertEquals("denyAll", accessFor("/anything/else"));
		assertEquals("denyAll", accessFor("/assignments"));
		assertEquals("denyAll", accessFor("/webhooks/stripe"));
	}
}
