package com.postponementsystem.controllers;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.StudentService;
import com.postponementsystem.service.UserAccountService;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.domain.UserAccount;

/** Administrator-only management of user accounts and role assignments. */
@Controller
@RequestMapping("/admin/users")
public class UserAccountController {

	@Autowired
	UserAccountService userAccountService;
	@Autowired
	StudentService studentService;
	@Autowired
	LecturerService lecturerService;

	@RequestMapping(method = RequestMethod.GET)
	public String list(ModelMap model,
			@RequestParam(value = "search", required = false, defaultValue = "") String search,
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "size", required = false, defaultValue = "10") int size) {
		PagedResult<UserAccount> userPage = userAccountService.listUsers(search, page, size);
		model.addAttribute("userPage", userPage);
		model.addAttribute("users", userPage.getContent());
		model.addAttribute("search", search);
		model.addAttribute("students", studentService.listStudents());
		model.addAttribute("lecturers", lecturerService.listLecturers());
		return "displayUsers";
	}

	@RequestMapping(value = "/create", method = RequestMethod.POST)
	public String create(@RequestParam(value = "person", required = false) String person,
			@RequestParam(value = "username", required = false) String username,
			@RequestParam("password") String password,
			@RequestParam(value = "enabled", required = false, defaultValue = "false") boolean enabled,
			@RequestParam(value = "roles", required = false) List<String> roles,
			RedirectAttributes redirectAttributes) {
		String name = person != null && !person.isEmpty() ? person : username;
		try {
			userAccountService.createUser(name, password, enabled, roles == null ? new ArrayList<String>() : roles);
			redirectAttributes.addFlashAttribute("message", "Account " + name + " has been created.");
			redirectAttributes.addFlashAttribute("flashType", "success");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", "The account could not be created: " + e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		} catch (DataAccessException e) {
			redirectAttributes.addFlashAttribute("message", "The account could not be created.");
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		return "redirect:/admin/users";
	}

	@RequestMapping(value = "/update/id/{id}", method = RequestMethod.POST)
	public String update(@PathVariable int id, @RequestParam("username") String username,
			@RequestParam(value = "password", required = false) String password,
			@RequestParam(value = "enabled", required = false, defaultValue = "false") boolean enabled,
			@RequestParam(value = "roles", required = false) List<String> roles,
			RedirectAttributes redirectAttributes) {
		try {
			userAccountService.updateUser(id, username, password, enabled,
					roles == null ? new ArrayList<String>() : roles);
			redirectAttributes.addFlashAttribute("message", "Account " + username + " has been updated.");
			redirectAttributes.addFlashAttribute("flashType", "success");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", "The account could not be updated: " + e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		} catch (DataAccessException e) {
			redirectAttributes.addFlashAttribute("message", "The account could not be updated.");
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		return "redirect:/admin/users";
	}

	@RequestMapping(value = "/delete/id/{id}", method = RequestMethod.POST)
	public String delete(@PathVariable int id, RedirectAttributes redirectAttributes) {
		try {
			userAccountService.deleteUser(id);
			redirectAttributes.addFlashAttribute("message", "The account has been deleted.");
			redirectAttributes.addFlashAttribute("flashType", "success");
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("message", "The account could not be deleted: " + e.getMessage());
			redirectAttributes.addFlashAttribute("flashType", "error");
		}
		return "redirect:/admin/users";
	}
}
