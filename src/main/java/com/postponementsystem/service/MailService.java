package com.postponementsystem.service;

import org.springframework.stereotype.Service;

@Service
public interface MailService {
	public void sendProgrammePostponementMail(String studentName, String studentId, String programmeId);
	public void sendModulePostponementMail(String studentName,String studentId,String moduleId, int crnNumber);

	/** Tells a module lecturer that an application containing one of their modules has been submitted. */
	public void sendLecturerNotificationMail(com.postponementsystem.domain.LecturerNotification notification);
	
}

