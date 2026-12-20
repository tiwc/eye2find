package dev.eye2find.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Eye2FindConfigTest {
	@TempDir
	Path tempDir;

	private Path configFile() {
		return this.tempDir.resolve(Eye2FindConfig.FILE_NAME);
	}

	@Test
	void missingFileCreatesGroupedCanonicalConfig() throws IOException {
		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());

		assertTrue(Files.exists(this.configFile()));
		String text = Files.readString(this.configFile());
		assertTrue(text.contains("# Eye2Find client config."));
		assertTrue(text.contains("[general]"));
		assertTrue(text.contains("[solver]"));
		assertTrue(text.contains("[capture]"));
		assertTrue(text.contains("enable_third_eye = true"));
		assertTrue(text.contains("idle_reset_seconds = 300"));
		assertTrue(text.contains("minimum_throw_separation = 16"));
		assertTrue(text.contains("minimum_ray_angle_degrees = 0.35"));
		assertTrue(text.contains("capture_ticks = 28"));
		assertTrue(text.contains("# Valid range: 0.05 to 10.0 (inclusive)"),
				"decimal range hint must use a dot regardless of system locale");
		assertFalse(text.contains("0,05"));

		assertTrue(config.thirdEyeEnabled());
		assertEquals(300, config.idleResetSeconds());
		assertEquals(16, config.minimumThrowSeparation());
		assertEquals(0.35, config.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(28, config.captureTicks());
		assertFalse(config.isChanged());
	}

	@Test
	void readsCustomValuesInAnySectionOrderWithWhitespaceAndComments() throws IOException {
		Files.writeString(this.configFile(), String.join("\n",
				"# custom comment",
				"[solver]",
				"minimum_ray_angle_degrees = 1.25 # degrees",
				"minimum_throw_separation=24",
				"",
				"[general]",
				"idle_reset_seconds = 0",
				"enable_third_eye = false",
				"[capture]",
				"capture_ticks = 60",
				"unknown_key = 123"), StandardCharsets.UTF_8);

		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertFalse(config.thirdEyeEnabled());
		assertEquals(0, config.idleResetSeconds());
		assertEquals(24, config.minimumThrowSeparation());
		assertEquals(1.25, config.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(60, config.captureTicks());
	}

	@Test
	void invalidOrMissingValuesUseDefaultsAndRewriteTheFile() throws IOException {
		Files.writeString(this.configFile(), String.join("\n",
				"[general]",
				"enable_third_eye = definitely",
				"idle_reset_seconds = 99999",
				"[solver]",
				"minimum_throw_separation = 2",
				// minimum_ray_angle_degrees and the whole capture section are missing
				"minimum_ray_angle_degrees = 0.35"), StandardCharsets.UTF_8);

		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertTrue(config.thirdEyeEnabled());
		assertEquals(300, config.idleResetSeconds());
		assertEquals(16, config.minimumThrowSeparation());
		assertEquals(0.35, config.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(28, config.captureTicks());

		String corrected = Files.readString(this.configFile());
		assertTrue(corrected.contains("enable_third_eye = true"));
		assertTrue(corrected.contains("idle_reset_seconds = 300"));
		assertTrue(corrected.contains("minimum_throw_separation = 16"));
		assertTrue(corrected.contains("capture_ticks = 28"));
	}

	@Test
	void settingValidationRejectsOutOfRangeValues() {
		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertThrows(IllegalArgumentException.class, () -> config.minimumThrowSeparation.set(3));
		assertThrows(IllegalArgumentException.class, () -> config.minimumThrowSeparation.set(65));
		assertThrows(IllegalArgumentException.class, () -> config.minimumRayAngleDegrees.set(0.04));
		assertThrows(IllegalArgumentException.class, () -> config.minimumRayAngleDegrees.set(10.01));
		assertThrows(IllegalArgumentException.class, () -> config.captureTicks.set(11));
		assertThrows(IllegalArgumentException.class, () -> config.idleResetSeconds.set(-1));

		config.minimumThrowSeparation.set(4);
		config.minimumRayAngleDegrees.set(10.0);
		assertEquals(4, config.minimumThrowSeparation());
		assertEquals(10.0, config.minimumRayAngleDegrees(), 1.0e-12);
	}

	@Test
	void saveAndReloadRoundTripsEveryValue() {
		Path file = this.configFile();
		Eye2FindConfig config = Eye2FindConfig.load(file);
		config.enableThirdEye.set(false);
		config.idleResetSeconds.set(0);
		config.minimumThrowSeparation.set(48);
		config.minimumRayAngleDegrees.set(4.5);
		config.captureTicks.set(44);
		config.saveQuietly();

		Eye2FindConfig reloaded = Eye2FindConfig.load(file);
		assertFalse(reloaded.thirdEyeEnabled());
		assertEquals(0, reloaded.idleResetSeconds());
		assertEquals(48, reloaded.minimumThrowSeparation());
		assertEquals(4.5, reloaded.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(44, reloaded.captureTicks());
		assertTrue(reloaded.isChanged());

		reloaded.resetToDefaults();
		assertTrue(reloaded.thirdEyeEnabled());
		assertEquals(300, reloaded.idleResetSeconds());
		assertEquals(16, reloaded.minimumThrowSeparation());
		assertEquals(0.35, reloaded.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(28, reloaded.captureTicks());
		assertFalse(reloaded.isChanged());
	}

	@Test
	void reloadIfChangedPicksUpRawFileEdits() throws IOException {
		Path file = this.configFile();
		Eye2FindConfig config = Eye2FindConfig.load(file);
		assertEquals(28, config.captureTicks());

		// Simulate a player editing the raw TOML while the game is running.
		String text = Files.readString(file)
				.replace("minimum_throw_separation = 16", "minimum_throw_separation = 40")
				.replace("capture_ticks = 28", "capture_ticks = 36");
		Files.writeString(file, text, StandardCharsets.UTF_8);
		// Make sure the timestamp check sees a change even on a coarse-resolution filesystem.
		Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(2)));

		config.reloadIfChanged();
		assertEquals(40, config.minimumThrowSeparation());
		assertEquals(36, config.captureTicks());
	}

	@Test
	void saveIsAtomicAndLeavesNoTemporaryFile() {
		Path file = this.configFile();
		Eye2FindConfig config = Eye2FindConfig.load(file);
		config.captureTicks.set(30);
		config.saveQuietly();

		assertTrue(Files.exists(file));
		assertFalse(Files.exists(file.resolveSibling(file.getFileName() + ".tmp")));
	}
}
