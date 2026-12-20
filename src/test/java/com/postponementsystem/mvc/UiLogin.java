package com.postponementsystem.mvc;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Logs in through the real login form using the seeded users (password 123456). */
final class UiLogin {

	private UiLogin() {
	}

	static void loginAs(WebDriver driver, String baseUrl, String username) {
		driver.get(baseUrl + "/login");
		driver.findElement(By.name("j_username")).clear();
		driver.findElement(By.name("j_username")).sendKeys(username);
		driver.findElement(By.name("j_password")).clear();
		driver.findElement(By.name("j_password")).sendKeys("123456");
		driver.findElement(By.name("submit")).click();
		new WebDriverWait(driver, Duration.ofSeconds(15))
				.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
	}
}
