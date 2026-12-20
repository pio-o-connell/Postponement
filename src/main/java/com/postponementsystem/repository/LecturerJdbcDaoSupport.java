package com.postponementsystem.repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Lecturer;
import com.postponementsystem.domain.Student;
import com.postponementsystem.domain.mappers.LecturerMapper;
import com.postponementsystem.domain.mappers.StudentMapper;
import com.postponementsystem.repository.LecturerDAO;
@Repository
public class LecturerJdbcDaoSupport extends JdbcDaoSupport implements LecturerDAO {

	@Autowired
	LecturerJdbcDaoSupport(DataSource dataSource) {
		   setDataSource(dataSource);
	} 
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createLecturer(String lectId, String firstName,String lastName, String email) {
		String SQL = "insert into lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) values (?, ?, ?, ?)";

		getJdbcTemplate().update(SQL,new Object[] { lectId, firstName, lastName, email });

		return;
	}
	

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deleteLecturer(String lectId) {
		String SQL = "delete from lecturer where Lect_ID = ?";
		getJdbcTemplate().update(SQL, new Object[] { lectId });
		return;
	}
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createMultipleLecturers(final List<Lecturer> lecturers) {
		String SQL = "insert into lecturer (Lect_ID, Firstname, Surname, Lecturer_Email) values (?, ?, ?, ?)";
		getJdbcTemplate().batchUpdate(SQL, new BatchPreparedStatementSetter() {

			public int getBatchSize() {
				return lecturers.size();
			}

			@Override
			public void setValues(PreparedStatement ps, int i) throws SQLException {
				Lecturer lecturer = lecturers.get(i);
				ps.setString(1, lecturer.getLectId());
				ps.setString(2, lecturer.getFirstName());
				ps.setString(3, lecturer.getLastName() );
				ps.setString(4, lecturer.getEmail() );
			}

						
		});
		
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public Lecturer getLecturer(String id) {
		String SQL = "select * from lecturer where Lect_ID = ?";
		Lecturer lecturer= (Lecturer) getJdbcTemplate().queryForObject(SQL, 
						new Object[]{id}, new LecturerMapper());
		return lecturer;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Lecturer> listLecturers() {
		String SQL = "select * from lecturer where Archived_At is null";
		List<Lecturer> lecturerList = getJdbcTemplate().query(SQL, 
						new LecturerMapper());
		return lecturerList;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public List<Lecturer> listArchivedLecturers() {
		return getJdbcTemplate().query("select * from lecturer where Archived_At is not null", new LecturerMapper());
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void setLecturerArchived(String lectId, boolean archived) {
		getJdbcTemplate().update("update lecturer set Archived_At = ? where Lect_ID = ?",
				archived ? new java.sql.Timestamp(System.currentTimeMillis()) : null, lectId);
		if (archived) {
			getJdbcTemplate().update("update modules set Lect_ID = null where Lect_ID = ?", lectId);
			getJdbcTemplate().update("update programme set Coord_ID = null where Coord_ID = ?", lectId);
		}
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int countRows() {
		String SQL = "select count(*) from lecturer";
		int rows=getJdbcTemplate().queryForObject(SQL, Integer.class);
		return rows;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updateLecturer(String id, String firstname, String lastname,
			String email) {
		String SQL = "update Lecturer set Firstname =?, Surname = ?, Lecturer_Email=? where Lect_ID = ?";
		getJdbcTemplate().update(SQL, new Object[] {firstname, lastname, email, id});
		System.out.println("Updated record with id: "+ id);
		return;		
	}
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updateLecturer(String id, String lastname){
		String SQL = "update Lecturer set Surname = ? where Lect_ID = ?";
		getJdbcTemplate().update(SQL, new Object [] {lastname, id});
		System.out.println("Updated record with id: "+ id);
		return;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deleteMultipleLecturers(final List<Lecturer> lecturers) {
		String SQL = "delete from lecturer where Lect_ID = ?";
		getJdbcTemplate().batchUpdate(SQL, new BatchPreparedStatementSetter() {
			
			@Override
			public int getBatchSize(){
				return lecturers.size();
			}
			
			@Override
			public void setValues(PreparedStatement ps, int i) throws SQLException {
				Lecturer lecturer = lecturers.get(i);
				ps.setString(1, lecturer.getLectId());
				
			}
		
		});
	}

	
}

