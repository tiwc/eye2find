package dev.eye2find.client;

import dev.eye2find.chat.ChatComponents;
import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.geometry.MultiRaySolver;
import dev.eye2find.geometry.StrongholdSolver;
import dev.eye2find.geometry.StrongholdSolver.Estimate;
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
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.EyeOfEnder;

/**
 * Client-side state machine for Eye2Find.
 *
 * <p>Search rules:
 * <ul>
 *   <li>Every throw closer than the configured minimum separation to any registered eye is
 *       not counted automatically. It gets a clickable {@code [Count it]} chat action; if
 *       clicked it is added to the search (and that one pair is allowed to be closer than
 *       the minimum).</li>
 *   <li>Two accepted eyes produce an estimate. If third-eye refinement is enabled, a third
 *       and further eyes are accepted. All accepted eyes are kept.</li>
 *   <li>Once at least three accepted eyes give an error margin of 3 blocks or less, the
 *       estimate is shown and the search completes. If the margin is still above 3, the
 *       search stays open for more throws.</li>
 *   <li>A search resets on a dimension change, after the configured idle period, via
 *       {@code /eye2find reset}, or when it completes.</li>
 * </ul>
 */
public final class StrongholdSession {
	/** How long a locally used eye waits for its matching entity to appear. */
	private static final int PENDING_TIMEOUT_TICKS = 60;
	private static final long TICKS_PER_SECOND = 20L;

	private final Deque<PendingThrow> pending = new ArrayDeque<>();
	private final List<ActiveCapture> active = new ArrayList<>();
	private final List<ThrowRecord> throwsThisSearch = new ArrayList<>();

	private long clientTick;
	private long lastActivityTick = Long.MIN_VALUE;
	private ClientLevel trackedLevel;
	private int generation;
	private int nextThrowNumber = 1;
	private PendingConfirmation pendingConfirmation;
	private int confirmationToken;

	// ------------------------------------------------------------------
	// Event entry points
	// ------------------------------------------------------------------

	/**
	 * Called from Fabric's item-use callback, before the server receives the use packet.
	 * Only the local player's own Eye of Ender use is recorded.
	 */
	public void onUseItem(LocalPlayer player, ClientLevel level, boolean holdingEnderEye) {
		if (!holdingEnderEye || player.isSpectator()) {
			return;
		}

		// Pick up raw TOML edits before starting the next throw.
		Eye2FindConfig.get().reloadIfChanged();

		// The next throw starts a fresh search when the previous one is already complete
		// for a two-eye-only configuration, or when it has been idle too long.
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.clearSearch();
		}
		long idleResetTicks = this.idleResetTicks();
		if (!this.throwsThisSearch.isEmpty() && idleResetTicks > 0L
				&& this.lastActivityTick != Long.MIN_VALUE
				&& this.clientTick - this.lastActivityTick > idleResetTicks) {
			this.clearSearch();
		}

		// A new throw supersedes any previous close-throw confirmation offer.
		this.pendingConfirmation = null;
		this.pending.addLast(new PendingThrow(level, this.clientTick, player.getX(), player.getZ()));
		this.lastActivityTick = this.clientTick;
		Eye2FindClient.LOGGER.debug("Observed local Eye of Ender use at ({}, {})", player.getX(), player.getZ());
	}

	/**
	 * Called from Fabric's client entity-load event. Only an eye whose launch position
	 * matches one of our recent local uses is followed; other players' eyes are ignored.
	 */
	public void onEyeLoaded(EyeOfEnder eye, ClientLevel level) {
		PendingThrow match = this.takeMatchingPending(level, eye);
		if (match == null) {
			return;
		}

		for (ActiveCapture capture : this.active) {
			if (capture.entityId == eye.getId()) {
				return;
			}
		}

		this.active.add(new ActiveCapture(eye.getId(), new TrajectoryTracker(eye.getX(), eye.getZ())));
		Eye2FindClient.LOGGER.debug("Tracking Eye of Ender entity {} spawned at ({}, {})",
				eye.getId(), eye.getX(), eye.getZ());
	}

	/**
	 * Called at the end of every client tick.
	 */
	public void onClientTick(Minecraft client) {
		if (client.level != this.trackedLevel) {
			this.trackedLevel = client.level;
			if (this.resetOnDimensionChange()) {
				this.clearSearch();
			} else {
				this.abandonInFlight();
			}
		}
		if (client.level == null || client.player == null) {
			return;
		}

		this.clientTick++;
		this.expirePending();

		if (this.active.isEmpty()) {
			return;
		}

		int activeGeneration = this.generation;
		int captureTicks = this.captureTicks();
		for (ActiveCapture capture : new ArrayList<>(this.active)) {
			if (activeGeneration != this.generation) {
				break; // a completed search cleared the session
			}

			Entity entity = client.level.getEntity(capture.entityId);
			boolean gone = !(entity instanceof EyeOfEnder) || entity.isRemoved();
			if (!gone) {
				capture.age++;
				capture.tracker.addPoint(entity.getX(), entity.getZ());
			}

			boolean ready = gone
					|| capture.age >= captureTicks
					|| (capture.tracker.isReturning() && capture.age >= this.earlyReturnTicks());
			if (!ready) {
				continue;
			}

			this.active.remove(capture);
			try {
				this.finishCapture(capture);
			} catch (RuntimeException exception) {
				Eye2FindClient.LOGGER.error("Failed to process an Eye of Ender flight", exception);
				this.chatKey(ChatFormatting.RED, "eye2find.chat.measure_error");
			}
		}
	}

	// ------------------------------------------------------------------
	// Commands
	// ------------------------------------------------------------------

	public void resetByCommand(FabricClientCommandSource source) {
		this.clearSearch();
		this.sendKey(source, ChatFormatting.GREEN, "eye2find.chat.reset");
	}

	/**
	 * Executed by clicking {@code [Count it]} on a close-throw warning. The token makes sure
	 * a stale chat link cannot count a different throw or a throw from a finished search.
	 */
	public void confirmByCommand(int token, FabricClientCommandSource source) {
		PendingConfirmation confirmation = this.pendingConfirmation;
		if (confirmation == null || confirmation.token != token || confirmation.generation != this.generation) {
			this.sendKey(source, ChatFormatting.YELLOW, "eye2find.chat.confirm.expired");
			return;
		}
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.pendingConfirmation = null;
			this.sendKey(source, ChatFormatting.YELLOW, "eye2find.chat.confirm.disabled");
			return;
		}

		this.pendingConfirmation = null;
		this.acceptThrow(confirmation.ray, confirmation.fit, true);
	}

	public void sendHelp(FabricClientCommandSource source) {
		this.sendKey(source, ChatFormatting.AQUA, "eye2find.command.help.1",
				this.minimumThrowSeparation());
		this.sendKey(source, ChatFormatting.WHITE, "eye2find.command.help.2");
		this.sendKey(source, ChatFormatting.WHITE, "eye2find.command.help.3",
				formatThreshold(this.refinementErrorThresholdBlocks()));
		this.sendKey(source, ChatFormatting.GRAY, "eye2find.command.help.4",
				formatThreshold(this.refinementErrorThresholdBlocks()));
		this.sendKey(source, ChatFormatting.GRAY, "eye2find.command.help.5");
		this.sendKey(source, ChatFormatting.GRAY, "eye2find.command.help.6");
	}

	public void sendStatus(FabricClientCommandSource source) {
		int measured = this.throwsThisSearch.size();
		int inFlight = this.active.size() + this.pending.size();
		boolean awaitingConfirmation = this.pendingConfirmation != null;
		if (measured == 0 && inFlight == 0 && !awaitingConfirmation) {
			this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.none");
			return;
		}

		String flightSuffix = inFlight == 0 ? "" : ChatComponents.translate(
				inFlight == 1 ? "eye2find.status.in_flight.one" : "eye2find.status.in_flight.other",
				inFlight).getString();
		String awaitingSuffix = awaitingConfirmation
				? ChatComponents.translate("eye2find.status.awaiting_suffix").getString() : "";
		if (measured == 1) {
			this.sendKey(source, ChatFormatting.AQUA, "eye2find.status.summary.one",
					flightSuffix, awaitingSuffix);
		} else {
			this.sendKey(source, ChatFormatting.AQUA, "eye2find.status.summary.other",
					measured, flightSuffix, awaitingSuffix);
		}

		for (ThrowRecord record : this.throwsThisSearch) {
			String confirmedSuffix = record.forced
					? ChatComponents.translate("eye2find.status.confirmed_suffix").getString() : "";
			int precision = Eye2FindConfig.get().coordinatePrecision();
			this.sendKey(source, ChatFormatting.WHITE, "eye2find.status.eye",
					record.number, ChatComponents.formatCoordinate(record.ray.originX(), precision),
					ChatComponents.formatCoordinate(record.ray.originZ(), precision),
					formatBearing(record.fit.bearingDegrees()), confirmedSuffix);
		}

		if (measured >= 2) {
			Candidate estimate = this.findBestEstimate();
			if (estimate != null) {
				source.sendFeedback(this.estimateComponent(estimate));
				if (this.thirdEyeEnabled() && measured == 2) {
					this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.throw_third");
				} else if (this.thirdEyeEnabled() && measured >= 3
						&& estimate.errorBlocks > this.refinementErrorThresholdBlocks()) {
					this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.above_three",
							formatThreshold(this.refinementErrorThresholdBlocks()));
				}
			} else {
				this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.no_geometry",
						this.minimumThrowSeparation());
			}
		} else if (measured == 1) {
			this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.throw_second",
					this.minimumThrowSeparation());
		}

		if (awaitingConfirmation) {
			this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.awaiting_line");
		}
		if (inFlight > 0) {
			this.sendKey(source, ChatFormatting.GRAY, "eye2find.status.waiting");
		}
	}

	// ------------------------------------------------------------------
	// Capture and triangulation
	// ------------------------------------------------------------------

	private void finishCapture(ActiveCapture capture) {
		// Any newly observed flight supersedes an older close-throw offer.
		this.pendingConfirmation = null;

		TrajectoryTracker tracker = capture.tracker;
		Fit fit = tracker.fit();
		if (fit == null || fit.points() < this.minimumFlightPoints()
				|| fit.maxDistance() < this.minimumUsableFlightBlocks()) {
			this.chatKey(ChatFormatting.RED, "eye2find.chat.unreadable");
			return;
		}

		Ray ray = new Ray(tracker.originX(), tracker.originZ(), fit.dirX(), fit.dirZ(), fit.angularSigmaRadians());
		CloseMatch close = this.findTooClose(ray);
		if (close != null) {
			if (this.confirmCloseThrows()) {
				this.offerCountConfirmation(ray, fit, close);
			} else {
				this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.close_ignored", close.eye.number,
						formatDecimal(close.distance), this.minimumThrowSeparation());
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

		Eye2FindClient.LOGGER.debug("Eye {}{}: origin=({}, {}) angle={}°, scatter={}°, sigma={} rad, points={}, distance={}",
				record.number, forced ? " (confirmed)" : "", ray.originX(), ray.originZ(),
				formatBearing(fit.bearingDegrees()), formatDecimal(fit.angularScatterDegrees()),
				fit.angularSigmaRadians(), fit.points(), fit.maxDistance());

		// The only routine per-eye feedback: its registered position and measured angle.
		int precision = Eye2FindConfig.get().coordinatePrecision();
		this.chatComponent(ChatComponents.registered(record.number,
				ChatComponents.formatCoordinate(ray.originX(), precision),
				ChatComponents.formatCoordinate(ray.originZ(), precision),
				formatBearing(fit.bearingDegrees())));

		if (this.throwsThisSearch.size() == 1) {
			return;
		}

		Candidate best = this.findBestEstimate();
		if (best != null) {
			this.chatComponent(this.estimateComponent(best));
			boolean thirdEye = this.thirdEyeEnabled();
			int maxEyes = Eye2FindConfig.get().maxEyesPerSearch();
			if (!thirdEye || (this.throwsThisSearch.size() >= 3
					&& best.errorBlocks <= this.refinementErrorThresholdBlocks())
					|| (maxEyes > 0 && this.throwsThisSearch.size() >= maxEyes)) {
				this.clearSearch();
			}
			return;
		}

		this.announceGuidance(record);
		int maxEyes = Eye2FindConfig.get().maxEyesPerSearch();
		if (maxEyes > 0 && this.throwsThisSearch.size() >= maxEyes) {
			this.clearSearch();
			return;
		}
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.clearSearch();
		}
	}

	/**
	 * Evaluates every usable pair and, with three or more throws, also the joint
	 * least-squares fit. The lowest error margin wins. All accepted throws are kept while
	 * refining; a confirmed close throw is allowed to pair below the configured minimum.
	 */
	private Candidate findBestEstimate() {
		Candidate best = null;
		for (int i = 0; i < this.throwsThisSearch.size(); i++) {
			for (int j = i + 1; j < this.throwsThisSearch.size(); j++) {
				SolveResult result = this.solvePair(this.throwsThisSearch.get(i), this.throwsThisSearch.get(j));
				if (!result.ok()) {
					continue;
				}
				Estimate estimate = result.estimate();
				Candidate candidate = new Candidate(estimate.x(), estimate.z(), estimate.estimatedErrorBlocks());
				if (best == null || candidate.errorBlocks < best.errorBlocks) {
					best = candidate;
				}
			}
		}

		if (this.useMultiRaySolver() && this.throwsThisSearch.size() >= this.multiRayMinEyes()) {
			List<Ray> rays = new ArrayList<>(this.throwsThisSearch.size());
			for (ThrowRecord record : this.throwsThisSearch) {
				rays.add(record.ray);
			}
			MultiRaySolver.Result ensemble = MultiRaySolver.solve(rays);
			if (ensemble.ok()) {
				Candidate candidate = new Candidate(ensemble.estimate().x(), ensemble.estimate().z(),
						ensemble.estimate().estimatedErrorBlocks());
				if (best == null || candidate.errorBlocks < best.errorBlocks) {
					best = candidate;
				}
			}
		}

		return best;
	}

	private SolveResult solvePair(ThrowRecord first, ThrowRecord second) {
		double minimumSeparation = first.forced || second.forced ? 0.0 : this.minimumThrowSeparation();
		return StrongholdSolver.solve(first.ray, second.ray, minimumSeparation, this.minimumRayAngleDegrees());
	}

	/**
	 * Finds the nearest registered eye if this throw is below the configured minimum
	 * horizontal separation from it.
	 */
	private CloseMatch findTooClose(Ray ray) {
		int minimumSeparation = this.minimumThrowSeparation();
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
	 * configured minimum). Throws at or below 10 blocks get a stronger warning.
	 */
	private void offerCountConfirmation(Ray ray, Fit fit, CloseMatch close) {
		this.confirmationToken++;
		int token = this.confirmationToken;
		this.pendingConfirmation = new PendingConfirmation(token, this.generation, ray, fit);
		this.lastActivityTick = this.clientTick;

		boolean veryClose = close.distance <= this.veryCloseWarningBlocks();
		String key = veryClose ? "eye2find.chat.very_close" : "eye2find.chat.too_close";
		ChatFormatting color = veryClose ? ChatFormatting.RED : ChatFormatting.YELLOW;
		Component body = ChatComponents.translate(key, close.eye.number,
				formatDecimal(close.distance), this.minimumThrowSeparation());

		this.chatComponent(ChatComponents.prefix(body, color)
				.append(ChatComponents.countAction(token, this.nextThrowNumber)));
	}

	/**
	 * Short explanation when no pair can be intersected yet.
	 */
	private void announceGuidance(ThrowRecord record) {
		EnumSet<Status> failures = EnumSet.noneOf(Status.class);
		double largestTooCloseSeparation = -1.0;
		ThrowRecord closestTooClose = null;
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
			if (result.status() == Status.TOO_CLOSE && result.separation() > largestTooCloseSeparation) {
				largestTooCloseSeparation = result.separation();
				closestTooClose = previous;
			} else if (result.status() == Status.NEARLY_PARALLEL && result.rayAngleDegrees() > widestParallelAngle) {
				widestParallelAngle = result.rayAngleDegrees();
			}
		}

		if (failures.size() == 1 && failures.contains(Status.TOO_CLOSE)) {
			Component partner = closestTooClose == null
					? ChatComponents.translate("eye2find.chat.guidance.previous")
					: ChatComponents.translate("eye2find.chat.guidance.eye", closestTooClose.number);
			int distance = Math.max(1, (int) Math.floor(largestTooCloseSeparation));
			this.chatComponent(ChatComponents.prefix(ChatComponents.translate(
					"eye2find.chat.guidance.too_close", partner, distance,
					this.minimumThrowSeparation()), ChatFormatting.YELLOW));
			return;
		}

		if (failures.size() == 1 && failures.contains(Status.NEARLY_PARALLEL)) {
			this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.parallel",
					formatDecimal(widestParallelAngle), this.minimumThrowSeparation());
			return;
		}

		if (failures.size() == 1 && failures.contains(Status.INTERSECTION_BEHIND)) {
			this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.behind");
			return;
		}

		this.chatKey(ChatFormatting.YELLOW, "eye2find.chat.guidance.no_geometry",
				this.minimumThrowSeparation());
	}

	// ------------------------------------------------------------------
	// Chat components
	// ------------------------------------------------------------------

	private void chatKey(ChatFormatting color, String translationKey, Object... args) {
		this.chatComponent(ChatComponents.line(color, translationKey, args));
	}

	private void chatComponent(Component component) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			player.displayClientMessage(component, false);
		}
	}

	private void sendKey(FabricClientCommandSource source, ChatFormatting color,
			String translationKey, Object... args) {
		source.sendFeedback(ChatComponents.line(color, translationKey, args));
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

	private static String currentLanguage() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && minecraft.options != null && minecraft.options.languageCode != null) {
			return minecraft.options.languageCode;
		}
		return "en_us";
	}

	// ------------------------------------------------------------------
	// Config accessors (read live so edits apply to the next throw)
	// ------------------------------------------------------------------

	private boolean thirdEyeEnabled() {
		return Eye2FindConfig.get().thirdEyeEnabled();
	}

	private boolean resetOnDimensionChange() {
		return Eye2FindConfig.get().resetOnDimensionChange();
	}

	private boolean confirmCloseThrows() {
		return Eye2FindConfig.get().confirmCloseThrows();
	}

	private int captureTicks() {
		return Eye2FindConfig.get().captureTicks();
	}

	private int minimumFlightPoints() {
		return Eye2FindConfig.get().minimumFlightPoints();
	}

	private int earlyReturnTicks() {
		return Eye2FindConfig.get().earlyReturnTicks();
	}

	private double minimumUsableFlightBlocks() {
		return Eye2FindConfig.get().minimumUsableFlightBlocks();
	}

	private double veryCloseWarningBlocks() {
		return Eye2FindConfig.get().veryCloseWarningBlocks();
	}

	private double refinementErrorThresholdBlocks() {
		return Eye2FindConfig.get().refinementErrorThresholdBlocks();
	}

	private boolean useMultiRaySolver() {
		return Eye2FindConfig.get().useMultiRaySolver();
	}

	private int multiRayMinEyes() {
		return Eye2FindConfig.get().multiRayMinEyes();
	}

	private double matchRadiusBlocks() {
		return Eye2FindConfig.get().matchRadiusBlocks();
	}

	private int minimumThrowSeparation() {
		return Eye2FindConfig.get().minimumThrowSeparation();
	}

	private double minimumRayAngleDegrees() {
		return Eye2FindConfig.get().minimumRayAngleDegrees();
	}

	private long idleResetTicks() {
		return Eye2FindConfig.get().idleResetSeconds() * TICKS_PER_SECOND;
	}

	private Component estimateComponent(Candidate estimate) {
		Eye2FindConfig config = Eye2FindConfig.get();
		ChatComponents.Display display = new ChatComponents.Display(
				config.showNetherCoordinates(), config.netherCoordinateDivisor(),
				config.coordinatePrecision(), config.clickToCopy());
		return ChatComponents.estimate(estimate.x, estimate.z, estimate.errorBlocks,
				currentLanguage(), display);
	}

	// ------------------------------------------------------------------
	// Pending eye matching and helpers
	// ------------------------------------------------------------------

	private PendingThrow takeMatchingPending(ClientLevel level, EyeOfEnder eye) {
		PendingThrow best = null;
		double bestDistance = this.matchRadiusBlocks();
		for (PendingThrow candidate : this.pending) {
			if (candidate.level != level || this.clientTick - candidate.tick > PENDING_TIMEOUT_TICKS) {
				continue;
			}
			double distance = Math.hypot(eye.getX() - candidate.x, eye.getZ() - candidate.z);
			if (distance <= bestDistance) {
				best = candidate;
				bestDistance = distance;
			}
		}
		if (best != null) {
			this.pending.remove(best);
		}
		return best;
	}

	private void expirePending() {
		while (!this.pending.isEmpty() && this.clientTick - this.pending.peekFirst().tick > PENDING_TIMEOUT_TICKS) {
			this.pending.pollFirst();
		}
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
	}

	private void clearSearch() {
		this.generation++;
		this.pending.clear();
		this.active.clear();
		this.throwsThisSearch.clear();
		this.pendingConfirmation = null;
		this.nextThrowNumber = 1;
		this.lastActivityTick = Long.MIN_VALUE;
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
		private final ClientLevel level;
		private final long tick;
		private final double x;
		private final double z;

		private PendingThrow(ClientLevel level, long tick, double x, double z) {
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
