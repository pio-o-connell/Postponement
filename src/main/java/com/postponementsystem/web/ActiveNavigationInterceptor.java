package com.postponementsystem.web;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Publishes the navigation item that matches the requested page as the
 * {@value #ATTRIBUTE} request attribute, which the shared header uses to mark
 * the active link. Matching is by exact path or whole path segment, never by
 * substring, and pages without a navigation item publish no key.
 */
public class ActiveNavigationInterceptor implements HandlerInterceptor {

	public static final String ATTRIBUTE = "activeNav";

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String key = resolve(pathWithinApplication(request));
		if (key == null) {
			request.removeAttribute(ATTRIBUTE);
		} else {
			request.setAttribute(ATTRIBUTE, key);
		}
		return true;
	}

	static String pathWithinApplication(HttpServletRequest request) {
		String path = request.getRequestURI();
		String context = request.getContextPath();
		if (context != null && !context.isEmpty() && path.startsWith(context)) {
			path = path.substring(context.length());
		}
		int parameters = path.indexOf(';');
		if (parameters >= 0) {
			path = path.substring(0, parameters);
		}
		return path;
	}

	public static String resolve(String path) {
		if (path == null) {
			return null;
		}
		String p = path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
		switch (p) {
		case "":
		case "/":
		case "/home":
			return "home";
		case "/student/dashboard":
			return "student-dashboard";
		case "/student/submit":
		case "/admin/postponement/addModulePostponementPage1":
		case "/admin/postponement/addModulePostponementPage2":
		case "/admin/postponement/addProgrammePostponementPage1":
		case "/admin/postponement/addProgrammePostponementPage2":
			return "student-submit";
		case "/student/profile":
			return "student-profile";
		case "/lecturer/dashboard":
			return "lecturer-dashboard";
		case "/lecturer/pending":
			return "lecturer-pending";
		case "/lecturer/processed":
			return "lecturer-processed";
		case "/lecturer/profile":
			return "lecturer-profile";
		case "/admin/dashboard":
			return "admin-dashboard";
		default:
			break;
		}
		if (inSection(p, "/student/applications")) {
			return "student-applications";
		}
		if (inSection(p, "/lecturer/applications")) {
			return "lecturer-pending";
		}
		if (inSection(p, "/admin/users")) {
			return "admin-users";
		}
		if (inSection(p, "/admin/assignments")) {
			return "admin-assignments";
		}
		if (inSection(p, "/admin/academic")) {
			return "admin-academic";
		}
		if (inSection(p, "/lecturer/offerings")) {
			return "lecturer-offerings";
		}
		if (inSection(p, "/student/registrations")) {
			return "student-registrations";
		}
		if (inSection(p, "/admin/student")) {
			return "admin-students";
		}
		if (inSection(p, "/admin/lecturer")) {
			return "admin-lecturers";
		}
		if (inSection(p, "/admin/module")) {
			return "admin-modules";
		}
		if (inSection(p, "/admin/programme")) {
			return "admin-programmes";
		}
		if (inSection(p, "/admin/postponement")) {
			return "admin-postponements";
		}
		return null;
	}

	private static boolean inSection(String path, String section) {
		return path.equals(section) || path.startsWith(section + "/");
	}
}
