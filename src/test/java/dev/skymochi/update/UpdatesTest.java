package dev.skymochi.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UpdatesTest {
	private static final String AT = "https://github.com/JesperR26/skymochi/releases/";

	@Test
	void comparesVersionsByNumber() {
		assertTrue(Updates.newer("2.10.0", "2.9.3"));
		assertTrue(Updates.newer("3.0.0", "2.9.3"));
		assertFalse(Updates.newer("2.5.0", "2.5.0"));
		assertFalse(Updates.newer("2.4.0", "2.5.0"));
		assertFalse(Updates.newer("", "2.5.0"));
	}

	@Test
	void readsARelease() {
		Updates.Release r = Updates.parse("""
			{"tag_name":"v2.6.0","html_url":"%1$stag/v2.6.0","body":"- One\\r\\n- Two\\r\\n\\r\\n### Install\\r\\n\\r\\n1. Get the jar","assets":[
			{"name":"notes.txt","browser_download_url":"%1$sdownload/v2.6.0/notes.txt"},
			{"name":"skymochi-2.6.0.jar","browser_download_url":"%1$sdownload/v2.6.0/skymochi-2.6.0.jar"}]}""".formatted(AT));
		assertEquals(new Updates.Release("2.6.0", List.of("One", "Two"), AT + "tag/v2.6.0", AT + "download/v2.6.0/skymochi-2.6.0.jar"), r);
	}

	@Test
	void doesWithoutAJarOrNotes() {
		Updates.Release r = Updates.parse("{\"tag_name\":\"v2.6.0\",\"html_url\":\"" + AT + "tag/v2.6.0\",\"body\":null,\"assets\":[]}");
		assertEquals(new Updates.Release("2.6.0", List.of(), AT + "tag/v2.6.0", AT + "tag/v2.6.0"), r);
	}

	@Test
	void onlyLinksToItsOwnReleases() {
		Updates.Release r = Updates.parse("""
			{"tag_name":"v9.0.0","html_url":"https://example.com/","assets":[{"name":"skymochi.jar","browser_download_url":"https://github.com/someone/else/x.jar"}]}""");
		assertEquals(AT.substring(0, AT.length() - 1), r.page());
		assertEquals(r.page(), r.file());
	}

	@Test
	void takesTheMarksOutOfTheNotes() {
		assertEquals(List.of("Capes: a new one", "See the readme and gradlew"),
			Updates.news("Some words first\n- **Capes**: a *new* one\n* See [the readme](https://example.com/a) and `gradlew`\n-not a point\n- "));
	}
}
