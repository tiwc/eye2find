package dev.eye2find.config;

import com.mrcrayfish.framework.api.config.BoolProperty;
import com.mrcrayfish.framework.api.config.ConfigProperty;
import com.mrcrayfish.framework.api.config.ConfigType;
import com.mrcrayfish.framework.api.config.DoubleProperty;
import com.mrcrayfish.framework.api.config.FrameworkConfig;
import com.mrcrayfish.framework.api.config.IntProperty;
import com.mrcrayfish.framework.api.config.validate.Validator;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Eye2Find's client config, registered through MrCrayfish's Framework. Framework creates
 * and watches {@code config/eye2find-client.toml}; Configured (optional) discovers this
 * config automatically through its Framework provider and renders an in-game editor.
 *
 * <p>Values are read on demand by the client session, so edits made through Configured or
 * the raw TOML take effect on the next throw without restarting the game.
 */
public final class Eye2FindConfig {
	@FrameworkConfig(id = "eye2find", name = "client", type = ConfigType.CLIENT, separator = '-')
	public static final Eye2FindConfig CLIENT = new Eye2FindConfig();

	@ConfigProperty(name = "general", comment = "General Eye2Find behavior.")
	public final General general = new General();

	@ConfigProperty(name = "solver", comment = "Triangulation thresholds.")
	public final Solver solver = new Solver();

	@ConfigProperty(name = "capture", comment = "Eye of Ender flight measurement.")
	public final Capture capture = new Capture();

	public static final class General {
		@ConfigProperty(name = "enable_third_eye",
				comment = "Allow an optional third eye, and further throws while the error margin is above 3 blocks.")
		public final BoolProperty enableThirdEye = BoolProperty.create(true);

		@ConfigProperty(name = "idle_reset_seconds",
				comment = "Start a new search after this many seconds without a throw. Set to 0 to disable the idle reset.")
		public final IntProperty idleResetSeconds = IntProperty.create(300, 0, 3600);
	}

	public static final class Solver {
		@ConfigProperty(name = "minimum_throw_separation",
				comment = "Minimum horizontal distance in blocks between a new throw and every registered eye. Closer throws need a click-to-confirm in chat.")
		public final IntProperty minimumThrowSeparation = IntProperty.create(16, 4, 64);

		@ConfigProperty(name = "minimum_ray_angle_degrees",
				comment = "Minimum acute angle between two bearings for a two-eye estimate.")
		public final DoubleProperty minimumRayAngleDegrees = DoubleProperty.create(0.35,
				new DecimalRange(0.05, 10.0));
	}

	public static final class Capture {
		@ConfigProperty(name = "capture_ticks",
				comment = "Ticks to follow an eye before fitting its bearing. Higher is more precise but delays chat.")
		public final IntProperty captureTicks = IntProperty.create(28, 12, 60);
	}

	/**
	 * Locale-independent range validator for the decimal angle setting. Framework's generic
	 * NumberRange builds its comment with the default locale, which would show a comma
	 * decimal in some languages while the TOML syntax requires a dot.
	 */
	private record DecimalRange(double min, double max) implements Validator<Double> {
		@Override
		public boolean test(Double value) {
			return value != null && value >= this.min && value <= this.max;
		}

		@Override
		public Component getHint() {
			return Component.literal("Value must be between " + format(this.min) + " and "
					+ format(this.max) + " (inclusive)");
		}

		@Override
		public String getCommentHint() {
			return "Valid range: " + format(this.min) + " to " + format(this.max) + " (inclusive)";
		}

		private static String format(double value) {
			return String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
		}
	}
}
