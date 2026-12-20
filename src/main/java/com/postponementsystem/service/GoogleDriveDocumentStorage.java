package com.postponementsystem.service;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.ByteArrayContent;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.UserCredentials;

@Component
public class GoogleDriveDocumentStorage {

	private final boolean enabled;
	private final String folderId;
	private final Drive drive;

	public GoogleDriveDocumentStorage(Environment environment) {
		enabled = hasValue(environment.getProperty("DYNO"));
		if (!enabled) {
			folderId = null;
			drive = null;
			return;
		}
		if (!hasValue(environment.getProperty("DATABASE_URL"))) {
			throw new IllegalStateException("Heroku requires DATABASE_URL and Google Drive document storage");
		}
		folderId = required(environment, "GOOGLE_DRIVE_FOLDER_ID");
		UserCredentials credentials = UserCredentials.newBuilder()
				.setClientId(required(environment, "GOOGLE_OAUTH_CLIENT_ID"))
				.setClientSecret(required(environment, "GOOGLE_OAUTH_CLIENT_SECRET"))
				.setRefreshToken(required(environment, "GOOGLE_OAUTH_REFRESH_TOKEN"))
				.build();
		drive = new Drive.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(),
				new HttpCredentialsAdapter(credentials)).setApplicationName("Postponement").build();
	}

	public boolean isEnabled() {
		return enabled;
	}

	public String upload(int postponementId, byte[] document) throws IOException {
		File metadata = new File().setName(postponementId + ".pdf").setMimeType("application/pdf")
				.setParents(Collections.singletonList(folderId));
		File uploaded = drive.files().create(metadata, new ByteArrayContent("application/pdf", document))
				.setSupportsAllDrives(true).setFields("id").execute();
		if (uploaded.getId() == null || uploaded.getId().isEmpty()) {
			throw new IOException("Google Drive did not return a document ID");
		}
		return uploaded.getId();
	}

	public InputStream open(String fileId) throws IOException {
		if (!hasValue(fileId)) {
			throw new FileNotFoundException("No supporting document is recorded");
		}
		try {
			return drive.files().get(fileId).setSupportsAllDrives(true).executeMediaAsInputStream();
		} catch (GoogleJsonResponseException e) {
			if (e.getStatusCode() == 404) {
				throw new FileNotFoundException("The supporting document was not found");
			}
			throw e;
		}
	}

	public void delete(String fileId) throws IOException {
		drive.files().delete(fileId).setSupportsAllDrives(true).execute();
	}

	private static boolean hasValue(String value) {
		return value != null && !value.trim().isEmpty();
	}

	private static String required(Environment environment, String name) {
		String value = environment.getProperty(name);
		if (!hasValue(value)) {
			throw new IllegalStateException("Heroku requires " + name);
		}
		return value;
	}
}
