package com.postponementsystem.context;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.web.context.ConfigurableWebApplicationContext;

public class LocalEnvironmentInitializer implements ApplicationContextInitializer<ConfigurableWebApplicationContext> {

	@Override
	public void initialize(ConfigurableWebApplicationContext context) {
		var environment = context.getEnvironment();
		if (!environment.getProperty("postponement.loadDotEnv", Boolean.class, false)) {
			return;
		}
		Path path = Path.of(environment.getProperty("postponement.dotEnvPath", ".env"));
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			properties.load(reader);
		} catch (IOException | IllegalArgumentException exception) {
			throw new IllegalStateException("Could not load the local environment file: " + path, exception);
		}
		environment.getPropertySources().addLast(new PropertiesPropertySource("localDotEnv", properties));
	}
}
