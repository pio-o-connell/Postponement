package com.postponementsystem.exceptions;

public class FormUploadException extends RuntimeException{
	
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	public FormUploadException(String message) {
	    super(message);
	  }
	  
	  public FormUploadException(String message, Throwable cause) {
	    super(message, cause);
	  }

} 

