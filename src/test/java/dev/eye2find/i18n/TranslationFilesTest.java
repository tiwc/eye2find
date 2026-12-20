package dev.eye2find.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Guards the shipped locales against missing keys, blank values, and placeholder drift.
 * A translator can never accidentally drop a %s and cause a chat formatting exception.
 */
class TranslationFilesTest {
	private static final Path LANG_DIR = Path.of("src/main/resources/assets/eye2find/lang");
	private static final String BASE = "en_us";
	private static final List<String> LOCALES = List.of("en_us", "pt_br", "es_es", "ru_ru", "ja_jp", "zh_cn");
	private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[a-zA-Z]");

	@Test
	void allRequestedLocalesExist() {
		for (String locale : LOCALES) {
			assertTrue(Files.isRegularFile(LANG_DIR.resolve(locale + ".json")),
					"missing translation file for " + locale);
		}
	}

	@Test
	void everyLocaleCoversTheSameKeysAndPlaceholdersAsEnglish() throws IOException {
		Map<String, String> english = read(BASE);
		assertFalse(english.isEmpty());
		for (String locale : LOCALES) {
			if (BASE.equals(locale)) {
				continue;
			}
			Map<String, String> translated = read(locale);
			assertEquals(english.keySet(), translated.keySet(),
					"key sets differ for " + locale + ": missing=" + difference(english.keySet(), translated.keySet())
							+ ", extra=" + difference(translated.keySet(), english.keySet()));

			for (Map.Entry<String, String> entry : english.entrySet()) {
				String key = entry.getKey();
				String value = translated.get(key);
				assertFalse(value == null || value.isBlank(), locale + ": blank value for " + key);
				assertEquals(placeholders(entry.getValue()), placeholders(value),
						locale + ": placeholder mismatch for " + key + " (" + value + ")");
			}
		}
	}

	@Test
	void requestedLocalesActuallyTranslateVisibleStrings() throws IOException {
		Map<String, String> english = read(BASE);
		for (String locale : List.of("pt_br", "es_es", "ru_ru", "ja_jp", "zh_cn")) {
			Map<String, String> translated = read(locale);
			// A handful of strings that must not simply be left in English.
			for (String key : List.of("eye2find.chat.registered", "eye2find.chat.estimate",
					"eye2find.config.general.enable_third_eye", "eye2find.command.help.1")) {
				assertFalse(english.get(key).equals(translated.get(key)),
						locale + ": " + key + " is still the English text");
			}
		}
	}

	private static Map<String, String> read(String locale) throws IOException {
		JsonElement parsed = JsonParser.parseString(Files.readString(LANG_DIR.resolve(locale + ".json")));
		JsonObject object = parsed.getAsJsonObject();
		Map<String, String> values = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
			values.put(entry.getKey(), entry.getValue().getAsString());
		}
		return values;
	}

	private static List<String> placeholders(String value) {
		List<String> found = new ArrayList<>();
		Matcher matcher = PLACEHOLDER.matcher(value);
		while (matcher.find()) {
			found.add(matcher.group());
		}
		return found;
	}

	private static Set<String> difference(Set<String> left, Set<String> right) {
		Set<String> result = new LinkedHashSet<>(left);
		result.removeAll(right);
		return result;
	}
}
