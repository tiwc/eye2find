package dev.eye2find.config;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Eye2Find's self-contained client config. No config library is required.
 *
 * <p>The file is <code>config/eye2find-client.toml</code>, with grouped sections and
 * comments. Values are read by the client session on demand. A small file-stat check lets
 * raw edits apply on the next throw. The settings list and accessors are public so other
 * ports can expose the same options through an optional in-game editor.
 *
 * <p>This class deliberately sticks to Java 8 APIs so the 1.16 ports share the same store.
 */
public final class Eye2FindConfig {
	public static final String MOD_ID = "eye2find";
	public static final String FILE_NAME = "eye2find-client.toml";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID + "/config");

	private static final List<String> SECTIONS = Collections.unmodifiableList(
			Arrays.asList("general", "solver", "capture", "display"));
	private static final Map<String, String> SECTION_COMMENTS;
	static {
		Map<String, String> comments = new HashMap<>();
		comments.put("general", "General Eye2Find behavior.");
		comments.put("solver", "Triangulation and completion thresholds.");
		comments.put("capture", "Eye of Ender flight measurement.");
		comments.put("display", "Chat output and coordinate display.");
		SECTION_COMMENTS = Collections.unmodifiableMap(comments);
	}

	private static volatile Eye2FindConfig instance;

	// General
	public final Setting<Boolean> enableThirdEye;
	public final Setting<Integer> idleResetSeconds;
	public final Setting<Boolean> resetOnDimensionChange;
	public final Setting<Boolean> confirmCloseThrows;
	public final Setting<Integer> maxEyesPerSearch;
	// Solver
	public final Setting<Integer> minimumThrowSeparation;
	public final Setting<Double> minimumRayAngleDegrees;
	public final Setting<Double> refinementErrorThresholdBlocks;
	public final Setting<Boolean> useMultiRaySolver;
	public final Setting<Integer> multiRayMinEyes;
	public final Setting<Double> minimumUsableFlightBlocks;
	public final Setting<Double> veryCloseWarningBlocks;
	// Capture
	public final Setting<Integer> captureTicks;
	public final Setting<Integer> minimumFlightPoints;
	public final Setting<Integer> earlyReturnTicks;
	public final Setting<Double> matchRadiusBlocks;
	// Display
	public final Setting<Boolean> showNetherCoordinates;
	public final Setting<Double> netherCoordinateDivisor;
	public final Setting<Integer> coordinatePrecision;
	public final Setting<Boolean> clickToCopy;
	public final Setting<Boolean> createWaypoints;
	public final Setting<Double> waypointMergeRadiusBlocks;

	private final List<Setting<?>> settings;
	private final Path file;
	private long lastModified = Long.MIN_VALUE;
	private long lastSize = -1L;

	/**
	 * The shared client instance. The first call loads (or creates) the config from the
	 * Fabric config directory.
	 */
	public static Eye2FindConfig get() {
		Eye2FindConfig result = instance;
		if (result == null) {
			synchronized (Eye2FindConfig.class) {
				result = instance;
				if (result == null) {
					result = load(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
					instance = result;
				}
			}
		}
		return result;
	}

	/** Loads the config from an explicit path. Missing or invalid values are corrected. */
	public static Eye2FindConfig load(Path file) {
		Eye2FindConfig config = new Eye2FindConfig(file);
		config.reloadFromDisk();
		return config;
	}

	private Eye2FindConfig(Path file) {
		this.file = file;

		this.enableThirdEye = new Setting<>("general", "enable_third_eye", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Allow an optional third eye, and further throws while the error margin is above the refinement threshold.");
		this.idleResetSeconds = new Setting<>("general", "idle_reset_seconds", ValueKind.INTEGER,
				300, 0, 3600,
				"Start a new search after this many seconds without a throw. Set to 0 to disable the idle reset.");
		this.resetOnDimensionChange = new Setting<>("general", "reset_on_dimension_change", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Start a new search when the world or dimension changes. In-flight eye captures are discarded either way.");
		this.confirmCloseThrows = new Setting<>("general", "confirm_close_throws", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Offer a clickable confirmation for throws too close to a registered eye. If false, those throws are ignored.");
		this.maxEyesPerSearch = new Setting<>("general", "max_eyes_per_search", ValueKind.INTEGER,
				0, 0, 32,
				"Stop and clear the search after this many accepted eyes. 0 means unlimited.");

		this.minimumThrowSeparation = new Setting<>("solver", "minimum_throw_separation", ValueKind.INTEGER,
				16, 4, 64,
				"Minimum horizontal distance in blocks between a new throw and every registered eye. Closer throws need click-to-confirm.");
		this.minimumRayAngleDegrees = new Setting<>("solver", "minimum_ray_angle_degrees", ValueKind.DOUBLE,
				0.35, 0.05, 10.0,
				"Minimum acute angle between two bearings for a two-eye estimate.");
		this.refinementErrorThresholdBlocks = new Setting<>("solver", "refinement_error_threshold_blocks",
				ValueKind.DOUBLE, 3.0, 0.5, 32.0,
				"With third-eye refinement on, the search completes once at least three accepted eyes give an error margin at or below this many blocks.");
		this.useMultiRaySolver = new Setting<>("solver", "use_multi_ray_solver", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Prefer the robust joint least-squares fit once enough accepted eyes form a consensus. Without a consensus the lowest-margin pair still wins.");
		this.multiRayMinEyes = new Setting<>("solver", "multi_ray_min_eyes", ValueKind.INTEGER,
				3, 3, 8,
				"Minimum number of accepted eyes before the joint multi-ray fit is considered.");
		this.minimumUsableFlightBlocks = new Setting<>("solver", "minimum_usable_flight_blocks", ValueKind.DOUBLE,
				0.5, 0.1, 10.0,
				"A flight shorter than this many blocks is rejected as unreadable.");
		this.veryCloseWarningBlocks = new Setting<>("solver", "very_close_warning_blocks", ValueKind.DOUBLE,
				10.0, 0.0, 64.0,
				"At or below this distance from a registered eye, a close-throw warning uses the stronger 'Very close' wording.");

		this.captureTicks = new Setting<>("capture", "capture_ticks", ValueKind.INTEGER,
				28, 8, 80,
				"Ticks to follow an eye before fitting its bearing. Higher is more precise but delays chat.");
		this.minimumFlightPoints = new Setting<>("capture", "minimum_flight_points", ValueKind.INTEGER,
				2, 2, 8,
				"Minimum number of outbound flight points required to fit a bearing.");
		this.earlyReturnTicks = new Setting<>("capture", "early_return_ticks", ValueKind.INTEGER,
				6, 2, 40,
				"Finish a capture early once the eye is visibly returning and has been tracked for this many ticks.");
		this.matchRadiusBlocks = new Setting<>("capture", "match_radius_blocks", ValueKind.DOUBLE,
				6.0, 1.0, 16.0,
				"How far from your launch position a new Eye of Ender may spawn and still be matched to your throw.");

		this.showNetherCoordinates = new Setting<>("display", "show_nether_coordinates", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Show Nether portal coordinates alongside the stronghold estimate. Click the Nether coordinates to copy them.");
		this.netherCoordinateDivisor = new Setting<>("display", "nether_coordinate_divisor", ValueKind.DOUBLE,
				8.0, 1.0, 64.0,
				"Divide Overworld X/Z by this value for the Nether coordinates. The vanilla Nether ratio is 8.");
		this.coordinatePrecision = new Setting<>("display", "coordinate_precision", ValueKind.INTEGER,
				0, 0, 2,
				"Decimal places shown and copied for coordinates. 0 rounds to whole blocks.");
		this.clickToCopy = new Setting<>("display", "click_to_copy", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"Make the estimate coordinates clickable copies. If false, coordinates are plain text.");
		this.createWaypoints = new Setting<>("display", "create_waypoints", ValueKind.BOOLEAN,
				Boolean.TRUE, null, null,
				"When false, Eye2Find never creates or updates waypoints, either automatically or with /eye2find waypoint. Otherwise Eye2Find creates or updates its own stronghold waypoint in JourneyMap or Xaero's Minimap (also shown on Xaero's World Map when installed).");
		this.waypointMergeRadiusBlocks = new Setting<>("display", "waypoint_merge_radius_blocks", ValueKind.DOUBLE,
				64.0, 8.0, 512.0,
				"Estimates within this many blocks in the same dimension update the same stronghold waypoint; farther estimates create a new waypoint for a different stronghold.");

		this.settings = Collections.unmodifiableList(Arrays.asList(
				this.enableThirdEye, this.idleResetSeconds, this.resetOnDimensionChange,
				this.confirmCloseThrows, this.maxEyesPerSearch,
				this.minimumThrowSeparation, this.minimumRayAngleDegrees, this.refinementErrorThresholdBlocks,
				this.useMultiRaySolver, this.multiRayMinEyes, this.minimumUsableFlightBlocks,
				this.veryCloseWarningBlocks,
				this.captureTicks, this.minimumFlightPoints, this.earlyReturnTicks, this.matchRadiusBlocks,
				this.showNetherCoordinates, this.netherCoordinateDivisor, this.coordinatePrecision,
				this.clickToCopy, this.createWaypoints, this.waypointMergeRadiusBlocks));
	}

	// ------------------------------------------------------------------
	// Accessors used by the client session
	// ------------------------------------------------------------------

	public boolean thirdEyeEnabled() {
		return this.enableThirdEye.get();
	}

	public int idleResetSeconds() {
		return this.idleResetSeconds.get();
	}

	public boolean resetOnDimensionChange() {
		return this.resetOnDimensionChange.get();
	}

	public boolean confirmCloseThrows() {
		return this.confirmCloseThrows.get();
	}

	public int maxEyesPerSearch() {
		return this.maxEyesPerSearch.get();
	}

	public int minimumThrowSeparation() {
		return this.minimumThrowSeparation.get();
	}

	public double minimumRayAngleDegrees() {
		return this.minimumRayAngleDegrees.get();
	}

	public double refinementErrorThresholdBlocks() {
		return this.refinementErrorThresholdBlocks.get();
	}

	public boolean useMultiRaySolver() {
		return this.useMultiRaySolver.get();
	}

	public int multiRayMinEyes() {
		return this.multiRayMinEyes.get();
	}

	public double minimumUsableFlightBlocks() {
		return this.minimumUsableFlightBlocks.get();
	}

	public double veryCloseWarningBlocks() {
		return this.veryCloseWarningBlocks.get();
	}

	public int captureTicks() {
		return this.captureTicks.get();
	}

	public int minimumFlightPoints() {
		return this.minimumFlightPoints.get();
	}

	public int earlyReturnTicks() {
		return this.earlyReturnTicks.get();
	}

	public double matchRadiusBlocks() {
		return this.matchRadiusBlocks.get();
	}

	public boolean showNetherCoordinates() {
		return this.showNetherCoordinates.get();
	}

	public double netherCoordinateDivisor() {
		return this.netherCoordinateDivisor.get();
	}

	public int coordinatePrecision() {
		return this.coordinatePrecision.get();
	}

	public boolean clickToCopy() {
		return this.clickToCopy.get();
	}

	public boolean createWaypoints() {
		return this.createWaypoints.get();
	}

	public double waypointMergeRadiusBlocks() {
		return this.waypointMergeRadiusBlocks.get();
	}

	// ------------------------------------------------------------------
	// Accessors used by tests and optional config providers
	// ------------------------------------------------------------------

	public List<Setting<?>> settings() {
		return this.settings;
	}

	public List<Setting<?>> settingsIn(String section) {
		List<Setting<?>> result = new ArrayList<>();
		for (Setting<?> setting : this.settings) {
			if (setting.section.equals(section)) {
				result.add(setting);
			}
		}
		return Collections.unmodifiableList(result);
	}

	public List<String> sections() {
		return SECTIONS;
	}

	/**
	 * Finds a setting by its bare key ({@code create_waypoints}) or full path
	 * ({@code display.create_waypoints}), case-insensitively.
	 */
	public Setting<?> findSetting(String query) {
		if (query == null) {
			return null;
		}
		String normalized = query.trim().toLowerCase(Locale.ROOT);
		if (normalized.isEmpty()) {
			return null;
		}
		for (Setting<?> setting : this.settings) {
			if (setting.path().equals(normalized) || setting.key().equals(normalized)) {
				return setting;
			}
		}
		return null;
	}

	/**
	 * Sets a setting from a command-line value, validating its type and range and then
	 * normalizing dependent settings. The caller is responsible for saving.
	 */
	public Setting<?> setSettingFromCommand(String query, String raw) {
		Setting<?> setting = this.findSetting(query);
		if (setting == null) {
			throw new IllegalArgumentException("Unknown setting: " + query);
		}
		setting.setFromCommand(raw);
		this.normalizeCrossField();
		return setting;
	}

	public String sectionComment(String section) {
		return SECTION_COMMENTS.getOrDefault(section, "");
	}

	public String fileName() {
		return this.file.getFileName().toString();
	}

	public boolean isChanged() {
		for (Setting<?> setting : this.settings) {
			if (!setting.isDefault()) {
				return true;
			}
		}
		return false;
	}

	public void resetToDefaults() {
		for (Setting<?> setting : this.settings) {
			setting.reset();
		}
	}

	public void saveQuietly() {
		try {
			this.save();
		} catch (IOException exception) {
			LOGGER.warn("Failed to save {}", this.file, exception);
		}
	}

	// ------------------------------------------------------------------
	// Disk I/O
	// ------------------------------------------------------------------

	/** Re-reads the file if its modification time or size changed since the last read. */
	public synchronized void reloadIfChanged() {
		try {
			if (!Files.exists(this.file)) {
				this.reloadFromDisk();
				return;
			}
			long modified = Files.getLastModifiedTime(this.file).toMillis();
			long size = Files.size(this.file);
			if (modified != this.lastModified || size != this.lastSize) {
				this.reloadFromDisk();
			}
		} catch (IOException exception) {
			LOGGER.warn("Failed to check {}", this.file, exception);
		}
	}

	public synchronized void save() throws IOException {
		Path absolute = this.file.toAbsolutePath();
		Path parent = absolute.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Path temporary = absolute.resolveSibling(absolute.getFileName() + ".tmp");
		Files.write(temporary, this.render().getBytes(StandardCharsets.UTF_8));
		try {
			Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException exception) {
			Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
		}
		this.lastModified = Files.getLastModifiedTime(absolute).toMillis();
		this.lastSize = Files.size(absolute);
	}

	private void reloadFromDisk() {
		boolean corrected = false;
		Map<String, String> values = new LinkedHashMap<>();
		if (Files.exists(this.file)) {
			try {
				values = parse(Files.readAllLines(this.file, StandardCharsets.UTF_8));
			} catch (IOException exception) {
				LOGGER.warn("Failed to read {}; using defaults", this.file, exception);
				corrected = true;
			}
		} else {
			corrected = true;
		}

		for (Setting<?> setting : this.settings) {
			setting.reset();
			String raw = values.get(setting.path());
			if (raw == null) {
				corrected = true;
				continue;
			}
			try {
				setting.setFromString(raw);
			} catch (RuntimeException exception) {
				LOGGER.warn("Invalid value '{}' for {} in {}; using default {}", raw, setting.path(),
						this.file, setting.formatValue(setting.defaultValue));
				setting.reset();
				corrected = true;
			}
		}
		if (this.normalizeCrossField()) {
			corrected = true;
		}

		if (corrected) {
			this.saveQuietly();
		} else {
			try {
				this.lastModified = Files.getLastModifiedTime(this.file).toMillis();
				this.lastSize = Files.size(this.file);
			} catch (IOException exception) {
				LOGGER.warn("Failed to stat {}", this.file, exception);
			}
		}
	}

	/**
	 * Clamps dependent settings that cannot work together. Called during load so raw
	 * edits and old config files are normalized before use.
	 */
	public boolean normalizeCrossField() {
		boolean changed = false;
		int capture = this.captureTicks.get();

		if (this.minimumFlightPoints.get() > capture) {
			int before = this.minimumFlightPoints.get();
			this.minimumFlightPoints.set(capture);
			LOGGER.info("Normalized minimum_flight_points from {} to {} (capture_ticks is {})",
					before, capture, capture);
			changed = true;
		}
		if (this.earlyReturnTicks.get() > capture) {
			int before = this.earlyReturnTicks.get();
			this.earlyReturnTicks.set(capture);
			LOGGER.info("Normalized early_return_ticks from {} to {} (capture_ticks is {})",
					before, capture, capture);
			changed = true;
		}
		if (this.earlyReturnTicks.get() < this.minimumFlightPoints.get()) {
			int before = this.earlyReturnTicks.get();
			int minimum = this.minimumFlightPoints.get();
			this.earlyReturnTicks.set(minimum);
			LOGGER.info("Normalized early_return_ticks from {} to {} (minimum_flight_points is {})",
					before, minimum, minimum);
			changed = true;
		}

		double maxVeryClose = Math.max(0.0, this.minimumThrowSeparation.get() - 1.0);
		if (this.veryCloseWarningBlocks.get() > maxVeryClose) {
			double before = this.veryCloseWarningBlocks.get();
			this.veryCloseWarningBlocks.set(maxVeryClose);
			LOGGER.info("Normalized very_close_warning_blocks from {} to {} (minimum_throw_separation is {})",
					before, maxVeryClose, this.minimumThrowSeparation.get());
			changed = true;
		}
		return changed;
	}

	private static Map<String, String> parse(List<String> lines) {
		Map<String, String> values = new LinkedHashMap<>();
		String section = "";
		for (String rawLine : lines) {
			String line = rawLine.trim();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			if (line.startsWith("[") && line.endsWith("]")) {
				section = line.substring(1, line.length() - 1).trim();
				continue;
			}
			int separator = line.indexOf('=');
			if (separator < 0 || section.isEmpty()) {
				continue;
			}
			String key = line.substring(0, separator).trim();
			String value = line.substring(separator + 1).trim();
			int comment = value.indexOf('#');
			if (comment >= 0) {
				value = value.substring(0, comment).trim();
			}
			if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
					|| (value.startsWith("'") && value.endsWith("'")))) {
				value = value.substring(1, value.length() - 1);
			}
			values.put(section + "." + key, value);
		}
		return values;
	}

	private String render() {
		StringBuilder out = new StringBuilder();
		out.append("# Eye2Find client config.\n");
		out.append("# Generated automatically at <game directory>/config/").append(FILE_NAME).append(".\n");
		out.append("# Edit with any text editor; values are read on the next throw.\n");
		for (String section : SECTIONS) {
			out.append('\n').append("# ").append(SECTION_COMMENTS.get(section)).append('\n');
			out.append('[').append(section).append("]\n");
			for (Setting<?> setting : this.settingsIn(section)) {
				out.append('\t').append("# ").append(setting.comment).append('\n');
				String hint = setting.rangeHint();
				if (!hint.trim().isEmpty()) {
					out.append('\t').append("# ").append(hint).append('\n');
				}
				out.append('\t').append(setting.key).append(" = ")
						.append(setting.formatValue(setting.get())).append('\n');
			}
		}
		return out.toString();
	}

	// ------------------------------------------------------------------
	// Setting model
	// ------------------------------------------------------------------

	public enum ValueKind {
		BOOLEAN,
		INTEGER,
		DOUBLE
	}

	/**
	 * One validated option. Kept independent of Minecraft and config libraries so it can
	 * be tested directly and reused by the session and optional editors.
	 */
	public static final class Setting<T extends Comparable<T>> {
		private final String section;
		private final String key;
		private final String comment;
		private final ValueKind kind;
		private final T defaultValue;
		private final T minValue;
		private final T maxValue;
		private T value;

		private Setting(String section, String key, ValueKind kind, T defaultValue, T minValue, T maxValue,
				String comment) {
			this.section = section;
			this.key = key;
			this.kind = kind;
			this.defaultValue = defaultValue;
			this.minValue = minValue;
			this.maxValue = maxValue;
			this.comment = comment;
			this.value = defaultValue;
		}

		public String section() {
			return this.section;
		}

		public String key() {
			return this.key;
		}

		public String path() {
			return this.section + "." + this.key;
		}

		public String translationKey() {
			return "eye2find.config." + this.section + "." + this.key;
		}

		public String comment() {
			return this.comment;
		}

		public T get() {
			return this.value;
		}

		public T defaultValue() {
			return this.defaultValue;
		}

		public void set(T value) {
			if (!this.isValid(value)) {
				throw new IllegalArgumentException("Invalid value for " + this.path() + ": " + value);
			}
			this.value = value;
		}

		@SuppressWarnings("unchecked")
		public void setObject(Object value) {
			this.set((T) value);
		}

		public boolean isValidObject(Object candidate) {
			return this.kind == ValueKind.BOOLEAN ? candidate instanceof Boolean
					: this.kind == ValueKind.INTEGER ? candidate instanceof Integer : candidate instanceof Double;
		}

		public boolean isValid(T candidate) {
			if (candidate == null) {
				return false;
			}
			if (this.minValue != null && candidate.compareTo(this.minValue) < 0) {
				return false;
			}
			return this.maxValue == null || candidate.compareTo(this.maxValue) <= 0;
		}

		public boolean isDefault() {
			return this.defaultValue.equals(this.value);
		}

		public void reset() {
			this.value = this.defaultValue;
		}

		public String rangeHint() {
			if (this.kind == ValueKind.BOOLEAN) {
				return "Valid values: true, false";
			}
			return "Valid range: " + this.formatValue(this.minValue) + " to "
					+ this.formatValue(this.maxValue) + " (inclusive)";
		}

		public String tooltip() {
			String hint = this.rangeHint();
			return hint.trim().isEmpty() ? this.comment : this.comment + "\n" + hint;
		}

		private void setFromString(String raw) {
			this.set(this.parse(raw));
		}

		/** Parses and validates a command value without modifying the setting on failure. */
		public void setFromCommand(String raw) {
			String trimmed = raw == null ? "" : raw.trim();
			T parsed = this.parse(trimmed);
			if (!this.isValid(parsed)) {
				throw new IllegalArgumentException("Value '" + raw + "' is out of range for " + this.path()
						+ " (" + this.rangeHint() + ")");
			}
			this.value = parsed;
		}

		@SuppressWarnings("unchecked")
		private T parse(String raw) {
			if (this.kind == ValueKind.BOOLEAN) {
				String normalized = raw.toLowerCase(Locale.ROOT);
				if (!"true".equals(normalized) && !"false".equals(normalized)) {
					throw new IllegalArgumentException("Not a boolean: " + raw);
				}
				return (T) Boolean.valueOf(normalized);
			}
			if (this.kind == ValueKind.INTEGER) {
				return (T) Integer.valueOf(Integer.parseInt(raw));
			}
			double parsed = Double.parseDouble(raw.replace(',', '.'));
			if (!Double.isFinite(parsed)) {
				throw new IllegalArgumentException("Not a finite number: " + raw);
			}
			return (T) Double.valueOf(parsed);
		}

		public String formatValue(Object candidate) {
			if (candidate == null) {
				return "null";
			}
			if (this.kind != ValueKind.DOUBLE) {
				return candidate.toString();
			}
			String plain = BigDecimal.valueOf(((Number) candidate).doubleValue())
					.stripTrailingZeros().toPlainString();
			return plain.indexOf('.') < 0 ? plain + ".0" : plain;
		}
	}
}
