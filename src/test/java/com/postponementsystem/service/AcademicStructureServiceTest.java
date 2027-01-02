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
		assertEquals(List.of("2099/00 - Semester 1"),
				List.copyOf(AcademicStructureService.groupBySemester(views).keySet()));
		assertEquals(List.of("NPROG"), service.coordinatedProgrammes("NL1").stream()
				.map(p -> p.code()).filter("NPROG"::equals).toList());
		assertTrue(service.offeringsForProgramme("NPROG").contains(views.get(0)));

		assertTrue(service.offeringForPostponement(98766).isEmpty());
	}

	@Test
	public void removingARegistrationKeepsTheSnapshotPostponementAndDropsOnlyItsLink() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990002, "NL1");
		service.enrol("NS1", "NPROG", 1, null);
		var registration = service.register("NS1", "NPROG", 990002);
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		jdbc.update("INSERT INTO postponements (Student_ID, Lect_ID, Programme_ID, Module_ID, CRN) "
				+ "VALUES ('NS1', 'NL1', 'NPROG_Y1', 'NM101', 990002)");
		int pos = jdbc.queryForObject("SELECT MAX(Pos_ID) FROM postponements", Integer.class);
		jdbc.update("INSERT INTO postponement_academic_link (Pos_ID, Registration_ID) VALUES (?, ?)", pos,
				registration.getRegistrationId());

		service.replaceRegistrations("NS1", List.of());

		assertEquals(0, (int) jdbc.queryForObject("SELECT COUNT(*) FROM postponement_academic_link WHERE Pos_ID = ?",
				Integer.class, pos));
		assertEquals(1, (int) jdbc.queryForObject("SELECT COUNT(*) FROM postponements WHERE Pos_ID = ?",
				Integer.class, pos));
	}

	@Test
	public void replacingRegistrationsCreatesEnrolmentAndReportsMissingOfferings() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990010, "NL1");
		assertEquals(List.of(990011), service.replaceRegistrations("NS1", List.of(990010, 990011)));

		List<OfferingView> views = service.registeredOfferings("NS1");
		assertEquals(1, views.size());
		assertEquals(990010, views.get(0).crn());
		assertEquals(List.of(), service.replaceRegistrations("NS1", List.of(990010)));
		assertEquals(1, service.registeredOfferings("NS1").size());

		service.replaceRegistrations("NS1", List.of());
		assertTrue(service.registeredOfferings("NS1").isEmpty());
	}

	@Test
	public void studentScreenQueriesShowEnrolmentsAndOnlyActiveOfferingsOfTheChosenYear() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990030, "NL1");
		service.createOffering("NPROG", 2, "NM101", "2099/00", 1, 990031, "NL1");
		assertEquals(1, service.offeringsForProgrammeYear("NPROG", 1).size());
		assertEquals(990031, service.offeringsForProgrammeYear("NPROG", 2).get(0).crn());
		service.requireOfferingsIn("NPROG", 1, List.of(990030));
		assertThrows(IllegalArgumentException.class, () -> service.requireOfferingsIn("NPROG", 1, List.of(990031)));

		service.replaceRegistrations("NS1", List.of(990030));
		service.setEnrolmentYear("NS1", "NPROG", 2);
		var enrolments = service.enrolmentsFor(List.of("NS1"));
		assertEquals(1, enrolments.size());
		assertEquals("Computing", enrolments.get(0).programmeName());
		assertEquals(2, enrolments.get(0).yearNumber());

		assertEquals(2, service.offeringsForModuleCode("NM101").size());
		assertTrue(service.offeringsForModuleCode("NOPE").isEmpty());
		service.removeOffering(990030);
		assertTrue(service.offeringsForProgrammeYear("NPROG", 1).isEmpty());
	}

	@Test
	public void adminListUpdateArchiveAndDeleteWorkOnOfferings() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990020, "NL1");
		service.createOffering("NPROG", 2, "NM101", "2099/00", 1, 990021, "NL1");
		var page = service.offeringPage(false, 0);
		assertTrue(page.getContent().stream().anyMatch(v -> v.crn() == 990020 && v.yearNumber() == 1));

		service.updateOffering(990020, "", "2099/00", 1);
		assertEquals(null, service.offeringPage(false, 0).getContent().stream()
				.filter(v -> v.crn() == 990020).findFirst().orElseThrow().lecturerId());

		service.enrol("NS1", "NPROG", 2, null);
		service.register("NS1", "NPROG", 990021);
		assertTrue(service.removeOffering(990021));
		assertTrue(service.offeringPage(true, 0).getContent().stream().anyMatch(v -> v.crn() == 990021));
		service.restoreOffering(990021);
		assertTrue(service.offeringPage(true, 0).getContent().stream().noneMatch(v -> v.crn() == 990021));

		assertEquals(false, service.removeOffering(990020));
		assertTrue(service.offeringPage(false, 0).getContent().stream().noneMatch(v -> v.crn() == 990020));
	}

	@Test
	public void programmeScreenUpdatesExtendsArchivesAndRestores() {
		var row = service.programmePage(false, 0).getContent().stream()
				.filter(p -> p.code().equals("NPROG")).findFirst().orElseThrow();
		assertEquals(2, row.numYears());
		service.updateProgramme("NPROG", "Computing Renamed", 3, null);
		var updated = service.programme("NPROG").orElseThrow();
		assertEquals("Computing Renamed", updated.name());
		assertEquals(3, updated.numYears());
		assertThrows(IllegalArgumentException.class, () -> service.updateProgramme("NPROG", "X", 2, null));

		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990040, "NL1");
		assertTrue(service.removeProgramme("NPROG"));
		assertTrue(service.programmePage(true, 0).getContent().stream().anyMatch(p -> p.code().equals("NPROG")));
		service.restoreProgramme("NPROG");
		assertTrue(service.programmePage(true, 0).getContent().stream().noneMatch(p -> p.code().equals("NPROG")));

		service.createProgramme("NPRG3", "Empty", 1, null);
		assertEquals(false, service.removeProgramme("NPRG3"));
	}

	@Test
	public void directRegistrationRequiresTheEnrolmentYear() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990050, "NL1");
		service.createOffering("NPROG", 2, "NM101", "2099/00", 1, 990051, "NL1");
		service.enrol("NS1", "NPROG", 1, null);
		assertThrows(IllegalArgumentException.class, () -> service.register("NS1", "NPROG", 990051));
		assertTrue(service.registeredOfferings("NS1").isEmpty());
		service.register("NS1", "NPROG", 990050);
		assertEquals(990050, service.registeredOfferings("NS1").get(0).crn());
	}

	@Test
	public void archivedProgrammesCannotReceiveEnrolmentsOrRegistrations() {
		service.createOffering("NPROG", 1, "NM101", "2099/00", 1, 990052, "NL1");
		service.enrol("NS1", "NPROG", 1, null);
		new JdbcTemplate(dataSource).update("insert into student (Student_ID, Firstname, Surname) "
				+ "values ('NS2', 'Other', 'Student')");
		assertTrue(service.removeProgramme("NPROG"));
		assertThrows(IllegalArgumentException.class, () -> service.enrol("NS2", "NPROG", 1, null));
		assertThrows(IllegalArgumentException.class, () -> service.register("NS1", "NPROG", 990052));
		assertEquals(List.of(990052), service.replaceRegistrations("NS2", List.of(990052)));
		service.restoreProgramme("NPROG");
		service.register("NS1", "NPROG", 990052);
		assertEquals(990052, service.registeredOfferings("NS1").get(0).crn());
	}

	@Test
	public void enrolmentStatusComparisonMatchesTheActiveUniquenessConstraint() {
		service.enrol("NS1", "NPROG", 1, LocalDate.of(2020, 9, 1));
		new JdbcTemplate(dataSource).update("update programme_enrollment set Enrollment_Status = 'active' "
				+ "where Student_ID = 'NS1' and Programme_ID = 'NPROG'");
		assertThrows(IllegalStateException.class,
				() -> service.enrol("NS1", "NPROG", 1, LocalDate.of(2021, 9, 1)));
		assertEquals(1, service.enrolmentsFor(List.of("NS1")).size());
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
