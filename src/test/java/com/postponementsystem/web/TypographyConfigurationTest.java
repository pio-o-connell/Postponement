package com.postponementsystem.web;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import org.junit.Test;

public class TypographyConfigurationTest {

	private static final Path WEBAPP = Paths.get("src", "main", "webapp");

	private static String css() throws IOException {
		return new String(Files.readAllBytes(WEBAPP.resolve("resources/css/Group2.css")), "UTF-8");
	}

	@Test
	public void sharedTokensUseMontserratForHeadingsAndRobotoForBody() throws IOException {
		String css = css();
		assertTrue(css.contains("--font-heading: \"Montserrat\""));
		assertTrue(css.contains("--font-body: \"Roboto\""));
	}

	@Test
	public void fontFilesAreServedWithTheApplication() throws IOException {
		String css = css();
		for (String file : new String[] { "montserrat-latin.woff2", "roboto-latin.woff2" }) {
			assertTrue(file + " referenced by @font-face", css.contains("../fonts/" + file));
			Path path = WEBAPP.resolve("resources/fonts/" + file);
			assertTrue(file + " exists and is not empty", Files.exists(path) && Files.size(path) > 10_000);
		}
	}

	@Test
	public void noJspDeclaresItsOwnFontFamily() throws IOException {
		try (Stream<Path> files = Files.walk(WEBAPP.resolve("WEB-INF/jsp"))) {
			for (Path jsp : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".jsp"))::iterator) {
				String content = new String(Files.readAllBytes(jsp), "UTF-8").toLowerCase();
				assertFalse(jsp + " declares font-family", content.contains("font-family"));
				assertFalse(jsp + " loads an external font", content.contains("fonts.googleapis"));
			}
		}
	}
}
