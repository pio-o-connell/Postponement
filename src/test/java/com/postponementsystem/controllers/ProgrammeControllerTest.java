package com.postponementsystem.controllers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

import java.lang.reflect.Proxy;
import java.util.Collections;

import org.junit.Test;
import org.springframework.ui.ModelMap;

import com.postponementsystem.domain.Programme;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.service.LecturerService;
import com.postponementsystem.service.ProgrammeService;

public class ProgrammeControllerTest {

	@Test
	public void listingProgrammesDoesNotShowAnActionMessage() {
		PagedResult<Programme> page = new PagedResult<>(Collections.emptyList(), 0, 10, 0);
		ProgrammeController controller = new ProgrammeController();
		controller.programmeService = (ProgrammeService) Proxy.newProxyInstance(
				ProgrammeService.class.getClassLoader(), new Class<?>[] { ProgrammeService.class },
				(proxy, method, args) -> {
					if ("listProgrammes".equals(method.getName()) && args.length == 2) {
						return page;
					}
					throw new AssertionError("Unexpected call: " + method.getName());
				});
		controller.lecturerService = (LecturerService) Proxy.newProxyInstance(
				LecturerService.class.getClassLoader(), new Class<?>[] { LecturerService.class },
				(proxy, method, args) -> {
					if ("listLecturers".equals(method.getName())) {
						return Collections.emptyList();
					}
					throw new AssertionError("Unexpected call: " + method.getName());
				});

		for (boolean archived : new boolean[] { false, true }) {
			ModelMap model = new ModelMap();
			assertEquals("displayProgrammes", controller.listAll(archived, 0, model));
			assertFalse(model.containsAttribute("message"));
			assertSame(page, model.get("programmePage"));
			assertEquals(archived, model.get("showArchived"));
		}
	}
}
