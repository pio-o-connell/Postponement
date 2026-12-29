package com.postponementsystem.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Legacy entry point for assignments. Lecturer assignment is managed per module offering (CRN) on the
 * academic assignments page and programme coordinators on the programme screen.
 */
@Controller
@RequestMapping("/admin/assignments")
public class AssignmentController {

	@RequestMapping(method = RequestMethod.GET)
	public String assignments() {
		return "redirect:/admin/academic/assignments";
	}
}
