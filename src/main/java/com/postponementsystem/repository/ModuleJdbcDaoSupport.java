package com.postponementsystem.repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.postponementsystem.domain.Module;
import com.postponementsystem.domain.Semester;
import com.postponementsystem.domain.mappers.ModuleMapper;
import com.postponementsystem.domain.mappers.SemesterMapper;
import com.postponementsystem.repository.ModuleDAO;
@Repository
public class ModuleJdbcDaoSupport extends JdbcDaoSupport implements ModuleDAO {

	@Autowired
	ModuleJdbcDaoSupport(DataSource dataSource) {
		   setDataSource(dataSource);
	} 
	
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createModule(String moduleId, int crnNumber, String name, String lectId, String semesterId) {
		String SQL = "insert into modules (Module_ID, CRN, Name, Lect_ID, Semester_ID) values (?, ?, ?,?,?)";
		getJdbcTemplate().update(SQL,new Object[] { moduleId, crnNumber, name, lectId, semesterId  });
		return;
		}
	

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void deleteModule(String moduleId,int crnNumber) {
		String SQL = "delete from modules where Module_ID = ? and CRN= ?";
		getJdbcTemplate().update(SQL, new Object[] { moduleId, crnNumber });
		return;
	}
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void createMultipleModules(final List<Module> modules) {
		String SQL = "insert into modules (Module_ID, CRN, Name, Lect_ID, Semester_ID) values (?, ?, ?,?,?)";
		getJdbcTemplate().batchUpdate(SQL, new BatchPreparedStatementSetter() {

			public int getBatchSize() {
				return modules.size();
			}

			@Override
			public void setValues(PreparedStatement ps, int i) throws SQLException {
				Module module = modules.get(i);
				ps.setString(1, module.getModuleId());
				ps.setInt(2, module.getCrnNumber());
				ps.setString(3, module.getName());
				ps.setString(4, module.getLectId());
				ps.setString(5, module.getSemesterId());
			}

						
		});
		
	}

	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public Module getModule(String moduleId, int crnNumber) {
		String SQL = "select * from modules where Module_ID = ? and CRN= ?";
		Module module= (Module) getJdbcTemplate().queryForObject(SQL, 
						new Object[]{moduleId,crnNumber}, new ModuleMapper());
		return module;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public Module getModuleByName(String name, int crnNumber) {
		String SQL = "select * from modules where Name = ? and CRN= ?";
		Module module= (Module) getJdbcTemplate().queryForObject(SQL, 
						new Object[]{name,crnNumber}, new ModuleMapper());
		return module;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Module> listStudentModules(String studId) {
		List<Module> modules;
		String SQL="SELECT modules.* from modules"
				+ " JOIN registration on registration.CRN=modules.CRN"
				+ " AND registration.Student_ID=?"
				+ " AND modules.Archived_At is null";
		modules = getJdbcTemplate().query(SQL, new Object[] {studId}, new ModuleMapper());
		
		return modules;
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Module> listModules() {
		String SQL = "select * from modules where Archived_At is null";
		List<Module> moduleList = getJdbcTemplate().query(SQL, 
						new ModuleMapper());
		return moduleList;
	}

	@SuppressWarnings("unchecked")
	@Override
	public List<Module> listArchivedModules() {
		return getJdbcTemplate().query("select * from modules where Archived_At is not null", new ModuleMapper());
	}

	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void setModuleArchived(String moduleId, int crnNumber, boolean archived) {
		getJdbcTemplate().update("update modules set Archived_At = ? where Module_ID = ? and CRN = ?",
				archived ? new java.sql.Timestamp(System.currentTimeMillis()) : null, moduleId, crnNumber);
	}
	
	@SuppressWarnings("unchecked")
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void registerStudentForModule(String studId,int crnNumber) {
		
		/*The module must correspond to a specific programme ID
		Get this programme ID*/
		List<Module> moduleList;
		String SQL="SELECT * from modules"
				+ " WHERE CRN=?";
		moduleList = getJdbcTemplate().query(SQL, new Object[] {crnNumber}, new ModuleMapper());
		String semesterId=moduleList.get(0).getSemesterId();
		
		List<Semester> semesterList;
		String SQL2="SELECT * from semester"
				+ " WHERE Semester_ID=?";
		semesterList = getJdbcTemplate().query(SQL2, new Object[] {semesterId}, new SemesterMapper());
		String moduleProgramme=semesterList.get(0).getProgrammeId();
		
		/*Now that we have the correct programme ID.
		Excecute insert statement*/ 
		String SQL3 = "insert into registration (Student_ID, CRN,Programme_ID) values (?, ?,?)";
		getJdbcTemplate().update(SQL3, new Object[] { studId, crnNumber, moduleProgramme });
		return;
	}

	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public int countRows() {
		String SQL = "select count(*) from modules";
		int rows=getJdbcTemplate().queryForObject(SQL, Integer.class);
		return rows;
	}


	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updateModuleName(String id, int crn, String name) {
		String SQL = "update modules set Name =? where Module_ID = ? and CRN = ?";
		getJdbcTemplate().update(SQL, new Object[] {name, id, crn});
		System.out.println("Updated record with id: "+ id);
		return;	
		
	}


	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public void updateModule(String moduleId, int crnNumber, String name, String lectId, String semesterId) {
		String SQL = "update modules set Name = ?, Lect_ID = ?, Semester_ID = ? where Module_ID = ? and CRN = ?";
		getJdbcTemplate().update(SQL, name, lectId, semesterId, moduleId, crnNumber);
	}

	@SuppressWarnings("unchecked")
	@Override
	public Module getModuleByCrn(int crnNumber) {
		return (Module) getJdbcTemplate().queryForObject("select * from modules where CRN = ?",
				new Object[] { crnNumber }, new ModuleMapper());
	}

	@Override
	public List<Module> listModulesByLecturer(String lectId) {
		String SQL = "select * from modules "
				+ " WHERE Lect_ID=?";
		List<Module> moduleList = getJdbcTemplate().query(SQL, new Object[]{lectId}, new ModuleMapper());
		return moduleList;
	}
	
	@Override
	public List<Module> listModulesById(String moduleId) {
		String SQL = "select * from modules "
				+ " WHERE Module_ID=?";
		List<Module> moduleList = getJdbcTemplate().query(SQL, new Object[]{moduleId}, new ModuleMapper());
		return moduleList;
	}
	
	@Override
	@Transactional(readOnly = false, propagation = Propagation.REQUIRED)
	public List<Module> listModulesByStudentId(String studId){
		String SQL = "select distinct Module_ID from modules where CRN in "
				+ "(select CRN from registration where Student_ID = ?)";
		List<Module> moduleList = getJdbcTemplate().query(SQL, new Object[]{studId}, new ModuleMapper());
		return moduleList;
	}


	

	
}

	

