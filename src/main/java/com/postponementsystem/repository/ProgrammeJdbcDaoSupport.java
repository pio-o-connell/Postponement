package com.postponementsystem.repository;

import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Programme;
import com.postponementsystem.domain.mappers.ProgrammeMapper;
import com.postponementsystem.repository.ProgrammeDAO;
@Repository
public class ProgrammeJdbcDaoSupport extends JdbcDaoSupport implements ProgrammeDAO {

	@Autowired
	ProgrammeJdbcDaoSupport(DataSource dataSource) {
		   setDataSource(dataSource);
	} 

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createProgramme(String programmeId, int numYears,String coordinatorId,String startMonth) {
		
		for (int x=0;x<numYears; x++){
		int progYear=x+1;
		//We want the Programme ID as format "****_Y*"
		String programmeIdFormatted=programmeId + "_Y" + progYear;
		
		//We need to define the semesters for the given Programme"
		String semesterId1=programmeIdFormatted + "_S1";
		String semesterId2=programmeIdFormatted + "_S2";
		
		//Create Programme 
		String SQL = "insert into programme (Programme_ID, Num_Years, Coord_ID, Prog_Year) values (?, ?, ?, ?)";
		getJdbcTemplate().update(SQL,new Object[] { programmeIdFormatted, numYears, coordinatorId, progYear  });
		
		//Need to create entries in Semester Table
		String SQL2 = "insert into semester (Semester_ID, Programme_ID, StartDate, FinishDate) values (?, ?, ?, ?)";
		if (startMonth=="Sept"){
		getJdbcTemplate().update(SQL2,new Object[] { semesterId1, programmeIdFormatted,  "Sept", "Dec"  });
		getJdbcTemplate().update(SQL2,new Object[] { semesterId2, programmeIdFormatted, "Jan", "May"  });
		
		}
		else if(startMonth=="Jan"){
			getJdbcTemplate().update(SQL2,new Object[] { semesterId1, programmeIdFormatted, "Jan", "May"  });
		getJdbcTemplate().update(SQL2,new Object[] { semesterId2, programmeIdFormatted, "Sept", "Dec"  });
		
		}
		
		}
			
	}
		
	
		
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public  List<Programme> deleteProgramme(String programmeId) {
		String SQL = "delete from programme where Programme_ID like ?";
		String allProgrammeYears=programmeId +"%";
		if(!programmeId.equals(""))//bug fix for blank entry which deletes all programmes from database
		getJdbcTemplate().update(SQL, new Object[] { allProgrammeYears});
		List<Programme> programmeList=listProgrammes();
		return programmeList;
	}
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public String getStudentProgrammeId(String studId) {
		String SQL = "select DISTINCT Programme_ID from programme"
			+ " WHERE Programme_ID in (SELECT Programme_ID FROM registration WHERE Student_ID = ?)";
		String programmeId = getJdbcTemplate().queryForObject(SQL,new Object[]{studId}, String.class);
		return programmeId;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Programme> listProgrammes() {
		String SQL = "select * from programme where Archived_At is null";
		List<Programme> programmeList = getJdbcTemplate().query(SQL, 
						new ProgrammeMapper());
		return programmeList;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public List<Programme> listArchivedProgrammes() {
		return getJdbcTemplate().query("select * from programme where Archived_At is not null",
				new ProgrammeMapper());
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void setProgrammeArchived(String programmeId, boolean archived) {
		java.sql.Timestamp stamp = archived ? new java.sql.Timestamp(System.currentTimeMillis()) : null;
		for (String id : getJdbcTemplate().queryForList("select Programme_ID from programme", String.class)) {
			if (id.equals(programmeId) || id.startsWith(programmeId + "_Y")) {
				getJdbcTemplate().update("update programme set Archived_At = ? where Programme_ID = ?", stamp, id);
			}
		}
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int countRows() {
		String SQL = "select count(*) from programme";
		int rows=getJdbcTemplate().queryForObject(SQL, Integer.class);
		return rows;
	}

	@Override
	public Programme getProgramme(String progId) {
		String SQL = "SELECT Programme_ID, Num_Years, Coord_ID, Prog_Year FROM programme WHERE Programme_ID = ? ";
		Programme studentsProg =(Programme) getJdbcTemplate().queryForObject(SQL, 
						new Object[]{progId},new ProgrammeMapper());
		return studentsProg;
	}

	@Override
	public Programme updateProgrammeCoordinator(String coordinatorId,
			String progId ) {
		String SQL ="UPDATE programme SET Coord_ID = ? WHERE Programme_ID = ?";
		getJdbcTemplate().update(SQL,coordinatorId, progId);
		Programme modifiedProg = getProgramme(progId);
		return modifiedProg;
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updateProgramme(String programmeId, int numYears, int progYear, String coordinatorId) {
		getJdbcTemplate().update("UPDATE programme SET Num_Years = ?, Prog_Year = ?, Coord_ID = ? WHERE Programme_ID = ?",
				numYears, progYear, coordinatorId, programmeId);
	}

	

	
}

