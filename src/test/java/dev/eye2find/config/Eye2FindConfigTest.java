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
		assertTrue(text.contains("[display]"));
		assertTrue(text.contains("enable_third_eye = true"));
		assertTrue(text.contains("idle_reset_seconds = 300"));
		assertTrue(text.contains("reset_on_dimension_change = true"));
		assertTrue(text.contains("confirm_close_throws = true"));
		assertTrue(text.contains("max_eyes_per_search = 0"));
		assertTrue(text.contains("minimum_throw_separation = 16"));
		assertTrue(text.contains("minimum_ray_angle_degrees = 0.35"));
		assertTrue(text.contains("refinement_error_threshold_blocks = 3.0"));
		assertTrue(text.contains("use_multi_ray_solver = true"));
		assertTrue(text.contains("multi_ray_min_eyes = 3"));
		assertTrue(text.contains("minimum_usable_flight_blocks = 0.5"));
		assertTrue(text.contains("very_close_warning_blocks = 10.0"));
		assertTrue(text.contains("capture_ticks = 28"));
		assertTrue(text.contains("minimum_flight_points = 2"));
		assertTrue(text.contains("early_return_ticks = 6"));
		assertTrue(text.contains("match_radius_blocks = 6.0"));
		assertTrue(text.contains("show_nether_coordinates = true"));
		assertTrue(text.contains("nether_coordinate_divisor = 8.0"));
		assertTrue(text.contains("coordinate_precision = 0"));
		assertTrue(text.contains("click_to_copy = true"));
		assertTrue(text.contains("create_waypoints = true"));
		assertTrue(text.contains("waypoint_merge_radius_blocks = 64.0"));
		assertTrue(text.contains("# Valid range: 8.0 to 512.0 (inclusive)"));
		assertTrue(text.contains("# Valid range: 8 to 80 (inclusive)"));
		assertTrue(text.contains("# Valid range: 2 to 8 (inclusive)"));
		assertTrue(text.contains("# Valid range: 0.05 to 10.0 (inclusive)"),
				"decimal range hint must use a dot regardless of system locale");
		assertFalse(text.contains("0,05"));

		assertTrue(config.thirdEyeEnabled());
		assertEquals(300, config.idleResetSeconds());
		assertEquals(16, config.minimumThrowSeparation());
		assertEquals(0.35, config.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(28, config.captureTicks());
		assertTrue(config.resetOnDimensionChange());
		assertTrue(config.confirmCloseThrows());
		assertEquals(0, config.maxEyesPerSearch());
		assertEquals(3.0, config.refinementErrorThresholdBlocks(), 1.0e-12);
		assertTrue(config.useMultiRaySolver());
		assertEquals(3, config.multiRayMinEyes());
		assertEquals(0.5, config.minimumUsableFlightBlocks(), 1.0e-12);
		assertEquals(10.0, config.veryCloseWarningBlocks(), 1.0e-12);
		assertEquals(2, config.minimumFlightPoints());
		assertEquals(6, config.earlyReturnTicks());
		assertEquals(6.0, config.matchRadiusBlocks(), 1.0e-12);
		assertTrue(config.showNetherCoordinates());
		assertEquals(8.0, config.netherCoordinateDivisor(), 1.0e-12);
		assertEquals(0, config.coordinatePrecision());
		assertTrue(config.clickToCopy());
		assertTrue(config.createWaypoints());
		assertEquals(64.0, config.waypointMergeRadiusBlocks(), 1.0e-12);
		assertEquals(22, config.settings().size());
		assertEquals(4, config.sections().size());
		assertFalse(config.isChanged());
	}

	@Test
	void shippedSampleConfigMatchesTheGeneratedDefault() throws IOException {
		Eye2FindConfig generated = Eye2FindConfig.load(this.tempDir.resolve("generated").resolve(Eye2FindConfig.FILE_NAME));
		assertFalse(generated.isChanged());

		String sample = Files.readString(Path.of("config", Eye2FindConfig.FILE_NAME), StandardCharsets.UTF_8);
		String rendered = Files.readString(this.tempDir.resolve("generated").resolve(Eye2FindConfig.FILE_NAME),
				StandardCharsets.UTF_8);
		assertEquals(rendered, sample, "config/eye2find-client.toml must match the generated default config");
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
		assertThrows(IllegalArgumentException.class, () -> config.captureTicks.set(7));
		assertThrows(IllegalArgumentException.class, () -> config.captureTicks.set(81));
		assertThrows(IllegalArgumentException.class, () -> config.idleResetSeconds.set(-1));
		assertThrows(IllegalArgumentException.class, () -> config.maxEyesPerSearch.set(-1));
		assertThrows(IllegalArgumentException.class, () -> config.maxEyesPerSearch.set(33));
		assertThrows(IllegalArgumentException.class, () -> config.refinementErrorThresholdBlocks.set(0.4));
		assertThrows(IllegalArgumentException.class, () -> config.multiRayMinEyes.set(2));
		assertThrows(IllegalArgumentException.class, () -> config.multiRayMinEyes.set(9));
		assertThrows(IllegalArgumentException.class, () -> config.minimumUsableFlightBlocks.set(0.05));
		assertThrows(IllegalArgumentException.class, () -> config.veryCloseWarningBlocks.set(65.0));
		assertThrows(IllegalArgumentException.class, () -> config.minimumFlightPoints.set(1));
		assertThrows(IllegalArgumentException.class, () -> config.minimumFlightPoints.set(9));
		assertThrows(IllegalArgumentException.class, () -> config.earlyReturnTicks.set(1));
		assertThrows(IllegalArgumentException.class, () -> config.matchRadiusBlocks.set(0.5));
		assertThrows(IllegalArgumentException.class, () -> config.netherCoordinateDivisor.set(0.5));
		assertThrows(IllegalArgumentException.class, () -> config.coordinatePrecision.set(3));
		assertThrows(IllegalArgumentException.class, () -> config.waypointMergeRadiusBlocks.set(7.9));
		assertThrows(IllegalArgumentException.class, () -> config.waypointMergeRadiusBlocks.set(513.0));

		config.minimumThrowSeparation.set(4);
		config.minimumRayAngleDegrees.set(10.0);
		config.captureTicks.set(8);
		config.captureTicks.set(80);
		config.minimumFlightPoints.set(8);
		config.minimumUsableFlightBlocks.set(0.1);
		config.veryCloseWarningBlocks.set(64.0);
		config.refinementErrorThresholdBlocks.set(0.5);
		config.coordinatePrecision.set(2);
		config.waypointMergeRadiusBlocks.set(128.0);
		assertEquals(4, config.minimumThrowSeparation());
		assertEquals(10.0, config.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(80, config.captureTicks());
		assertEquals(8, config.minimumFlightPoints());
		assertEquals(0.1, config.minimumUsableFlightBlocks(), 1.0e-12);
		assertEquals(64.0, config.veryCloseWarningBlocks(), 1.0e-12);
		assertEquals(0.5, config.refinementErrorThresholdBlocks(), 1.0e-12);
		assertEquals(2, config.coordinatePrecision());
		assertEquals(128.0, config.waypointMergeRadiusBlocks(), 1.0e-12);
	}

	@Test
	void saveAndReloadRoundTripsEveryValue() {
		Path file = this.configFile();
		Eye2FindConfig config = Eye2FindConfig.load(file);
		config.enableThirdEye.set(false);
		config.idleResetSeconds.set(0);
		config.resetOnDimensionChange.set(false);
		config.confirmCloseThrows.set(false);
		config.maxEyesPerSearch.set(5);
		config.minimumThrowSeparation.set(48);
		config.minimumRayAngleDegrees.set(4.5);
		config.refinementErrorThresholdBlocks.set(2.5);
		config.useMultiRaySolver.set(false);
		config.multiRayMinEyes.set(5);
		config.minimumUsableFlightBlocks.set(1.25);
		config.veryCloseWarningBlocks.set(12.0);
		config.captureTicks.set(44);
		config.minimumFlightPoints.set(4);
		config.earlyReturnTicks.set(10);
		config.matchRadiusBlocks.set(9.5);
		config.showNetherCoordinates.set(false);
		config.netherCoordinateDivisor.set(4.0);
		config.coordinatePrecision.set(1);
		config.clickToCopy.set(false);
		config.createWaypoints.set(false);
		config.waypointMergeRadiusBlocks.set(96.5);
		config.saveQuietly();

		Eye2FindConfig reloaded = Eye2FindConfig.load(file);
		assertFalse(reloaded.thirdEyeEnabled());
		assertEquals(0, reloaded.idleResetSeconds());
		assertFalse(reloaded.resetOnDimensionChange());
		assertFalse(reloaded.confirmCloseThrows());
		assertEquals(5, reloaded.maxEyesPerSearch());
		assertEquals(48, reloaded.minimumThrowSeparation());
		assertEquals(4.5, reloaded.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(2.5, reloaded.refinementErrorThresholdBlocks(), 1.0e-12);
		assertFalse(reloaded.useMultiRaySolver());
		assertEquals(5, reloaded.multiRayMinEyes());
		assertEquals(1.25, reloaded.minimumUsableFlightBlocks(), 1.0e-12);
		assertEquals(12.0, reloaded.veryCloseWarningBlocks(), 1.0e-12);
		assertEquals(44, reloaded.captureTicks());
		assertEquals(4, reloaded.minimumFlightPoints());
		assertEquals(10, reloaded.earlyReturnTicks());
		assertEquals(9.5, reloaded.matchRadiusBlocks(), 1.0e-12);
		assertFalse(reloaded.showNetherCoordinates());
		assertEquals(4.0, reloaded.netherCoordinateDivisor(), 1.0e-12);
		assertEquals(1, reloaded.coordinatePrecision());
		assertFalse(reloaded.clickToCopy());
		assertFalse(reloaded.createWaypoints());
		assertEquals(96.5, reloaded.waypointMergeRadiusBlocks(), 1.0e-12);
		assertTrue(reloaded.isChanged());

		reloaded.resetToDefaults();
		assertTrue(reloaded.thirdEyeEnabled());
		assertEquals(300, reloaded.idleResetSeconds());
		assertEquals(16, reloaded.minimumThrowSeparation());
		assertEquals(0.35, reloaded.minimumRayAngleDegrees(), 1.0e-12);
		assertEquals(28, reloaded.captureTicks());
		assertTrue(reloaded.resetOnDimensionChange());
		assertTrue(reloaded.confirmCloseThrows());
		assertEquals(0, reloaded.maxEyesPerSearch());
		assertEquals(3.0, reloaded.refinementErrorThresholdBlocks(), 1.0e-12);
		assertTrue(reloaded.useMultiRaySolver());
		assertEquals(3, reloaded.multiRayMinEyes());
		assertEquals(0.5, reloaded.minimumUsableFlightBlocks(), 1.0e-12);
		assertEquals(10.0, reloaded.veryCloseWarningBlocks(), 1.0e-12);
		assertEquals(2, reloaded.minimumFlightPoints());
		assertEquals(6, reloaded.earlyReturnTicks());
		assertEquals(6.0, reloaded.matchRadiusBlocks(), 1.0e-12);
		assertTrue(reloaded.showNetherCoordinates());
		assertEquals(8.0, reloaded.netherCoordinateDivisor(), 1.0e-12);
		assertEquals(0, reloaded.coordinatePrecision());
		assertTrue(reloaded.clickToCopy());
		assertTrue(reloaded.createWaypoints());
		assertEquals(64.0, reloaded.waypointMergeRadiusBlocks(), 1.0e-12);
		assertFalse(reloaded.isChanged());
	}

	@Test
	void loadNormalizesCrossFieldConflicts() throws IOException {
		Files.writeString(this.configFile(), String.join("\n",
				"[solver]",
				"minimum_throw_separation = 4",
				"very_close_warning_blocks = 10.0",
				"[capture]",
				"capture_ticks = 8",
				"minimum_flight_points = 8",
				"early_return_ticks = 40"), StandardCharsets.UTF_8);

		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertEquals(8, config.captureTicks());
		assertEquals(8, config.minimumFlightPoints());
		assertEquals(8, config.earlyReturnTicks());
		assertEquals(3.0, config.veryCloseWarningBlocks(), 1.0e-12);

		String corrected = Files.readString(this.configFile());
		assertTrue(corrected.contains("early_return_ticks = 8"));
		assertTrue(corrected.contains("very_close_warning_blocks = 3.0"));
	}

	@Test
	void earlyReturnIsRaisedToMinimumFlightPoints() throws IOException {
		Files.writeString(this.configFile(), String.join("\n",
				"[capture]",
				"capture_ticks = 80",
				"minimum_flight_points = 8",
				"early_return_ticks = 2"), StandardCharsets.UTF_8);

		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertEquals(80, config.captureTicks());
		assertEquals(8, config.minimumFlightPoints());
		assertEquals(8, config.earlyReturnTicks());
		Eye2FindConfig reloaded = Eye2FindConfig.load(this.configFile());
		assertEquals(8, reloaded.earlyReturnTicks());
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
	void commandSettingLookupAndValidationHandleBareAndFullPaths() {
		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		assertEquals(config.createWaypoints, config.findSetting("create_waypoints"));
		assertEquals(config.createWaypoints, config.findSetting("DISPLAY.CREATE_WAYPOINTS"));
		assertEquals(config.createWaypoints, config.findSetting(" display.create_waypoints "));
		assertEquals(null, config.findSetting("does_not_exist"));

		config.setSettingFromCommand("CREATE_WAYPOINTS", "FALSE");
		assertFalse(config.createWaypoints());
		config.setSettingFromCommand("display.waypoint_merge_radius_blocks", "128");
		assertEquals(128.0, config.waypointMergeRadiusBlocks(), 1.0e-12);

		assertThrows(IllegalArgumentException.class,
				() -> config.setSettingFromCommand("create_waypoints", "maybe"));
		assertThrows(IllegalArgumentException.class,
				() -> config.setSettingFromCommand("waypoint_merge_radius_blocks", "999"));
		assertThrows(IllegalArgumentException.class,
				() -> config.setSettingFromCommand("no_such_key", "true"));
		assertFalse(config.createWaypoints(), "a rejected value must not change the setting");
		assertEquals(128.0, config.waypointMergeRadiusBlocks(), 1.0e-12);
	}

	@Test
	void commandChangeOfCaptureTicksNormalizesDependentSettings() {
		Eye2FindConfig config = Eye2FindConfig.load(this.configFile());
		config.setSettingFromCommand("minimum_flight_points", "8");
		config.setSettingFromCommand("early_return_ticks", "20");
		config.setSettingFromCommand("capture_ticks", "8");
		assertEquals(8, config.captureTicks());
		assertEquals(8, config.minimumFlightPoints());
		assertEquals(8, config.earlyReturnTicks());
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
