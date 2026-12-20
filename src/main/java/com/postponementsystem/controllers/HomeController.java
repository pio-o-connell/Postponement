package com.postponementsystem.controllers;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Date;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class HomeController {
	
	@Autowired
    private ServletContext servletContext;

	@RequestMapping(value={"/", "/home"})
	public String showHomePage(ModelMap model){
		Date date = new java.util.Date();
		model.addAttribute("message", "This is Group2's home page.");
		model.addAttribute("now", date);
		return "home";
	}
	
	
	@RequestMapping(value = "/home/downloadForm", method = RequestMethod.GET) 
	public @ResponseBody void downloadPostponementForm(HttpServletRequest request, HttpServletResponse response) {   
		try {
	 
		// set the path file
		File fullPath = new File(servletContext.getRealPath("/")+"/resources/form");
        File downloadFile = new File(fullPath+"/Withdrawal_Form.pdf");
        FileInputStream inputStream = new FileInputStream(downloadFile);	
        
        // get MIME type of the file
        String mimeType = "application/pdf";         
 
        // set content attributes for the response
        response.setContentType(mimeType);
        response.setContentLength((int) downloadFile.length());
 
        // set headers for the response
        String headerKey = "Content-Disposition";
        String headerValue = String.format("attachment; filename=\"%s\"",downloadFile.getName());
        response.setHeader(headerKey, headerValue);
        
        // Get file
        org.apache.commons.io.IOUtils.copy(inputStream, response.getOutputStream());
        
        // Release memory resources
        response.flushBuffer();   
        inputStream.close();
        
		} catch (FileNotFoundException e) {
			e.printStackTrace();
		} catch (IOException e) {
			e.printStackTrace();
		} 
	} 
	
	
}

