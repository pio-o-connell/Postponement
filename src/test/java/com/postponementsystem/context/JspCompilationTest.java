package com.postponementsystem.context;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.apache.jasper.JspC;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class JspCompilationTest {

	@Rule
	public TemporaryFolder output = new TemporaryFolder();

	@Test
	public void allJspPagesCompileWithJakartaTags() throws Exception {
		JspC compiler = new JspC();
		File webRoot = new File("src/main/webapp");
		File generated = output.newFolder();
		compiler.setUriroot(webRoot.getAbsolutePath());
		compiler.setOutputDir(generated.getAbsolutePath());
		compiler.setClassPath(System.getProperty("surefire.test.class.path"));
		compiler.setCompile(true);
		compiler.setFailOnError(true);
		compiler.execute();
		long sources = countFiles(webRoot.toPath(), ".jsp");
		assertTrue("No JSP sources were found", sources > 0);
		assertEquals("Every JSP must compile", sources, countFiles(generated.toPath(), "_jsp.class"));
	}

	@Test
	public void sharedLayoutReferencesServedFavicon() throws Exception {
		Path webRoot = Paths.get("src", "main", "webapp");
		String layout = new String(Files.readAllBytes(
				webRoot.resolve("WEB-INF/jsp/templating/layout.jsp")), StandardCharsets.UTF_8);
		assertTrue(layout.contains("rel=\"icon\" type=\"image/jpeg\" href=\"<c:url value=\"/resources/images/favicon-2.jpg\" />\""));
		assertTrue("Favicon must be a readable image",
				ImageIO.read(webRoot.resolve("resources/images/favicon-2.jpg").toFile()) != null);
	}

	private long countFiles(Path directory, String suffix) throws Exception {
		try (Stream<Path> files = Files.walk(directory)) {
			return files.filter(Files::isRegularFile)
					.filter(path -> path.getFileName().toString().endsWith(suffix)).count();
		}
	}
}
