package dev.eye2find.integration.configured;

import com.mrcrayfish.configured.api.ActionResult;
import com.mrcrayfish.configured.api.ConfigType;
import com.mrcrayfish.configured.api.IConfigEntry;
import com.mrcrayfish.configured.api.IConfigValue;
import com.mrcrayfish.configured.api.IModConfig;
import com.mrcrayfish.configured.api.IModConfigProvider;
import com.mrcrayfish.configured.api.ModContext;
import com.mrcrayfish.configured.api.ValueEntry;
import dev.eye2find.config.Eye2FindConfig;
import dev.eye2find.config.Eye2FindConfig.Setting;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Optional Configured integration for Eye2Find's own TOML config.
 *
 * <p>Configured reads the {@code custom.configured.providers} entry from
 * {@code fabric.mod.json} and instantiates this provider only when Configured is installed.
 * Eye2Find's core config code has no Configured imports, so the mod runs without Configured
 * (or Framework) and the config file remains fully usable by itself.
 */
public final class Eye2FindConfiguredProvider implements IModConfigProvider {
	@Override
	public Set<IModConfig> getConfigurationsForMod(ModContext context) {
		if (!Eye2FindConfig.MOD_ID.equals(context.modId())) {
			return Set.of();
		}
		return Set.of(new Eye2FindModConfig());
	}

	private static final class Eye2FindModConfig implements IModConfig {
		private final Eye2FindConfig config = Eye2FindConfig.get();

		@Override
		public ConfigType getType() {
			return ConfigType.CLIENT;
		}

		@Override
		public String getFileName() {
			return Eye2FindConfig.FILE_NAME;
		}

		@Override
		public String getModId() {
			return Eye2FindConfig.MOD_ID;
		}

		@Override
		public IConfigEntry createRootEntry() {
			// Pick up hand edits even if the screen was opened without a throw in between.
			this.config.reloadIfChanged();
			List<IConfigEntry> sections = new ArrayList<>();
			for (String section : this.config.sections()) {
				List<IConfigEntry> children = new ArrayList<>();
				for (Setting<?> setting : this.config.settingsIn(section)) {
					children.add(new ValueEntry(new SettingValue<>(setting)));
				}
				sections.add(new SectionEntry(section, this.config.sectionComment(section), children));
			}
			return new RootEntry(sections);
		}

		@Override
		public ActionResult update(IConfigEntry root) {
			Map<Setting<?>, Object> changes = new LinkedHashMap<>();
			collectChanges(root, changes);
			if (changes.isEmpty()) {
				return ActionResult.success();
			}

			for (Map.Entry<Setting<?>, Object> change : changes.entrySet()) {
				Setting<?> setting = change.getKey();
				if (!setting.isValidObject(change.getValue())) {
					return ActionResult.fail(Component.literal("Invalid value type for " + setting.key()));
				}
			}

			Map<Setting<?>, Object> previous = new LinkedHashMap<>();
			for (Map.Entry<Setting<?>, Object> change : changes.entrySet()) {
				previous.put(change.getKey(), change.getKey().get());
				try {
					change.getKey().setObject(change.getValue());
				} catch (IllegalArgumentException exception) {
					rollback(previous);
					return ActionResult.fail(Component.literal(
							"Invalid value for " + change.getKey().key() + ": " + exception.getMessage()));
				}
			}

			// Clamp dependent settings before saving so conflicting combinations are corrected.
			previous.clear();
			for (Setting<?> setting : this.config.settings()) {
				previous.put(setting, setting.get());
			}
			this.config.normalizeCrossField();
			try {
				this.config.save();
			} catch (IOException exception) {
				rollback(previous);
				return ActionResult.fail(Component.literal(
						"Could not save " + Eye2FindConfig.FILE_NAME + ": " + exception.getMessage()));
			}
			return ActionResult.success();
		}

		@Override
		public boolean isChanged() {
			return this.config.isChanged();
		}

		@Override
		public Optional<Runnable> restoreDefaultsTask() {
			return Optional.of(() -> {
				this.config.resetToDefaults();
				this.config.normalizeCrossField();
				this.config.saveQuietly();
			});
		}

		@Override
		public ActionResult canPlayerEdit(@Nullable Player player) {
			// Client config: editable from the main menu and by the local player in-game.
			return player == null || player.isLocalPlayer() ? ActionResult.success() : ActionResult.fail();
		}
	}

	private static void collectChanges(IConfigEntry entry, Map<Setting<?>, Object> changes) {
		if (entry.isLeaf()) {
			IConfigValue<?> value = entry.getValue();
			if (value instanceof SettingValue<?> holder && holder.isChanged()) {
				changes.put(holder.setting, holder.get());
			}
			return;
		}
		for (IConfigEntry child : entry.getChildren()) {
			collectChanges(child, changes);
		}
	}

	private static void rollback(Map<Setting<?>, Object> previous) {
		for (Map.Entry<Setting<?>, Object> entry : previous.entrySet()) {
			entry.getKey().setObject(entry.getValue());
		}
	}

	/** Temporary editable holder used by Configured until the player presses Save. */
	private static final class SettingValue<T extends Comparable<T>> implements IConfigValue<T> {
		private final Setting<T> setting;
		private final T initialValue;
		private T value;

		private SettingValue(Setting<T> setting) {
			this.setting = setting;
			this.initialValue = setting.get();
			this.value = this.initialValue;
		}

		@Override
		public T get() {
			return this.value;
		}

		@Override
		public T getDefault() {
			return this.setting.defaultValue();
		}

		@Override
		public void set(T value) {
			this.value = value;
		}

		@Override
		public boolean isValid(T candidate) {
			return this.setting.isValid(candidate);
		}

		@Override
		public boolean isDefault() {
			return Objects.equals(this.value, this.getDefault());
		}

		@Override
		public boolean isChanged() {
			return !Objects.equals(this.value, this.initialValue);
		}

		@Override
		public void restore() {
			this.value = this.getDefault();
		}

		@Override
		public @Nullable Component getComment() {
			return Component.literal(this.setting.tooltip());
		}

		@Override
		public @Nullable String getTranslationKey() {
			return this.setting.translationKey();
		}

		@Override
		public @Nullable Component getValidationHint() {
			return Component.literal(this.setting.rangeHint());
		}

		@Override
		public String getName() {
			return this.setting.key();
		}

		@Override
		public void cleanCache() {
			// The session reads Eye2FindConfig.get() directly, so there is no cache to clear.
		}

		@Override
		public boolean requiresWorldRestart() {
			return false;
		}

		@Override
		public boolean requiresGameRestart() {
			return false;
		}
	}

	private static final class RootEntry implements IConfigEntry {
		private final List<IConfigEntry> children;

		private RootEntry(List<IConfigEntry> children) {
			this.children = List.copyOf(children);
		}

		@Override
		public List<IConfigEntry> getChildren() {
			return this.children;
		}

		@Override
		public boolean isRoot() {
			return true;
		}

		@Override
		public boolean isLeaf() {
			return false;
		}

		@Override
		public @Nullable IConfigValue<?> getValue() {
			return null;
		}

		@Override
		public String getEntryName() {
			return "root";
		}

		@Override
		public @Nullable Component getTooltip() {
			return null;
		}

		@Override
		public @Nullable String getTranslationKey() {
			return null;
		}
	}

	private static final class SectionEntry implements IConfigEntry {
		private final String name;
		private final String comment;
		private final List<IConfigEntry> children;

		private SectionEntry(String name, String comment, List<IConfigEntry> children) {
			this.name = name;
			this.comment = comment;
			this.children = List.copyOf(children);
		}

		@Override
		public List<IConfigEntry> getChildren() {
			return this.children;
		}

		@Override
		public boolean isRoot() {
			return false;
		}

		@Override
		public boolean isLeaf() {
			return false;
		}

		@Override
		public @Nullable IConfigValue<?> getValue() {
			return null;
		}

		@Override
		public String getEntryName() {
			return this.name;
		}

		@Override
		public @Nullable Component getTooltip() {
			return this.comment.isBlank() ? null : Component.literal(this.comment);
		}

		@Override
		public @Nullable String getTranslationKey() {
			return "eye2find.config." + this.name;
		}
	}
}
