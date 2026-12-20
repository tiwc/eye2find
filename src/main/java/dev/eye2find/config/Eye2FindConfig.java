package dev.eye2find.config;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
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
 * raw edits apply on the next throw. The optional Configured integration exposes these
 * same settings through its custom-provider API and calls {@link #save()} after edits.
 */
public final class Eye2FindConfig {
	public static final String MOD_ID = "eye2find";
	public static final String FILE_NAME = "eye2find-client.toml";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID + "/config");

	private static final List<String> SECTIONS = List.of("general", "solver", "capture");
	private static final Map<String, String> SECTION_COMMENTS = Map.of(
			"general", "General Eye2Find behavior.",
			"solver", "Triangulation thresholds.",
			"capture", "Eye of Ender flight measurement.");

	private static volatile Eye2FindConfig instance;

	public final Setting<Boolean> enableThirdEye;
	public final Setting<Integer> idleResetSeconds;
	public final Setting<Integer> minimumThrowSeparation;
	public final Setting<Double> minimumRayAngleDegrees;
	public final Setting<Integer> captureTicks;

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
				"Allow an optional third eye, and further throws while the error margin is above 3 blocks.");
		this.idleResetSeconds = new Setting<>("general", "idle_reset_seconds", ValueKind.INTEGER,
				300, 0, 3600,
				"Start a new search after this many seconds without a throw. Set to 0 to disable the idle reset.");
		this.minimumThrowSeparation = new Setting<>("solver", "minimum_throw_separation", ValueKind.INTEGER,
				16, 4, 64,
				"Minimum horizontal distance in blocks between a new throw and every registered eye. Closer throws need a click-to-confirm in chat.");
		this.minimumRayAngleDegrees = new Setting<>("solver", "minimum_ray_angle_degrees", ValueKind.DOUBLE,
				0.35, 0.05, 10.0,
				"Minimum acute angle between two bearings for a two-eye estimate.");
		this.captureTicks = new Setting<>("capture", "capture_ticks", ValueKind.INTEGER,
				28, 12, 60,
				"Ticks to follow an eye before fitting its bearing. Higher is more precise but delays chat.");
		this.settings = List.of(this.enableThirdEye, this.idleResetSeconds, this.minimumThrowSeparation,
				this.minimumRayAngleDegrees, this.captureTicks);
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

	public int minimumThrowSeparation() {
		return this.minimumThrowSeparation.get();
	}

	public double minimumRayAngleDegrees() {
		return this.minimumRayAngleDegrees.get();
	}

	public int captureTicks() {
		return this.captureTicks.get();
	}

	// ------------------------------------------------------------------
	// Accessors used by the Configured provider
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
		Files.writeString(temporary, this.render(), StandardCharsets.UTF_8);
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

	private static Map<String, String> parse(List<String> lines) {
		Map<String, String> values = new LinkedHashMap<>();
		String section = "";
		for (String rawLine : lines) {
			String line = rawLine.strip();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			if (line.startsWith("[") && line.endsWith("]")) {
				section = line.substring(1, line.length() - 1).strip();
				continue;
			}
			int separator = line.indexOf('=');
			if (separator < 0 || section.isEmpty()) {
				continue;
			}
			String key = line.substring(0, separator).strip();
			String value = line.substring(separator + 1).strip();
			int comment = value.indexOf('#');
			if (comment >= 0) {
				value = value.substring(0, comment).strip();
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
		out.append("# With Configured plus Mod Menu or Catalogue, this can be edited in-game.\n");
		out.append("# Values are read on the next throw; no game restart is needed.\n");
		for (String section : SECTIONS) {
			out.append('\n').append("# ").append(SECTION_COMMENTS.get(section)).append('\n');
			out.append('[').append(section).append("]\n");
			for (Setting<?> setting : this.settingsIn(section)) {
				out.append('\t').append("# ").append(setting.comment).append('\n');
				String hint = setting.rangeHint();
				if (!hint.isBlank()) {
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
	 * One validated option. Kept independent of Minecraft/Configured so it can be tested
	 * directly and reused by both the session and the optional Configured provider.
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
			return hint.isBlank() ? this.comment : this.comment + "\n" + hint;
		}

		private void setFromString(String raw) {
			this.set(this.parse(raw));
		}

		@SuppressWarnings("unchecked")
		private T parse(String raw) {
			return switch (this.kind) {
				case BOOLEAN -> {
					if (!"true".equals(raw) && !"false".equals(raw)) {
						throw new IllegalArgumentException("Not a boolean: " + raw);
					}
					yield (T) Boolean.valueOf(raw);
				}
				case INTEGER -> (T) Integer.valueOf(Integer.parseInt(raw));
				case DOUBLE -> {
					double parsed = Double.parseDouble(raw.replace(',', '.'));
					if (!Double.isFinite(parsed)) {
						throw new IllegalArgumentException("Not a finite number: " + raw);
					}
					yield (T) Double.valueOf(parsed);
				}
			};
		}

		public String formatValue(Object candidate) {
			if (candidate == null) {
				return "null";
			}
			return switch (this.kind) {
				case BOOLEAN, INTEGER -> candidate.toString();
				case DOUBLE -> {
					String plain = BigDecimal.valueOf(((Number) candidate).doubleValue())
							.stripTrailingZeros().toPlainString();
					yield plain.indexOf('.') < 0 ? plain + ".0" : plain;
				}
			};
		}
	}
}
