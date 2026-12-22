package dev.eye2find.session;

import dev.eye2find.chat.ChatComponents;
import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.config.Eye2FindConfig.Setting;
import dev.eye2find.geometry.MultiRaySolver;
import dev.eye2find.geometry.StrongholdSolver;
import dev.eye2find.geometry.StrongholdSolver.Ray;
import dev.eye2find.geometry.StrongholdSolver.SolveResult;
import dev.eye2find.geometry.StrongholdSolver.Status;
import dev.eye2find.geometry.TrajectoryTracker;
import dev.eye2find.geometry.TrajectoryTracker.Fit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Transport-independent search state machine for Eye2Find.
 *
 * <p>This class owns the accepted eyes, pending throw matching, in-flight flight
 * captures, chat feedback and undo history. It does not depend on Minecraft client
 * classes, so the state transitions can be exercised by unit tests with synthetic
 * observations.
 *
 * <p>Search rules:
 * <ul>
 *   <li>Every throw closer than the configured minimum separation to any registered eye is
 *       not counted automatically. It gets a clickable {@code [Count it]} chat action; if
 *       clicked it is added to the search (and that one pair is allowed to be closer than
 *       the minimum).</li>
 *   <li>Two accepted eyes produce an estimate. If third-eye refinement is enabled, a third
 *       and further eyes are accepted. All accepted eyes are kept.</li>
 *   <li>Once at least three accepted eyes give an error margin at or below the configured
 *       threshold, the estimate is shown and the search completes. If the margin is still
 *       above the threshold, the search stays open for more throws. With enough eyes, a
 *       robust multi-ray consensus takes precedence over individual pairs.</li>
 *   <li>A search resets on a dimension change (when enabled), after the configured idle
 *       period, via {@code /eye2find reset}, or when it completes.</li>
 *   <li>{@code /eye2find undo} removes the most recently counted eye and restores the
 *       previous search state, including a search that just auto-completed.</li>
 * </ul>
 */
public final class StrongholdCore {
	/** How long a locally used eye waits for its matching entity to appear. */
	static final int PENDING_TIMEOUT_TICKS = 60;
	private static final long TICKS_PER_SECOND = 20L;
	private static final Logger LOGGER = LoggerFactory.getLogger("eye2find/session");

	private final Eye2FindConfig config;
	private final Consumer<Component> chatSink;
	private final Supplier<String> languageProvider;
	private final Deque<PendingThrow> pending = new ArrayDeque<>();
	private final List<ActiveCapture> active = new ArrayList<>();
	private final List<ThrowRecord> throwsThisSearch = new ArrayList<>();

	private Consumer<Estimate> estimateListener;
	private long clientTick;
	private long lastActivityTick = Long.MIN_VALUE;
	private Object trackedLevel;
	private boolean trackedLevelInitialized;
	private int generation;
	private int nextThrowNumber = 1;
	private PendingConfirmation pendingConfirmation;
	private int confirmationToken;
	private CompletedSearch completedUndo;
	private Candidate lastEstimate;

	/**
	 * @param config   live config instance; values are read when needed
	 * @param chatSink destination for automatic system chat feedback
	 */
	public StrongholdCore(Eye2FindConfig config, Consumer<Component> chatSink) {
		this(config, chatSink, () -> "en_us");
	}

	/**
	 * @param config           live config instance; values are read when needed
	 * @param chatSink         destination for automatic system chat feedback
	 * @param languageProvider current game language code for localized estimate text
	 */
	public StrongholdCore(Eye2FindConfig config, Consumer<Component> chatSink,
			Supplier<String> languageProvider) {
		if (config == null) {
			throw new IllegalArgumentException("config must not be null");
		}
		if (chatSink == null) {
			throw new IllegalArgumentException("chatSink must not be null");
		}
		if (languageProvider == null) {
			throw new IllegalArgumentException("languageProvider must not be null");
		}
		this.config = config;
		this.chatSink = chatSink;
		this.languageProvider = languageProvider;
	}

	/**
	 * Receives every new or recomputed estimate shown to the player. Used by the client
	 * adapter to keep optional map waypoints in sync.
	 */
	public void setEstimateListener(Consumer<Estimate> estimateListener) {
		this.estimateListener = estimateListener;
	}

	public Eye2FindConfig config() {
		return this.config;
	}

	// ------------------------------------------------------------------
	// Event entry points
	// ------------------------------------------------------------------

	/**
	 * Records a local Eye of Ender use before its entity spawns. The client adapter calls
	 * this only for the local player's own use.
	 */
	public void beginThrow(Object levelRef, double x, double z) {
		this.config.reloadIfChanged();

		// The next throw starts a fresh search when the previous one is already complete
		// for a two-eye-only configuration, or when it has been idle too long.
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.clearSearch(false);
		}
		long idleResetTicks = this.idleResetTicks();
		if (!this.throwsThisSearch.isEmpty() && idleResetTicks > 0L
				&& this.lastActivityTick != Long.MIN_VALUE
				&& this.clientTick - this.lastActivityTick > idleResetTicks) {
			this.clearSearch(false);
		}

		// A new throw supersedes any previous completion snapshot or close-throw offer.
		this.completedUndo = null;
		if (this.throwsThisSearch.isEmpty() && this.active.isEmpty() && this.pending.isEmpty()
				&& this.lastEstimate != null) {
			this.lastEstimate = null;
		}
		this.pendingConfirmation = null;
		this.pending.addLast(new PendingThrow(levelRef, this.clientTick, x, z));
		this.lastActivityTick = this.clientTick;
	}

	/**
	 * Called when a newly tracked Eye of Ender entity becomes visible. Only an eye whose
	 * launch position matches one of our recent local uses is followed; other players'
	 * eyes are ignored.
	 */
	public void onEyeSpawned(Object levelRef, int entityId, double x, double z) {
		PendingThrow match = this.findMatchingPending(levelRef, x, z);
		if (match == null) {
			return;
		}
		for (ActiveCapture capture : this.active) {
			if (capture.entityId == entityId) {
				return;
			}
		}
		this.pending.remove(match);
		this.active.add(new ActiveCapture(entityId, new TrajectoryTracker(x, z)));
		LOGGER.debug("Tracking Eye of Ender entity {} spawned at ({}, {})", entityId, x, z);
	}

	/**
	 * Advances one client tick. {@code levelRef} is an opaque identity for the current
	 * level/world (null when no level is loaded), and {@code probe} supplies the current
	 * eye entity positions for active captures.
	 */
	public void tick(Object levelRef, boolean playerPresent, EntityProbe probe) {
		if (!this.trackedLevelInitialized || levelRef != this.trackedLevel) {
			this.trackedLevelInitialized = true;
			this.trackedLevel = levelRef;
			if (this.config.resetOnDimensionChange()) {
				this.clearSearch(false);
			} else {
				this.abandonInFlight();
			}
		}
		if (levelRef == null || !playerPresent) {
			return;
		}

		this.clientTick++;
		this.expirePending();
		if (this.active.isEmpty()) {
			return;
		}

		int activeGeneration = this.generation;
		int captureTicks = this.config.captureTicks();
		for (ActiveCapture capture : new ArrayList<>(this.active)) {
			if (activeGeneration != this.generation) {
				break; // a completed search cleared the session
			}

			EyeSnapshot snapshot = probe == null ? EyeSnapshot.gone() : probe.eye(capture.entityId);
			boolean gone = snapshot == null || !snapshot.present();
			if (!gone) {
				capture.age++;
				capture.tracker.addPoint(snapshot.x(), snapshot.z());
			}

			boolean ready = gone
					|| capture.age >= captureTicks
					|| (capture.tracker.isReturning() && capture.age >= this.config.earlyReturnTicks());
			if (!ready) {
				continue;
			}

			this.active.remove(capture);
			try {
				this.finishCapture(capture);
			} catch (RuntimeException exception) {
				LOGGER.error("Failed to process an Eye of Ender flight", exception);
				this.chatKey(ChatFormatting.RED, "eye2find.chat.measure_error");
			}
		}
	}

	// ------------------------------------------------------------------
	// Commands
	// ------------------------------------------------------------------

	public void reset(Consumer<Component> feedback) {
		this.clearSearch(false);
		this.sendKey(feedback, ChatFormatting.GREEN, "eye2find.chat.reset");
	}

	/**
	 * Executed by clicking {@code [Count it]} on a close-throw warning. The token makes sure
	 * a stale chat link cannot count a different throw or a throw from a finished search.
	 */
	public void confirm(int token, Consumer<Component> feedback) {
		PendingConfirmation confirmation = this.pendingConfirmation;
		if (confirmation == null || confirmation.token != token || confirmation.generation != this.generation) {
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.chat.confirm.expired");
			return;
		}
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.pendingConfirmation = null;
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.chat.confirm.disabled");
			return;
		}

		this.pendingConfirmation = null;
		this.acceptThrow(confirmation.ray, confirmation.fit, true);
	}

	/**
	 * Removes the most recently counted eye. If the search auto-completed, its pre-clear
	 * state is restored first so completion does not hide the undo history.
	 */
	public void undo(Consumer<Component> feedback) {
		ThrowRecord removed;
		if (!this.throwsThisSearch.isEmpty()) {
			removed = this.throwsThisSearch.remove(this.throwsThisSearch.size() - 1);
			this.completedUndo = null;
		} else if (this.completedUndo != null && !this.completedUndo.throwsSnapshot.isEmpty()) {
			List<ThrowRecord> restored = new ArrayList<>(this.completedUndo.throwsSnapshot);
			this.completedUndo = null;
			removed = restored.remove(restored.size() - 1);
			this.throwsThisSearch.addAll(restored);
		} else {
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.chat.undo.none");
			return;
		}

		this.pendingConfirmation = null;
		this.generation++;
		this.nextThrowNumber = removed.number;
		this.lastActivityTick = this.clientTick;
		this.lastEstimate = null;

		Candidate best = this.throwsThisSearch.size() >= 2 ? this.findBestEstimate() : null;
		this.sendKey(feedback, ChatFormatting.GREEN, "eye2find.chat.undo.removed",
				removed.number, this.throwsThisSearch.size());
		if (best != null) {
			this.lastEstimate = best;
			this.chatComponent(this.estimateComponent(best));
			this.notifyEstimate(best);
		}
	}

	public void sendHelp(Consumer<Component> feedback) {
		this.sendKey(feedback, ChatFormatting.AQUA, "eye2find.command.help.1",
				this.config.minimumThrowSeparation());
		this.sendKey(feedback, ChatFormatting.WHITE, "eye2find.command.help.2");
		this.sendKey(feedback, ChatFormatting.WHITE, "eye2find.command.help.3",
				formatThreshold(this.config.refinementErrorThresholdBlocks()));
		this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.help.4",
				formatThreshold(this.config.refinementErrorThresholdBlocks()));
		this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.help.5");
		this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.help.6");
		this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.help.7");
		this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.help.8");
	}

	// ------------------------------------------------------------------
	// In-game config command
	// ------------------------------------------------------------------

	public void sendConfig(Consumer<Component> feedback) {
		this.config.reloadIfChanged();
		this.sendKey(feedback, ChatFormatting.AQUA, "eye2find.command.config.header", this.config.fileName());
		for (Setting<?> setting : this.config.settings()) {
			this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.command.config.entry",
					setting.path(), setting.formatValue(setting.get()));
		}
	}

	public void sendConfigValue(String key, Consumer<Component> feedback) {
		this.config.reloadIfChanged();
		Setting<?> setting = this.config.findSetting(key);
		if (setting == null) {
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.command.config.unknown", key);
			return;
		}
		this.sendKey(feedback, ChatFormatting.AQUA, "eye2find.command.config.value",
				setting.path(), setting.formatValue(setting.get()));
	}

	public void setConfigValue(String key, String rawValue, Consumer<Component> feedback) {
		this.config.reloadIfChanged();
		Setting<?> setting = this.config.findSetting(key);
		if (setting == null) {
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.command.config.unknown", key);
			return;
		}
		try {
			Setting<?> updated = this.config.setSettingFromCommand(key, rawValue);
			this.config.saveQuietly();
			this.sendKey(feedback, ChatFormatting.GREEN, "eye2find.command.config.set",
					updated.path(), updated.formatValue(updated.get()));
		} catch (IllegalArgumentException exception) {
			this.sendKey(feedback, ChatFormatting.YELLOW, "eye2find.command.config.invalid",
					rawValue, setting.path(), setting.rangeHint());
		}
	}

	public void resetConfig(Consumer<Component> feedback) {
		this.config.reloadIfChanged();
		this.config.resetToDefaults();
		this.config.normalizeCrossField();
		this.config.saveQuietly();
		this.sendKey(feedback, ChatFormatting.GREEN, "eye2find.command.config.reset");
	}

	public void sendStatus(Consumer<Component> feedback) {
		int measured = this.throwsThisSearch.size();
		int inFlight = this.active.size() + this.pending.size();
		boolean awaitingConfirmation = this.pendingConfirmation != null;
		if (measured == 0 && inFlight == 0 && !awaitingConfirmation) {
			this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.none");
			return;
		}

		String flightSuffix = inFlight == 0 ? "" : ChatComponents.translate(
				inFlight == 1 ? "eye2find.status.in_flight.one" : "eye2find.status.in_flight.other",
				inFlight).getString();
		String awaitingSuffix = awaitingConfirmation
				? ChatComponents.translate("eye2find.status.awaiting_suffix").getString() : "";
		if (measured == 1) {
			this.sendKey(feedback, ChatFormatting.AQUA, "eye2find.status.summary.one",
					flightSuffix, awaitingSuffix);
		} else {
			this.sendKey(feedback, ChatFormatting.AQUA, "eye2find.status.summary.other",
					measured, flightSuffix, awaitingSuffix);
		}

		for (ThrowRecord record : this.throwsThisSearch) {
			String confirmedSuffix = record.forced
					? ChatComponents.translate("eye2find.status.confirmed_suffix").getString() : "";
			int precision = this.config.coordinatePrecision();
			this.sendKey(feedback, ChatFormatting.WHITE, "eye2find.status.eye",
					record.number, ChatComponents.formatCoordinate(record.ray.originX(), precision),
					ChatComponents.formatCoordinate(record.ray.originZ(), precision),
					formatBearing(record.fit.bearingDegrees()), confirmedSuffix);
		}

		if (measured >= 2) {
			Candidate estimate = this.findBestEstimate();
			if (estimate != null) {
				feedback.accept(this.estimateComponent(estimate));
				if (this.thirdEyeEnabled() && measured == 2) {
					this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.throw_third");
				} else if (this.thirdEyeEnabled() && measured >= 3
						&& estimate.errorBlocks > this.config.refinementErrorThresholdBlocks()) {
					this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.above_three",
							formatThreshold(this.config.refinementErrorThresholdBlocks()));
				}
			} else {
				this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.no_geometry",
						this.config.minimumThrowSeparation());
			}
		} else if (measured == 1) {
			this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.throw_second",
					this.config.minimumThrowSeparation());
		}

		if (awaitingConfirmation) {
			this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.awaiting_line");
		}
		if (inFlight > 0) {
			this.sendKey(feedback, ChatFormatting.GRAY, "eye2find.status.waiting");
		}
	}

	// ------------------------------------------------------------------
	// Observation accessors (also used by the client adapter and tests)
	// ------------------------------------------------------------------

	public int measuredCount() {
		return this.throwsThisSearch.size();
	}

	public int inFlightCount() {
		return this.active.size() + this.pending.size();
	}

	public int pendingCount() {
		return this.pending.size();
	}

	public boolean awaitingConfirmation() {
		return this.pendingConfirmation != null;
	}

	public boolean canUndo() {
		return !this.throwsThisSearch.isEmpty()
				|| (this.completedUndo != null && !this.completedUndo.throwsSnapshot.isEmpty());
	}

	/**
	 * The most recently shown estimate, retained after auto-completion until a new search
	 * starts or the search is reset.
	 */
	public Estimate lastEstimate() {
		if (this.lastEstimate == null) {
			return null;
		}
		return new Estimate(this.lastEstimate.x, this.lastEstimate.z, this.lastEstimate.errorBlocks);
	}

	/** Token of the currently offered too-close confirmation, or 0 when none is pending. */
	int pendingConfirmationToken() {
		return this.pendingConfirmation == null ? 0 : this.pendingConfirmation.token;
	}

	boolean hasCompletedUndo() {
		return this.completedUndo != null;
	}

	// ------------------------------------------------------------------
	// Capture and triangulation
	// ------------------------------------------------------------------

	private void finishCapture(ActiveCapture capture) {
		// Any newly observed flight supersedes an older close-throw offer.
		this.pendingConfirmation = null;

		TrajectoryTracker tracker = capture.tracker;
		Fit fit = tracker.fit();
		if (fit == null || fit.points() < this.config.minimumFlightPoints()
				|| fit.maxDistance() < this.config.minimumUsableFlightBlocks()) {
			this.chatKey(ChatFormatting.RED, "eye2find.chat.unreadable");
			return;
		}

		Ray ray = new Ray(tracker.originX(), tracker.originZ(), fit.dirX(), fit.dirZ(), fit.angularSigmaRadians());
		CloseMatch close = this.findTooClose(ray);
		if (close != null) {
			if (this.config.confirmCloseThrows()) {
				this.offerCountConfirmation(ray, fit, close);
			} else {
				this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.close_ignored", close.eye.number,
						formatDecimal(close.distance), this.config.minimumThrowSeparation());
			}
			return;
		}

		this.acceptThrow(ray, fit, false);
	}

	/**
	 * Adds an accepted throw to the search and reports the new state. Called both for
	 * normally accepted throws and for throws the player forced in via {@code [Count it]}.
	 *
	 * @param forced true when the player confirmed a too-close throw in chat
	 */
	private void acceptThrow(Ray ray, Fit fit, boolean forced) {
		ThrowRecord record = new ThrowRecord(this.nextThrowNumber++, ray, fit, forced);
		this.throwsThisSearch.add(record);
		this.lastActivityTick = this.clientTick;

		LOGGER.debug("Eye {}{}: origin=({}, {}) angle={}°, scatter={}°, sigma={} rad, points={}, distance={}",
				record.number, forced ? " (confirmed)" : "", ray.originX(), ray.originZ(),
				formatBearing(fit.bearingDegrees()), formatDecimal(fit.angularScatterDegrees()),
				fit.angularSigmaRadians(), fit.points(), fit.maxDistance());

		// The only routine per-eye feedback: its registered position and measured angle.
		int precision = this.config.coordinatePrecision();
		this.chatComponent(ChatComponents.registered(record.number,
				ChatComponents.formatCoordinate(ray.originX(), precision),
				ChatComponents.formatCoordinate(ray.originZ(), precision),
				formatBearing(fit.bearingDegrees())));

		if (this.throwsThisSearch.size() == 1) {
			int maxEyes = this.config.maxEyesPerSearch();
			if (maxEyes > 0 && this.throwsThisSearch.size() >= maxEyes) {
				this.completeAndClear();
			}
			return;
		}

		Candidate best = this.findBestEstimate();
		if (best != null) {
			this.lastEstimate = best;
			this.chatComponent(this.estimateComponent(best));
			this.notifyEstimate(best);
			boolean thirdEye = this.thirdEyeEnabled();
			int maxEyes = this.config.maxEyesPerSearch();
			if (!thirdEye || (this.throwsThisSearch.size() >= 3
					&& best.errorBlocks <= this.config.refinementErrorThresholdBlocks())
					|| (maxEyes > 0 && this.throwsThisSearch.size() >= maxEyes)) {
				this.completeAndClear();
			}
			return;
		}

		this.announceGuidance(record);
		int maxEyes = this.config.maxEyesPerSearch();
		if (maxEyes > 0 && this.throwsThisSearch.size() >= maxEyes) {
			this.completeAndClear();
			return;
		}
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.completeAndClear();
		}
	}

	/**
	 * Once enough eyes are accepted and the robust multi-ray solver finds a geometrically
	 * consistent consensus, that fit wins: it cannot be dragged off by an eye aimed at a
	 * different stronghold the way a single pair containing that eye could be. Otherwise
	 * every usable pair is evaluated and the lowest error margin wins. All accepted throws
	 * are kept while refining; a confirmed close throw is allowed to pair below the
	 * configured minimum.
	 */
	private Candidate findBestEstimate() {
		int accepted = this.throwsThisSearch.size();
		if (this.config.useMultiRaySolver() && accepted >= this.config.multiRayMinEyes()) {
			List<Ray> rays = new ArrayList<>(accepted);
			for (ThrowRecord record : this.throwsThisSearch) {
				rays.add(record.ray);
			}
			MultiRaySolver.Result ensemble = MultiRaySolver.solve(rays);
			if (ensemble.ok()) {
				return new Candidate(ensemble.estimate().x(), ensemble.estimate().z(),
						ensemble.estimate().estimatedErrorBlocks());
			}
		}

		Candidate best = null;
		for (int i = 0; i < accepted; i++) {
			for (int j = i + 1; j < accepted; j++) {
				SolveResult result = this.solvePair(this.throwsThisSearch.get(i), this.throwsThisSearch.get(j));
				if (!result.ok()) {
					continue;
				}
				StrongholdSolver.Estimate estimate = result.estimate();
				Candidate candidate = new Candidate(estimate.x(), estimate.z(), estimate.estimatedErrorBlocks());
				if (best == null || candidate.errorBlocks < best.errorBlocks) {
					best = candidate;
				}
			}
		}

		return best;
	}

	private SolveResult solvePair(ThrowRecord first, ThrowRecord second) {
		double minimumSeparation = first.forced || second.forced ? 0.0 : this.config.minimumThrowSeparation();
		return StrongholdSolver.solve(first.ray, second.ray, minimumSeparation, this.config.minimumRayAngleDegrees());
	}

	/**
	 * Finds the nearest registered eye if this throw is below the configured minimum
	 * horizontal separation from it.
	 */
	private CloseMatch findTooClose(Ray ray) {
		int minimumSeparation = this.config.minimumThrowSeparation();
		ThrowRecord nearest = null;
		double nearestDistance = Double.POSITIVE_INFINITY;
		for (ThrowRecord record : this.throwsThisSearch) {
			double distance = Math.hypot(ray.originX() - record.ray.originX(),
					ray.originZ() - record.ray.originZ());
			if (distance < nearestDistance) {
				nearest = record;
				nearestDistance = distance;
			}
		}
		if (nearest != null && nearestDistance < minimumSeparation) {
			return new CloseMatch(nearest, nearestDistance);
		}
		return null;
	}

	/**
	 * A too-close throw is never counted automatically. Instead, offer a clickable chat
	 * action; clicking makes it count (and permits that throw's pairs to be closer than the
	 * configured minimum). Throws at or below the very-close warning distance get a
	 * stronger warning.
	 */
	private void offerCountConfirmation(Ray ray, Fit fit, CloseMatch close) {
		this.confirmationToken++;
		int token = this.confirmationToken;
		this.pendingConfirmation = new PendingConfirmation(token, this.generation, ray, fit);
		this.lastActivityTick = this.clientTick;

		boolean veryClose = close.distance <= this.config.veryCloseWarningBlocks();
		String key = veryClose ? "eye2find.chat.very_close" : "eye2find.chat.too_close";
		ChatFormatting color = veryClose ? ChatFormatting.RED : ChatFormatting.YELLOW;
		Component body = ChatComponents.translate(key, close.eye.number,
				formatDecimal(close.distance), this.config.minimumThrowSeparation());

		this.chatComponent(ChatComponents.prefix(body, color)
				.append(ChatComponents.countAction(token, this.nextThrowNumber)));
	}

	/**
	 * Short explanation when no pair can be intersected yet.
	 */
	private void announceGuidance(ThrowRecord record) {
		EnumSet<Status> failures = EnumSet.noneOf(Status.class);
		double widestParallelAngle = -1.0;

		for (ThrowRecord previous : this.throwsThisSearch) {
			if (previous == record) {
				continue;
			}
			SolveResult result = this.solvePair(previous, record);
			if (result.ok()) {
				continue;
			}
			failures.add(result.status());
			if (result.status() == Status.NEARLY_PARALLEL && result.rayAngleDegrees() > widestParallelAngle) {
				widestParallelAngle = result.rayAngleDegrees();
			}
		}

		if (failures.size() == 1 && failures.contains(Status.NEARLY_PARALLEL)) {
			this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.parallel",
					formatDecimal(widestParallelAngle), this.config.minimumThrowSeparation());
			return;
		}

		if (failures.size() == 1 && failures.contains(Status.INTERSECTION_BEHIND)) {
			this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.behind");
			return;
		}

		this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.no_geometry",
				this.config.minimumThrowSeparation());
	}

	// ------------------------------------------------------------------
	// State helpers
	// ------------------------------------------------------------------

	private boolean thirdEyeEnabled() {
		return this.config.thirdEyeEnabled();
	}

	private long idleResetTicks() {
		return this.config.idleResetSeconds() * TICKS_PER_SECOND;
	}

	private void completeAndClear() {
		List<ThrowRecord> snapshot = new ArrayList<>(this.throwsThisSearch);
		this.clearSearch(true);
		this.completedUndo = new CompletedSearch(snapshot);
	}

	/**
	 * Drops in-flight measurements and confirmation offers but keeps already accepted
	 * throws; used when reset_on_dimension_change is disabled.
	 */
	private void abandonInFlight() {
		this.generation++;
		this.pending.clear();
		this.active.clear();
		this.pendingConfirmation = null;
		this.completedUndo = null;
	}

	private void clearSearch(boolean keepLastEstimate) {
		this.generation++;
		this.pending.clear();
		this.active.clear();
		this.throwsThisSearch.clear();
		this.pendingConfirmation = null;
		this.completedUndo = null;
		this.nextThrowNumber = 1;
		this.lastActivityTick = Long.MIN_VALUE;
		if (!keepLastEstimate) {
			this.lastEstimate = null;
		}
	}

	private PendingThrow findMatchingPending(Object levelRef, double x, double z) {
		PendingThrow best = null;
		double bestDistance = this.config.matchRadiusBlocks();
		for (PendingThrow candidate : this.pending) {
			if (candidate.level != levelRef || this.clientTick - candidate.tick > PENDING_TIMEOUT_TICKS) {
				continue;
			}
			double distance = Math.hypot(x - candidate.x, z - candidate.z);
			if (distance <= bestDistance) {
				best = candidate;
				bestDistance = distance;
			}
		}
		return best;
	}

	private void expirePending() {
		int expired = 0;
		while (!this.pending.isEmpty()
				&& this.clientTick - this.pending.peekFirst().tick > PENDING_TIMEOUT_TICKS) {
			this.pending.pollFirst();
			expired++;
		}
		if (expired > 0) {
			LOGGER.debug("Timed out waiting for {} Eye of Ender spawn(s)", expired);
			this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.match_timeout");
		}
	}

	// ------------------------------------------------------------------
	// Chat and formatting
	// ------------------------------------------------------------------

	private void chatKey(ChatFormatting color, String translationKey, Object... args) {
		this.chatComponent(ChatComponents.line(color, translationKey, args));
	}

	private void chatComponent(Component component) {
		this.chatSink.accept(component);
	}

	private void sendKey(Consumer<Component> feedback, ChatFormatting color,
			String translationKey, Object... args) {
		feedback.accept(ChatComponents.line(color, translationKey, args));
	}

	private void notifyEstimate(Candidate estimate) {
		if (this.estimateListener == null) {
			return;
		}
		try {
			this.estimateListener.accept(new Estimate(estimate.x, estimate.z, estimate.errorBlocks));
		} catch (RuntimeException | LinkageError exception) {
			// Optional map-mod hooks must never disturb the search state machine.
			LOGGER.warn("Estimate listener failed", exception);
		}
	}

	private Component estimateComponent(Candidate estimate) {
		ChatComponents.Display display = new ChatComponents.Display(
				this.config.showNetherCoordinates(), this.config.netherCoordinateDivisor(),
				this.config.coordinatePrecision(), this.config.clickToCopy());
		return ChatComponents.estimate(estimate.x, estimate.z, estimate.errorBlocks,
				this.languageProvider.get(), display);
	}

	private static String formatBearing(double bearing) {
		int value = (int) Math.round(bearing) % 360;
		return Integer.toString(value);
	}

	private static String formatDecimal(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static String formatThreshold(double value) {
		if (value == Math.rint(value)) {
			return Long.toString(Math.round(value));
		}
		return formatDecimal(value);
	}

	// ------------------------------------------------------------------
	// Small value types and hooks
	// ------------------------------------------------------------------

	/** Supplies entity observations for active flight captures. */
	@FunctionalInterface
	public interface EntityProbe {
		/**
		 * Returns the current snapshot for the tracked entity, or {@link EyeSnapshot#gone()}
		 * when it is missing, removed, or no longer an Eye of Ender.
		 */
		EyeSnapshot eye(int entityId);
	}

	/** One synthetic observation of an Eye of Ender entity. */
	public static final class EyeSnapshot {
		private static final EyeSnapshot GONE = new EyeSnapshot(false, 0.0, 0.0);
		private final boolean present;
		private final double x;
		private final double z;

		private EyeSnapshot(boolean present, double x, double z) {
			this.present = present;
			this.x = x;
			this.z = z;
		}

		public static EyeSnapshot gone() {
			return GONE;
		}

		public static EyeSnapshot present(double x, double z) {
			return new EyeSnapshot(true, x, z);
		}

		public boolean present() {
			return this.present;
		}

		public double x() {
			return this.x;
		}

		public double z() {
			return this.z;
		}
	}

	/** A shown stronghold estimate. */
	public static final class Estimate {
		private final double x;
		private final double z;
		private final double errorBlocks;

		private Estimate(double x, double z, double errorBlocks) {
			this.x = x;
			this.z = z;
			this.errorBlocks = errorBlocks;
		}

		public double x() {
			return this.x;
		}

		public double z() {
			return this.z;
		}

		public double errorBlocks() {
			return this.errorBlocks;
		}
	}

	private static final class Candidate {
		private final double x;
		private final double z;
		private final double errorBlocks;

		private Candidate(double x, double z, double errorBlocks) {
			this.x = x;
			this.z = z;
			this.errorBlocks = errorBlocks;
		}
	}

	private static final class CloseMatch {
		private final ThrowRecord eye;
		private final double distance;

		private CloseMatch(ThrowRecord eye, double distance) {
			this.eye = eye;
			this.distance = distance;
		}
	}

	private static final class PendingThrow {
		private final Object level;
		private final long tick;
		private final double x;
		private final double z;

		private PendingThrow(Object level, long tick, double x, double z) {
			this.level = level;
			this.tick = tick;
			this.x = x;
			this.z = z;
		}
	}

	private static final class PendingConfirmation {
		private final int token;
		private final int generation;
		private final Ray ray;
		private final Fit fit;

		private PendingConfirmation(int token, int generation, Ray ray, Fit fit) {
			this.token = token;
			this.generation = generation;
			this.ray = ray;
			this.fit = fit;
		}
	}

	private static final class ThrowRecord {
		private final int number;
		private final Ray ray;
		private final Fit fit;
		private final boolean forced;

		private ThrowRecord(int number, Ray ray, Fit fit, boolean forced) {
			this.number = number;
			this.ray = ray;
			this.fit = fit;
			this.forced = forced;
		}
	}

	private static final class CompletedSearch {
		private final List<ThrowRecord> throwsSnapshot;

		private CompletedSearch(List<ThrowRecord> throwsSnapshot) {
			this.throwsSnapshot = throwsSnapshot;
		}
	}

	private static final class ActiveCapture {
		private final int entityId;
		private final TrajectoryTracker tracker;
		private int age;

		private ActiveCapture(int entityId, TrajectoryTracker tracker) {
			this.entityId = entityId;
			this.tracker = tracker;
		}
	}
}
