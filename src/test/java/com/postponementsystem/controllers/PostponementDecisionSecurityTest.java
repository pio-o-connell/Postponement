package com.postponementsystem.controllers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import javax.sql.DataSource;

import jakarta.servlet.jsp.tagext.Tag;

import org.junit.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockPageContext;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.taglibs.authz.JspAuthorizeTag;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.servlet.support.RequestDataValueProcessor;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.XmlWebApplicationContext;

import com.postponementsystem.security.MigratingDaoAuthenticationProvider;

public class PostponementDecisionSecurityTest {

	@Test
	public void jspAuthorizationTagsEvaluateAuthenticationAndRoles() throws Exception {
		MockServletContext servletContext = new MockServletContext();
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setServletContext(servletContext);
		context.setConfigLocations(new String[] { "classpath:test-repository-context.xml",
				"file:src/main/webapp/WEB-INF/spring-security.xml" });
		context.refresh();
		servletContext.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
		try {
			Authentication anonymous = new AnonymousAuthenticationToken("test", "anonymous",
					AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
			Authentication student = new UsernamePasswordAuthenticationToken("student", "unused",
					AuthorityUtils.createAuthorityList("ROLE_USER"));
			Authentication lecturer = new UsernamePasswordAuthenticationToken("lecturer", "unused",
					AuthorityUtils.createAuthorityList("ROLE_LECTURER"));
			Authentication admin = new UsernamePasswordAuthenticationToken("admin", "unused",
					AuthorityUtils.createAuthorityList("ROLE_ADMIN"));

			assertJspAccess(servletContext, anonymous, "isAnonymous()", true);
			assertJspAccess(servletContext, anonymous, "isAuthenticated()", false);
			assertJspAccess(servletContext, student, "isAnonymous()", false);
			assertJspAccess(servletContext, student, "isAuthenticated()", true);
			assertJspAccess(servletContext, student, "hasRole('ROLE_USER')", true);
			assertJspAccess(servletContext, student, "hasRole('ROLE_ADMIN')", false);
			assertJspAccess(servletContext, lecturer, "hasRole('ROLE_LECTURER')", true);
			assertJspAccess(servletContext, lecturer, "hasRole('ROLE_ADMIN')", false);
			assertJspAccess(servletContext, admin, "hasRole('ROLE_ADMIN')", true);
			assertJspAccess(servletContext, admin, "hasRole('ROLE_USER')", false);
		} finally {
			context.close();
			SecurityContextHolder.clearContext();
		}
	}

	private void assertJspAccess(MockServletContext servletContext, Authentication authentication,
			String expression, boolean allowed) throws Exception {
		SecurityContextHolder.getContext().setAuthentication(authentication);
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		JspAuthorizeTag tag = new JspAuthorizeTag();
		tag.setPageContext(new MockPageContext(servletContext, request, response));
		tag.setAccess(expression);
		assertEquals(expression + " for " + authentication.getName(),
				allowed ? Tag.EVAL_BODY_INCLUDE : Tag.SKIP_BODY, tag.doStartTag());
		tag.doEndTag();
	}

	@Test
	public void loginAuthenticatesL001ForTheDecisionChain() throws Exception {
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setServletContext(new MockServletContext());
		context.setConfigLocations(new String[] { "classpath:test-repository-context.xml",
				"file:src/main/webapp/WEB-INF/spring-security.xml" });
		context.refresh();
		try {
			JdbcTemplate jdbc = new JdbcTemplate(context.getBean(DataSource.class));
			jdbc.update("insert into users (USER_ID, USERNAME, PASSWORD, ENABLED) values (?, ?, ?, ?)",
					1, "L001", "test-password", true);
			jdbc.update("insert into user_roles (USER_ROLE_ID, USER_ID, AUTHORITY) values (?, ?, ?)",
					1, 1, "ROLE_LECTURER");
			FilterChainProxy filter = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
			MockHttpServletRequest loginPage = new MockHttpServletRequest("GET", "/login");
			loginPage.setServletPath("/login");
			filter.doFilter(loginPage, new MockHttpServletResponse(), new MockFilterChain());
			CsrfToken loginToken = (CsrfToken) loginPage.getAttribute(CsrfToken.class.getName());
			assertNotNull(loginToken);
			String loginTokenValue = loginToken.getToken();
			MockHttpSession loginSession = (MockHttpSession) loginPage.getSession(true);
			String originalSessionId = loginSession.getId();
			MockHttpServletRequest login = new MockHttpServletRequest("POST", "/j_spring_security_check");
			login.setServletPath("/j_spring_security_check");
			login.setSession(loginSession);
			login.setRequestedSessionId(originalSessionId);
			login.setRequestedSessionIdValid(true);
			login.addParameter("j_username", "L001");
			login.addParameter("j_password", "test-password");
			login.addParameter(loginToken.getParameterName(), loginTokenValue);
			MockHttpServletResponse loginResponse = new MockHttpServletResponse();
			filter.doFilter(login, loginResponse, new MockFilterChain());
			assertEquals("Login response: " + loginResponse.getContentAsString(), 302, loginResponse.getStatus());
			assertEquals("/lecturer/dashboard", loginResponse.getRedirectedUrl());
			MockHttpSession session = (MockHttpSession) login.getSession(false);
			assertNotNull(session);
			assertTrue(!originalSessionId.equals(session.getId()));
			SecurityContext authenticated = (SecurityContext) session.getAttribute(
					HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
			assertNotNull(authenticated);
			assertEquals("L001", authenticated.getAuthentication().getName());
			assertTrue(authenticated.getAuthentication().getAuthorities().contains(
					AuthorityUtils.createAuthorityList("ROLE_LECTURER").get(0)));
			String upgradedPassword = jdbc.queryForObject(
					"select password from users where username=?", String.class, "L001");
			assertTrue(new BCryptPasswordEncoder().matches("test-password", upgradedPassword));
			MigratingDaoAuthenticationProvider provider = context.getBean(MigratingDaoAuthenticationProvider.class);
			assertTrue(provider.authenticate(
					UsernamePasswordAuthenticationToken.unauthenticated("L001", "test-password")).isAuthenticated());
			try {
				provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("L001", "wrong-password"));
				fail("Expected incorrect BCrypt password to be rejected");
			} catch (BadCredentialsException expected) {
			}

			MockHttpServletRequest get = request("GET", "/admin/postponement/modify/id/1", session);
			MockHttpServletResponse response = new MockHttpServletResponse();
			filter.doFilter(get, response, new MockFilterChain());
			assertEquals(200, response.getStatus());

			MockHttpServletRequest logoutPage = request("GET", "/lecturer/dashboard", session);
			filter.doFilter(logoutPage, new MockHttpServletResponse(), new MockFilterChain());
			CsrfToken logoutToken = (CsrfToken) logoutPage.getAttribute(CsrfToken.class.getName());
			assertNotNull(logoutToken);
			String logoutTokenValue = logoutToken.getToken();
			MockHttpServletResponse logoutDenied = new MockHttpServletResponse();
			filter.doFilter(request("POST", "/j_spring_security_logout", session), logoutDenied,
					new MockFilterChain());
			assertEquals(403, logoutDenied.getStatus());

			MockHttpServletRequest logout = request("POST", "/j_spring_security_logout", session);
			logout.addParameter(logoutToken.getParameterName(), logoutTokenValue);
			MockHttpServletResponse logoutResponse = new MockHttpServletResponse();
			filter.doFilter(logout, logoutResponse, new MockFilterChain());
			assertEquals("/login?logout", logoutResponse.getRedirectedUrl());
			assertTrue(session.isInvalid());
			MockHttpServletResponse afterLogout = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/lecturer/dashboard", null), afterLogout, new MockFilterChain());
			assertEquals(302, afterLogout.getStatus());
		} finally {
			context.close();
			SecurityContextHolder.clearContext();
		}
	}

	@Test
	public void decisionPostRequiresCsrfToken() throws Exception {
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setServletContext(new MockServletContext());
		context.setConfigLocations(new String[] { "classpath:test-repository-context.xml",
				"file:src/main/webapp/WEB-INF/spring-security.xml" });
		context.refresh();
		try {
			FilterChainProxy filter = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
			MockHttpSession session = new MockHttpSession();
			SecurityContext security = SecurityContextHolder.createEmptyContext();
			security.setAuthentication(new UsernamePasswordAuthenticationToken("L001", "unused",
					AuthorityUtils.createAuthorityList("ROLE_LECTURER")));
			session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, security);

			MockHttpServletRequest get = request("GET", "/admin/postponement/modify/id/1", session);
			MockHttpServletResponse getResponse = new MockHttpServletResponse();
			filter.doFilter(get, getResponse, new MockFilterChain());
			assertEquals(200, getResponse.getStatus());
			CsrfToken token = (CsrfToken) get.getAttribute(CsrfToken.class.getName());
			assertNotNull(token);
			RequestDataValueProcessor processor = context.getBean("requestDataValueProcessor",
					RequestDataValueProcessor.class);
			assertEquals(token.getToken(), processor.getExtraHiddenFields(get).get(token.getParameterName()));

			MockHttpServletRequest noToken = request("POST", "/admin/postponement/modify/id/1/decision", session);
			MockHttpServletResponse denied = new MockHttpServletResponse();
			filter.doFilter(noToken, denied, new MockFilterChain());
			assertEquals(403, denied.getStatus());

			MockHttpServletRequest invalidToken = request("POST", "/admin/postponement/modify/id/1/decision", session);
			invalidToken.addParameter(token.getParameterName(), "invalid-token");
			MockHttpServletResponse invalidDenied = new MockHttpServletResponse();
			filter.doFilter(invalidToken, invalidDenied, new MockFilterChain());
			assertEquals(403, invalidDenied.getStatus());

			MockHttpServletRequest withToken = request("POST", "/admin/postponement/modify/id/1/decision", session);
			withToken.addParameter(token.getParameterName(), token.getToken());
			MockHttpServletResponse accepted = new MockHttpServletResponse();
			filter.doFilter(withToken, accepted, new MockFilterChain());
			assertEquals(200, accepted.getStatus());
		} finally {
			context.close();
			SecurityContextHolder.clearContext();
		}
	}

	@Test
	public void roleRulesRejectStudentsFromLecturerAndAdministratorRoutes() throws Exception {
		XmlWebApplicationContext context = new XmlWebApplicationContext();
		context.setServletContext(new MockServletContext());
		context.setConfigLocations(new String[] { "classpath:test-repository-context.xml",
				"file:src/main/webapp/WEB-INF/spring-security.xml" });
		context.refresh();
		try {
			FilterChainProxy filter = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
			MockHttpSession studentSession = session("R0004444", "ROLE_USER");

			MockHttpServletResponse lecturerDenied = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/lecturer/dashboard", studentSession), lecturerDenied,
					new MockFilterChain());
			assertEquals(403, lecturerDenied.getStatus());

			MockHttpServletResponse adminDenied = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/admin/student/listall", studentSession), adminDenied,
					new MockFilterChain());
			assertEquals(403, adminDenied.getStatus());

			MockHttpServletResponse studentAllowed = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/student/dashboard", studentSession), studentAllowed,
					new MockFilterChain());
			assertEquals(200, studentAllowed.getStatus());

			MockHttpSession lecturerSession = session("L001", "ROLE_LECTURER");
			MockHttpServletResponse lecturerCrudDenied = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/admin/student/listall", lecturerSession), lecturerCrudDenied,
					new MockFilterChain());
			assertEquals(403, lecturerCrudDenied.getStatus());

			MockHttpSession administratorSession = session("A0000001", "ROLE_ADMIN");
			MockHttpServletResponse administratorAllowed = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/admin/student/listall", administratorSession), administratorAllowed,
					new MockFilterChain());
			assertEquals(200, administratorAllowed.getStatus());

			MockHttpServletResponse unmatchedDenied = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/unmapped-route", administratorSession), unmatchedDenied,
					new MockFilterChain());
			assertEquals(403, unmatchedDenied.getStatus());

			MockHttpServletResponse anonymousDenied = new MockHttpServletResponse();
			filter.doFilter(request("GET", "/admin/student/listall", null), anonymousDenied,
					new MockFilterChain());
			assertEquals(302, anonymousDenied.getStatus());
		} finally {
			context.close();
			SecurityContextHolder.clearContext();
		}
	}

	private MockHttpServletRequest request(String method, String path, MockHttpSession session) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, path);
		request.setServletPath(path);
		request.setSession(session);
		return request;
	}

	private MockHttpSession session(String username, String role) {
		MockHttpSession session = new MockHttpSession();
		SecurityContext security = SecurityContextHolder.createEmptyContext();
		security.setAuthentication(new UsernamePasswordAuthenticationToken(username, "unused",
				AuthorityUtils.createAuthorityList(role)));
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, security);
		return session;
	}
}
