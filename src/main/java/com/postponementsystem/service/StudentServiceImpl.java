package com.postponementsystem.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Student;
import com.postponementsystem.dto.PagedResult;
import com.postponementsystem.exceptions.RecordInUseException;
import com.postponementsystem.repository.ModuleDAO;
import com.postponementsystem.repository.PostponementDAO;
import com.postponementsystem.repository.StudentDAO;

@Service
@Transactional(readOnly = true)
public class StudentServiceImpl implements StudentService {
	
	@Autowired
	private StudentDAO studentDAO;
	@Autowired
	private ModuleDAO moduleDAO;
	@Autowired(required = false)
	private PostponementDAO postponementDAO;
	@Autowired(required = false)
	private AcademicStructureService academicService;
	
	public void setStudentDAO(StudentDAO studentDAO){
		this.studentDAO = studentDAO;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createStudent(String studId, String firstName, String lastName,
			String email) {
		studentDAO.createStudent(studId, firstName, lastName, email);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createStudentWithRegistrations(String studId, String firstName, String lastName,
			String email, String programmeId, List<Integer> crns) {
		studentDAO.createStudent(studId, firstName, lastName, email);
		moduleDAO.replaceStudentRegistrations(studId, programmeId, crns, false);
		if (academicService != null) {
			academicService.mirrorLegacyRegistrations(studId, crns);
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateStudent(String id, String firstname, String lastname,
			String email) {
		studentDAO.updateStudent(id, firstname, lastname, email);

	}
	
	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateStudentEmail(String id, String email) {
		studentDAO.updateStudentEmail(id, email);
		
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateStudent(String id, String lastname) {
		studentDAO.updateStudent(id, lastname);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteStudent(String studId) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingStudent(studId) > 0) {
			throw new RecordInUseException("Student " + studId
					+ " has postponement applications. Their decision history must be preserved, so the student cannot be deleted.");
		}
		studentDAO.deleteStudent(studId);
	}

	@Override
	public List<Student> listArchivedStudents() {
		return studentDAO.listArchivedStudents();
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public boolean removeStudent(String studId) {
		if (postponementDAO != null && postponementDAO.countPostponementsReferencingStudent(studId) > 0) {
			studentDAO.setStudentArchived(studId, true);
			return true;
		}
		studentDAO.deleteStudent(studId);
		return false;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void restoreStudent(String studId) {
		studentDAO.setStudentArchived(studId, false);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void createMultipleStudents(List<Student> students) {
		studentDAO.createMultipleStudents(students);

	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void deleteMultipleStudents(List<Student> students) {
		studentDAO.deleteMultipleStudents(students);

	}

	@Override
	public Student getStudent(String id) {
		
		return studentDAO.getStudent(id);
	}

	@Override
	public List<Student> listStudents() {
		
		return studentDAO.listStudents();
	}

	@Override
	public PagedResult<Student> listStudents(boolean archived, int page) {
		int safePage = Math.max(0, page);
		int safePageSize = PagedResult.PAGE_SIZE;
		long total = studentDAO.countStudents(archived);
		int totalPages = (int) ((total + safePageSize - 1) / safePageSize);
		safePage = totalPages == 0 ? 0 : Math.min(safePage, totalPages - 1);
		return new PagedResult<Student>(studentDAO.listStudents(archived, safePage * safePageSize, safePageSize),
				safePage, safePageSize, total);
	}

	
	
	

}

