package com.postponementsystem.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.List;

import javax.sql.DataSource;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.dto.OfferingView;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration("classpath:test-repository-context.xml")
@Transactional
public class AcademicStructureServiceTest {
	@Autowired private AcademicStructureService service;
	@Autowired private DataSource dataSource;

	@Before
	public void seed() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("DELETE FROM module_registration");
		jdbc.update("DELETE FROM programme_enrollment");
		jdbc.update("DELETE FROM module_offering");
		jdbc.update("INSERT INTO lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) VALUES "
				+ "('NL1', 'Ada', 'Lovelace', 'nl1@x.ie')");
		jdbc.update("INSERT INTO student (Student_ID, Firstname, Surname, Student_Email) VALUES "
				+ "('NS1', 'Sam', 'Student', 'ns1@x.ie')");
		service.createProgramme("NPROG", "Computing", 2, "NL1");
		service.addModuleToProgramme("NPROG", "NM101", "Programming");
		service.createAcademicYear("2099/00", LocalDate.of(2099, 9, 1), LocalDate.of(2100, 8, 31));
		service.createSemester("2099/00", 1, LocalDate.of(2099, 9, 1), LocalDate.of(2099, 12, 20));
	}

	@Test
	public void offeringAndRegistrationExposeOnlyAcademicIdentifiers() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990001, "NL1");
		service.enrol("NS1", "NPROG", 1, null);
		var registration = service.register("NS1", "NPROG", 990001);

		List<OfferingView> views = service.registeredOfferings("NS1");
		assertEquals(1, views.size());
		assertEquals(new OfferingView("NPROG", "Computing", 1, "NM101", "Programming", 990001, "2099/00", 1,
				"NL1", "Ada Lovelace"), views.get(0));
		assertEquals(views, service.offeringsForLecturer("NL1"));
		assertTrue(service.offeringsForProgramme("NPROG").contains(views.get(0)));

		new JdbcTemplate(dataSource).update("DELETE FROM postponement_academic_link WHERE Pos_ID = 98765");
		new JdbcTemplate(dataSource).update("INSERT INTO postponement_academic_link (Pos_ID, Registration_ID) "
				+ "VALUES (98765, ?)", registration.getRegistrationId());
		assertEquals(views.get(0), service.offeringForPostponement(98765).orElseThrow());
		assertTrue(service.offeringForPostponement(98766).isEmpty());
	}

	@Test
	public void rulesRejectInvalidRelationships() {
		assertThrows(IllegalArgumentException.class,
				() -> service.createOffering("NPROG", 3, "NM101", "2099/00", 1, 990002, "NL1"));
		assertThrows(IllegalArgumentException.class,
				() -> service.createOffering("NPROG", 1, "OTHER", "2099/00", 1, 990002, "NL1"));
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990003, "NL1");
		assertThrows(IllegalArgumentException.class,
				() -> service.createOffering("NPROG", 2, "NM101", "2099/00", 1, 990003, "NL1"));

		service.createProgramme("NPRG2", "Other", 1, null);
		service.enrol("NS1", "NPRG2", 1, null);
		assertThrows(IllegalStateException.class, () -> service.enrol("NS1", "NPRG2", 1, null));
		assertThrows(IllegalArgumentException.class, () -> service.register("NS1", "NPRG2", 990003));
		service.enrol("NS1", "NPROG", 1, null);
		service.register("NS1", "NPROG", 990003);
		assertThrows(IllegalStateException.class, () -> service.register("NS1", "NPROG", 990003));
	}
}
