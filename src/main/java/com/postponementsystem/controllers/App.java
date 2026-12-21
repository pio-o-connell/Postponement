package com.postponementsystem.controllers;

import org.springframework.context.ApplicationContext;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import com.postponementsystem.repository.ProgrammeJpaRepository;

public class App {

	private static ApplicationContext appContext;
	
	 public static void main(String[] args){
	    	
		appContext = new ClassPathXmlApplicationContext("repository-context.xml");
	    	
	    	ProgrammeJpaRepository pds = (ProgrammeJpaRepository)appContext.getBean("programmeJpaRepository");
	    	pds.createProgramme("KCMSD_Y5", 5, "L001", "Jan");
	    	//pds.deleteProgramme("KCMSD_Y5");
	 }
}

