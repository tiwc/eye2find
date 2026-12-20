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
	/** An eye may spawn a little from where the client predicted the use. */
	private static final double MATCH_RADIUS_BLOCKS = 6.0;
	/** A flight shorter than this lacks enough angular information to trust. */
	private static final double MIN_USABLE_FLIGHT_BLOCKS = 0.5;
	/** The error margin (blocks) at which a three-or-more-eye search is complete. */
	private static final double REFINE_ERROR_THRESHOLD_BLOCKS = 3.0;
	/** At or below this spacing, a close-throw warning uses stronger wording. */
	private static final double VERY_CLOSE_WARNING_BLOCKS = 10.0;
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
			this.clearSearch();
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
					|| (capture.tracker.isReturning() && capture.age >= 6);
			if (!ready) {
				continue;
			}

			this.active.remove(capture);
			try {
				this.finishCapture(capture);
			} catch (RuntimeException exception) {
				Eye2FindClient.LOGGER.error("Failed to process an Eye of Ender flight", exception);
				this.chat("Something went wrong measuring that eye; throw another.", ChatFormatting.RED);
			}
		}
	}

	// ------------------------------------------------------------------
	// Commands
	// ------------------------------------------------------------------

	public void resetByCommand(FabricClientCommandSource source) {
		this.clearSearch();
		this.send(source, "Search cleared. Throw an Eye of Ender to start again.", ChatFormatting.GREEN);
	}

	/**
	 * Executed by clicking {@code [Count it]} on a close-throw warning. The token makes sure
	 * a stale chat link cannot count a different throw or a throw from a finished search.
	 */
	public void confirmByCommand(int token, FabricClientCommandSource source) {
		PendingConfirmation confirmation = this.pendingConfirmation;
		if (confirmation == null || confirmation.token != token || confirmation.generation != this.generation) {
			this.send(source, "That throw confirmation has expired.", ChatFormatting.YELLOW);
			return;
		}
		if (!this.thirdEyeEnabled() && this.throwsThisSearch.size() >= 2) {
			this.pendingConfirmation = null;
			this.send(source, "Third-eye refinement is disabled in the config.", ChatFormatting.YELLOW);
			return;
		}

		this.pendingConfirmation = null;
		this.acceptThrow(confirmation.ray, confirmation.fit, true);
	}

	public void sendHelp(FabricClientCommandSource source) {
		this.send(source, "Eye2Find — throw two Eyes of Ender from different spots (at least 16 blocks apart; 30+ sideways is best).", ChatFormatting.AQUA);
		this.send(source, "Each counted eye logs X, Z and angle. Once two are counted, chat shows a click-to-copy estimate and an error margin.", ChatFormatting.WHITE);
		this.send(source, "Any throw closer than the minimum to a registered eye needs [Count it] in chat. If the margin is still above ±3 once three eyes are counted, keep throwing; all counted eyes stay in the estimate.", ChatFormatting.WHITE);
		this.send(source, "Three or more eyes with a margin of ±3 or less complete the search. Commands: /eye2find status | reset | help (alias /e2f).", ChatFormatting.GRAY);
		this.send(source, "Settings: config/eye2find-client.toml (or the Configured mod menu).", ChatFormatting.GRAY);
	}

	public void sendStatus(FabricClientCommandSource source) {
		int measured = this.throwsThisSearch.size();
		int inFlight = this.active.size() + this.pending.size();
		boolean awaitingConfirmation = this.pendingConfirmation != null;
		if (measured == 0 && inFlight == 0 && !awaitingConfirmation) {
			this.send(source, "No search in progress. Throw an Eye of Ender to begin.", ChatFormatting.GRAY);
			return;
		}

		StringBuilder summary = new StringBuilder("Search: ").append(measured)
				.append(measured == 1 ? " eye" : " eyes").append(" measured");
		if (inFlight > 0) {
			summary.append(", ").append(inFlight).append(" in flight");
		}
		if (awaitingConfirmation) {
			summary.append(", 1 awaiting confirmation");
		}
		this.send(source, summary.append('.').toString(), ChatFormatting.AQUA);

		for (ThrowRecord record : this.throwsThisSearch) {
			this.send(source, "  Eye " + record.number + ": X " + Math.round(record.ray.originX())
					+ ", Z " + Math.round(record.ray.originZ())
					+ ", angle " + formatBearing(record.fit.bearingDegrees()) + "°"
					+ (record.forced ? " (confirmed)" : ""), ChatFormatting.WHITE);
		}

		if (measured >= 2) {
			Candidate estimate = this.findBestEstimate();
			if (estimate != null) {
				source.sendFeedback(ChatComponents.estimate(Math.round(estimate.x), Math.round(estimate.z),
						estimate.errorBlocks));
				if (this.thirdEyeEnabled() && measured == 2) {
					this.send(source, "Throw a third eye to refine.", ChatFormatting.GRAY);
				} else if (this.thirdEyeEnabled() && measured >= 3
						&& estimate.errorBlocks > REFINE_ERROR_THRESHOLD_BLOCKS) {
					this.send(source, "The margin is above ±3 — throw more eyes to refine, or /eye2find reset.",
							ChatFormatting.GRAY);
				}
			} else {
				this.send(source, "No usable geometry yet; move at least " + this.minimumThrowSeparation()
						+ " blocks sideways and try another eye.", ChatFormatting.GRAY);
			}
		} else if (measured == 1) {
			this.send(source, "Throw a second eye at least " + this.minimumThrowSeparation()
					+ " blocks away (sideways is best).", ChatFormatting.GRAY);
		}

		if (awaitingConfirmation) {
			this.send(source, "One too-close throw is waiting for [Count it] in chat.", ChatFormatting.GRAY);
		}
		if (inFlight > 0) {
			this.send(source, "Waiting for an eye's flight to be measured...", ChatFormatting.GRAY);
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
		if (fit == null || fit.points() < 2 || fit.maxDistance() < MIN_USABLE_FLIGHT_BLOCKS) {
			this.chat("Couldn't read that eye's flight; throw another.", ChatFormatting.RED);
			return;
		}

		Ray ray = new Ray(tracker.originX(), tracker.originZ(), fit.dirX(), fit.dirZ(), fit.angularSigmaRadians());
		CloseMatch close = this.findTooClose(ray);
		if (close != null) {
			this.offerCountConfirmation(ray, fit, close);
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
		this.chat("Eye " + record.number + " registered — X " + Math.round(ray.originX())
				+ ", Z " + Math.round(ray.originZ())
				+ ", angle " + formatBearing(fit.bearingDegrees()) + "°.", ChatFormatting.AQUA);

		if (this.throwsThisSearch.size() == 1) {
			return;
		}

		Candidate best = this.findBestEstimate();
		if (best != null) {
			this.chatComponent(ChatComponents.estimate(Math.round(best.x), Math.round(best.z), best.errorBlocks));
			boolean thirdEye = this.thirdEyeEnabled();
			if (!thirdEye || (this.throwsThisSearch.size() >= 3
					&& best.errorBlocks <= REFINE_ERROR_THRESHOLD_BLOCKS)) {
				this.clearSearch();
			}
			return;
		}

		this.announceGuidance(record);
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

		if (this.throwsThisSearch.size() >= 3) {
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

		boolean veryClose = close.distance <= VERY_CLOSE_WARNING_BLOCKS;
		String lead = veryClose ? "Very close to eye #" : "Too close to eye #";
		String body = lead + close.eye.number + " (" + formatDecimal(close.distance)
				+ " blocks; minimum " + this.minimumThrowSeparation() + "). ";
		ChatFormatting color = veryClose ? ChatFormatting.RED : ChatFormatting.YELLOW;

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
			String partner = closestTooClose == null ? "the previous throw" : "eye #" + closestTooClose.number;
			int distance = Math.max(1, (int) Math.floor(largestTooCloseSeparation));
			this.chat("Too close to " + partner + " (" + distance + (distance == 1 ? " block" : " blocks")
					+ "); need at least " + this.minimumThrowSeparation() + " blocks apart.", ChatFormatting.YELLOW);
			return;
		}

		if (failures.size() == 1 && failures.contains(Status.NEARLY_PARALLEL)) {
			this.chat("Bearings too close to parallel (" + formatDecimal(widestParallelAngle)
					+ "°); move at least " + this.minimumThrowSeparation()
					+ " blocks sideways and try again.", ChatFormatting.YELLOW);
			return;
		}

		if (failures.size() == 1 && failures.contains(Status.INTERSECTION_BEHIND)) {
			this.chat("Eyes don't point to a common spot; make sure all throws aim at the same stronghold.",
					ChatFormatting.YELLOW);
			return;
		}

		this.chat("No usable geometry yet; move at least " + this.minimumThrowSeparation()
				+ " blocks sideways and throw another eye.", ChatFormatting.YELLOW);
	}

	// ------------------------------------------------------------------
	// Chat components
	// ------------------------------------------------------------------

	private void chat(String body, ChatFormatting color) {
		this.chatComponent(ChatComponents.prefix(body, color));
	}

	private void chatComponent(Component component) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			player.displayClientMessage(component, false);
		}
	}

	private void send(FabricClientCommandSource source, String body, ChatFormatting color) {
		source.sendFeedback(ChatComponents.prefix(body, color));
	}

	private static String formatBearing(double bearing) {
		int value = (int) Math.round(bearing) % 360;
		return Integer.toString(value);
	}

	private static String formatDecimal(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	// ------------------------------------------------------------------
	// Config accessors (read live so edits apply to the next throw)
	// ------------------------------------------------------------------

	private boolean thirdEyeEnabled() {
		return Eye2FindConfig.CLIENT.general.enableThirdEye.get();
	}

	private int captureTicks() {
		return Eye2FindConfig.CLIENT.capture.captureTicks.get();
	}

	private int minimumThrowSeparation() {
		return Eye2FindConfig.CLIENT.solver.minimumThrowSeparation.get();
	}

	private double minimumRayAngleDegrees() {
		return Eye2FindConfig.CLIENT.solver.minimumRayAngleDegrees.get();
	}

	private long idleResetTicks() {
		return Eye2FindConfig.CLIENT.general.idleResetSeconds.get() * TICKS_PER_SECOND;
	}

	// ------------------------------------------------------------------
	// Pending eye matching and helpers
	// ------------------------------------------------------------------

	private PendingThrow takeMatchingPending(ClientLevel level, EyeOfEnder eye) {
		PendingThrow best = null;
		double bestDistance = MATCH_RADIUS_BLOCKS;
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

	private void clearSearch() {
		this.generation++;
		this.pending.clear();
		this.active.clear();
		this.throwsThisSearch.clear();
		this.pendingConfirmation = null;
		this.nextThrowNumber = 1;
		this.lastActivityTick = Long.MIN_VALUE;
	}

	private record Candidate(double x, double z, double errorBlocks) {
	}

	private record CloseMatch(ThrowRecord eye, double distance) {
	}

	private record PendingThrow(ClientLevel level, long tick, double x, double z) {
	}

	private record PendingConfirmation(int token, int generation, Ray ray, Fit fit) {
	}

	private record ThrowRecord(int number, Ray ray, Fit fit, boolean forced) {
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
