package com.postponementsystem.mvc;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;

final class HeadlessChromeDriver {

	private HeadlessChromeDriver() {
	}

	// Keep a strong reference: java.util.logging holds loggers weakly and would drop the level
	private static final Logger CDP_LOGGER = Logger.getLogger("org.openqa.selenium.chromium.ChromiumDriver");
	private static final Logger CDP_FINDER_LOGGER = Logger.getLogger("org.openqa.selenium.devtools.CdpVersionFinder");

	static WebDriver create() {
		CDP_LOGGER.setLevel(Level.SEVERE);
		CDP_FINDER_LOGGER.setLevel(Level.SEVERE);
		ChromeOptions options = new ChromeOptions();
		LoggingPreferences logging = new LoggingPreferences();
		logging.enable(LogType.BROWSER, Level.ALL);
		options.setCapability("goog:loggingPrefs", logging);
		options.addArguments("--window-size=1440,1000");
		options.addArguments("--force-device-scale-factor=1");
		options.addArguments("--disable-notifications");
		options.addArguments("--disable-gpu");
		if (Boolean.parseBoolean(System.getProperty("selenium.headless", "true"))) {
			options.addArguments("--headless=new");
		}
		return new ChromeDriver(options);
	}
}
