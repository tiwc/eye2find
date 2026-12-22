package dev.eye2find.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.session.StrongholdCore.Estimate;
import dev.eye2find.session.StrongholdCore.EyeSnapshot;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StrongholdCoreTest {
	private static final Object LEVEL = new Object();
	private static final Object OTHER_LEVEL = new Object();
	private static final double TARGET_X = 500.0;
	private static final double TARGET_Z = 500.0;

	@TempDir
	Path tempDir;

	private Eye2FindConfig config;
	private List<Component> chat;
	private List<Component> feedback;
	private StrongholdCore core;

	@BeforeAll
	static void loadEnglishTranslations() throws IOException {
		Map<String, String> translations = new HashMap<>();
		try (InputStream stream = Files.newInputStream(
				Path.of("src/main/resources/assets/eye2find/lang/en_us.json"))) {
			Language.loadFromJson(stream, translations::put);
		}
		Language.inject(new Language() {
			@Override
			public String getOrDefault(String key, String fallback) {
				return translations.getOrDefault(key, fallback);
			}

			@Override
			public boolean has(String key) {
				return translations.containsKey(key);
			}

			@Override
			public boolean isDefaultRightToLeft() {
				return false;
			}

			@Override
			public FormattedCharSequence getVisualOrder(FormattedText text) {
				return FormattedCharSequence.forward(text.getString(Integer.MAX_VALUE), Style.EMPTY);
			}
		});
	}

	@BeforeEach
	void setUp() {
		this.config = Eye2FindConfig.load(this.tempDir.resolve(Eye2FindConfig.FILE_NAME));
		this.chat = new ArrayList<>();
		this.feedback = new ArrayList<>();
		this.core = new StrongholdCore(this.config, this.chat::add, () -> "en_us");
		// Let the core adopt the current level before any throws are recorded.
		this.core.tick(LEVEL, true, entityId -> EyeSnapshot.gone());
		this.chat.clear();
	}

	private static String joined(List<Component> messages) {
		return messages.stream().map(Component::getString).collect(Collectors.joining("\n"));
	}

	/**
	 * Simulates one local throw whose eye flies straight from the launch point toward the
	 * supplied target. Points are generated every tick, then the entity disappears so the
	 * capture finishes on the following tick.
	 */
	private void throwEye(int entityId, Object level, double originX, double originZ,
			double targetX, double targetZ) {
		this.core.beginThrow(level, originX, originZ);
		this.core.onEyeSpawned(level, entityId, originX, originZ);
		double dx = targetX - originX;
		double dz = targetZ - originZ;
		double length = Math.hypot(dx, dz);
		int points = Math.max(4, this.config.minimumFlightPoints());
		for (int tick = 1; tick <= points; tick++) {
			double px = originX + dx / length * tick;
			double pz = originZ + dz / length * tick;
			this.core.tick(level, true,
					id -> id == entityId ? EyeSnapshot.present(px, pz) : EyeSnapshot.gone());
		}
		this.core.tick(level, true, entityId2 -> EyeSnapshot.gone());
	}

	private void confirmCloseThrow(int entityId, double originX, double originZ,
			double targetX, double targetZ) {
		this.throwEye(entityId, LEVEL, originX, originZ, targetX, targetZ);
		assertTrue(this.core.awaitingConfirmation(), "expected a close-throw offer");
		this.core.confirm(this.core.pendingConfirmationToken(), this.feedback::add);
	}

	@Test
	void firstEyeRespectsMaxEyesPerSearchOne() {
		this.config.maxEyesPerSearch.set(1);

		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);

		assertEquals(0, this.core.measuredCount(), "a one-eye search completes after the first eye");
		assertNull(this.core.lastEstimate());
		assertTrue(this.core.canUndo());
		assertTrue(this.core.hasCompletedUndo());
		assertTrue(joined(this.chat).contains("Eye 1 registered"));
		assertFalse(joined(this.chat).contains("Stronghold estimate"));

		this.core.undo(this.feedback::add);

		assertEquals(0, this.core.measuredCount());
		assertFalse(this.core.canUndo());
		assertFalse(this.core.hasCompletedUndo());
		assertTrue(this.feedback.get(this.feedback.size() - 1).getString()
				.contains("Removed eye #1 from the search (0 remain)."));
	}

	@Test
	void undoRestoresPreviousSearchAndEstimateAfterCompletion() {
		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);
		assertEquals(1, this.core.measuredCount());
		assertNull(this.core.lastEstimate());

		this.throwEye(2, LEVEL, 200.0, 0.0, TARGET_X, TARGET_Z);
		assertEquals(2, this.core.measuredCount());
		assertNotNull(this.core.lastEstimate());
		assertTrue(joined(this.chat).contains("Stronghold estimate"));

		this.throwEye(3, LEVEL, 0.0, 200.0, TARGET_X, TARGET_Z);
		assertEquals(0, this.core.measuredCount(), "third-eye refinement completes the search");
		assertNotNull(this.core.lastEstimate(), "the completed estimate stays available");
		assertTrue(this.core.canUndo());
		assertTrue(this.core.hasCompletedUndo());

		this.chat.clear();
		this.core.undo(this.feedback::add);

		assertEquals(2, this.core.measuredCount(), "undo transparently restores the completed search");
		assertNotNull(this.core.lastEstimate());
		assertFalse(this.core.hasCompletedUndo());
		assertTrue(this.feedback.get(this.feedback.size() - 1).getString()
				.contains("Removed eye #3 from the search (2 remain)."));
		assertTrue(joined(this.chat).contains("Stronghold estimate"));

		this.chat.clear();
		this.core.undo(this.feedback::add);
		assertEquals(1, this.core.measuredCount());
		assertNull(this.core.lastEstimate());
		assertTrue(this.feedback.get(this.feedback.size() - 1).getString()
				.contains("Removed eye #2 from the search (1 remain)."));

		this.core.undo(this.feedback::add);
		assertEquals(0, this.core.measuredCount());
		assertFalse(this.core.canUndo());

		this.feedback.clear();
		this.core.undo(this.feedback::add);
		assertTrue(this.feedback.get(0).getString().contains("Nothing to undo."));
	}

	@Test
	void estimateListenerReceivesEachShownEstimate() {
		List<Estimate> estimates = new ArrayList<>();
		this.core.setEstimateListener(estimates::add);

		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);
		assertTrue(estimates.isEmpty(), "one eye has no estimate yet");

		this.throwEye(2, LEVEL, 200.0, 0.0, TARGET_X, TARGET_Z);
		assertEquals(1, estimates.size());
		assertEquals(TARGET_X, estimates.get(0).x(), 2.0);
		assertEquals(TARGET_Z, estimates.get(0).z(), 2.0);
		assertTrue(estimates.get(0).errorBlocks() > 0.0);
		assertNotNull(this.core.lastEstimate());
		assertEquals(this.core.lastEstimate().x(), estimates.get(0).x(), 1.0e-12);

		this.throwEye(3, LEVEL, 0.0, 200.0, TARGET_X, TARGET_Z);
		assertEquals(2, estimates.size());
		assertNotNull(this.core.lastEstimate());
		assertEquals(this.core.lastEstimate().x(), estimates.get(1).x(), 1.0e-12);
		assertTrue(estimates.get(1).errorBlocks() <= estimates.get(0).errorBlocks());
	}

	@Test
	void tooCloseThrowOffersConfirmationAndStaleTokenExpires() {
		this.throwEye(1, LEVEL, 0.0, 0.0, 100.0, 100.0);
		this.chat.clear();

		this.throwEye(2, LEVEL, 0.0, 10.0, 100.0, 100.0);

		assertEquals(1, this.core.measuredCount());
		assertTrue(this.core.awaitingConfirmation());
		int token = this.core.pendingConfirmationToken();
		assertTrue(token > 0);
		assertTrue(joined(this.chat).contains("Very close to eye #1"),
				"distance 10 is at or below the default very-close warning: " + joined(this.chat));

		this.core.beginThrow(LEVEL, 0.0, 200.0);
		assertFalse(this.core.awaitingConfirmation(), "a new throw supersedes the old offer");

		this.core.confirm(token, this.feedback::add);
		assertEquals(1, this.core.measuredCount());
		assertTrue(joined(this.feedback).contains("That throw confirmation has expired."));
	}

	@Test
	void confirmingCloseThrowCountsItAsPair() {
		this.throwEye(1, LEVEL, 0.0, 0.0, 100.0, 100.0);
		this.throwEye(2, LEVEL, 0.0, 10.0, 100.0, 100.0);
		assertTrue(this.core.awaitingConfirmation());
		int token = this.core.pendingConfirmationToken();
		this.chat.clear();
		this.feedback.clear();

		this.core.confirm(token, this.feedback::add);

		assertEquals(2, this.core.measuredCount());
		assertFalse(this.core.awaitingConfirmation());
		assertNotNull(this.core.lastEstimate());
		assertEquals(100.0, this.core.lastEstimate().x(), 2.0);
		assertEquals(100.0, this.core.lastEstimate().z(), 2.0);
		assertTrue(joined(this.chat).contains("Eye 2 registered"));
		assertTrue(joined(this.chat).contains("Stronghold estimate"));

		this.core.confirm(token, this.feedback::add);
		assertTrue(joined(this.feedback).contains("That throw confirmation has expired."));
		assertEquals(2, this.core.measuredCount());
	}

	@Test
	void confirmDisabledWhenThirdEyeTurnedOffWithTwoEyesCounted() {
		this.throwEye(1, LEVEL, 0.0, 0.0, 100.0, 100.0);
		this.confirmCloseThrow(2, 0.0, 10.0, 100.0, 100.0);
		assertEquals(2, this.core.measuredCount());

		this.throwEye(3, LEVEL, 0.0, 20.0, 100.0, 100.0);
		assertTrue(this.core.awaitingConfirmation());
		int token = this.core.pendingConfirmationToken();
		this.config.enableThirdEye.set(false);
		this.feedback.clear();

		this.core.confirm(token, this.feedback::add);

		assertEquals(2, this.core.measuredCount());
		assertFalse(this.core.awaitingConfirmation());
		assertTrue(joined(this.feedback).contains("Third-eye refinement is disabled in the config."));
	}

	@Test
	void pendingThrowTimesOutWithFeedback() {
		this.chat.clear();
		this.core.beginThrow(LEVEL, 0.0, 0.0);
		assertEquals(1, this.core.pendingCount());

		for (int tick = 0; tick < 61; tick++) {
			this.core.tick(LEVEL, true, entityId -> EyeSnapshot.gone());
		}

		assertEquals(0, this.core.pendingCount());
		assertTrue(joined(this.chat).contains("Timed out waiting for a thrown Eye of Ender to appear"));
	}

	@Test
	void dimensionChangeResetsSearchByDefault() {
		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);
		this.throwEye(2, LEVEL, 200.0, 0.0, TARGET_X, TARGET_Z);
		assertEquals(2, this.core.measuredCount());
		assertNotNull(this.core.lastEstimate());

		this.core.tick(OTHER_LEVEL, true, entityId -> EyeSnapshot.gone());

		assertEquals(0, this.core.measuredCount());
		assertNull(this.core.lastEstimate());
		assertFalse(this.core.canUndo());
	}

	@Test
	void dimensionChangeKeepsAcceptedEyesWhenResetDisabled() {
		this.config.resetOnDimensionChange.set(false);
		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);
		this.throwEye(2, LEVEL, 200.0, 0.0, TARGET_X, TARGET_Z);
		assertEquals(2, this.core.measuredCount());

		this.core.tick(OTHER_LEVEL, true, entityId -> EyeSnapshot.gone());

		assertEquals(2, this.core.measuredCount());
		assertNotNull(this.core.lastEstimate());
	}

	@Test
	void robustConsensusIgnoresAnOutlierPairThatLooksPrecise() {
		// Three eyes agree on a distant stronghold. A fourth eye aimed east from (0, 100)
		// crosses the first eye's ray only 100 blocks out, so that bogus pair would have a
		// tiny geometric error if individual pairs were trusted.
		this.config.refinementErrorThresholdBlocks.set(0.5);
		this.throwEye(1, LEVEL, 0.0, 0.0, 2000.0, 2000.0);
		this.throwEye(2, LEVEL, 40.0, 0.0, 2000.0, 2000.0);
		this.throwEye(3, LEVEL, 0.0, 40.0, 2000.0, 2000.0);
		assertEquals(3, this.core.measuredCount(), "the wide margin keeps the search open");
		assertNotNull(this.core.lastEstimate());
		assertTrue(this.core.lastEstimate().errorBlocks() > 0.5);

		this.throwEye(4, LEVEL, 0.0, 100.0, 900.0, 100.0);

		assertEquals(4, this.core.measuredCount());
		assertNotNull(this.core.lastEstimate());
		assertEquals(2000.0, this.core.lastEstimate().x(), 1.0e-6);
		assertEquals(2000.0, this.core.lastEstimate().z(), 1.0e-6);
	}

	@Test
	void failingEstimateListenerDoesNotBreakTheSearch() {
		this.core.setEstimateListener(estimate -> {
			throw new IllegalStateException("waypoint backend exploded");
		});

		this.throwEye(1, LEVEL, 0.0, 0.0, TARGET_X, TARGET_Z);
		this.throwEye(2, LEVEL, 200.0, 0.0, TARGET_X, TARGET_Z);
		this.throwEye(3, LEVEL, 0.0, 200.0, TARGET_X, TARGET_Z);

		assertEquals(0, this.core.measuredCount(), "the search still completes");
		assertNotNull(this.core.lastEstimate());
		assertTrue(this.core.canUndo());
		assertTrue(joined(this.chat).contains("Stronghold estimate"));
	}

	@Test
	void guidanceReportsNearlyParallelBearings() {
		this.throwEye(1, LEVEL, 0.0, 0.0, 0.0, 5000.0);
		this.throwEye(2, LEVEL, 30.0, 0.0, 0.0, 5000.0);

		assertEquals(2, this.core.measuredCount());
		assertNull(this.core.lastEstimate());
		assertTrue(joined(this.chat).contains("Bearings too close to parallel"),
				"unexpected chat: " + joined(this.chat));
	}

	@Test
	void guidanceReportsBearingsMeetingBehindTheThrows() {
		this.throwEye(1, LEVEL, 0.0, 0.0, 500.0, 0.0);
		this.throwEye(2, LEVEL, 100.0, -100.0, 100.0, -500.0);

		assertEquals(2, this.core.measuredCount());
		assertNull(this.core.lastEstimate());
		assertTrue(joined(this.chat).contains("Eyes don't point to a common spot"),
				"unexpected chat: " + joined(this.chat));
	}

	@Test
	void configCommandsReadSetValidateAndResetSettings() {
		this.core.sendConfig(this.feedback::add);
		assertTrue(joined(this.feedback).contains("create_waypoints = true"));
		assertTrue(joined(this.feedback).contains("waypoint_merge_radius_blocks = 64.0"));

		this.feedback.clear();
		this.core.setConfigValue("create_waypoints", "FALSE", this.feedback::add);
		assertTrue(joined(this.feedback).contains("Set display.create_waypoints to false."));
		assertFalse(this.config.createWaypoints());

		this.feedback.clear();
		this.core.sendConfigValue("display.create_waypoints", this.feedback::add);
		assertTrue(joined(this.feedback).contains("display.create_waypoints = false"));

		this.feedback.clear();
		this.core.setConfigValue("waypoint_merge_radius_blocks", "1", this.feedback::add);
		assertTrue(joined(this.feedback).contains("Invalid value '1'"));
		assertEquals(64.0, this.config.waypointMergeRadiusBlocks(), 1.0e-12);

		this.feedback.clear();
		this.core.sendConfigValue("missing", this.feedback::add);
		assertTrue(joined(this.feedback).contains("Unknown setting: missing"));

		this.feedback.clear();
		this.core.resetConfig(this.feedback::add);
		assertTrue(joined(this.feedback).contains("All settings reset to defaults."));
		assertTrue(this.config.createWaypoints());
		assertFalse(this.config.isChanged());
	}
}
