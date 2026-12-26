package io.github.tep3idev.tidbithud;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.github.tep3idev.tidbithud.PresetException.Reason;

/**
 * プリセットの JSON の読み書き。ファイルもクリップボードも同じ形:
 * {@code {"format": "tidbithud-preset", "schema": 6, "name": "...", "settings": {...}}}。
 * 受け取る文字は信用せず、大きさ・印・版を確かめてから、値を範囲に収めて返す。
 */
public final class PresetCodec {
	/** 形式の印。 */
	static final String FORMAT = "tidbithud-preset";
	/** 旧名の印。読み込みだけ受け付ける。 */
	private static final String OLD_FORMAT = "hudkit-preset";
	/** プリセットができたときの設定の版（これより古いプリセットは無い）。 */
	static final int FIRST_SCHEMA = 6;
	/** 大きさの上限（UTF-8 のバイト）。 */
	public static final int MAX_BYTES = 64 * 1024;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final int schema;
	private final Consumer<PresetSettings> fixNames;

	/** schema は現在の設定の版。fixNames は、client の列挙の名前（縁取り・フォント）を知っているものに直す。 */
	public PresetCodec(int schema, Consumer<PresetSettings> fixNames) {
		this.schema = schema;
		this.fixNames = fixNames;
	}

	public String encode(UserPreset preset) throws PresetException {
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.addProperty("schema", schema);
		root.addProperty("name", preset.name());
		root.add("settings", GSON.toJsonTree(preset.settings()));
		String text = GSON.toJson(root);
		checkSize(text);
		return text;
	}

	private static void checkSize(String text) throws PresetException {
		// 文字数がバイト数を超えることはないので、先に文字数で見る
		if (text.length() > MAX_BYTES || text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			throw new PresetException(Reason.TOO_LARGE);
		}
	}

	/** 返す名前は掃除済み（無ければ空文字）。 */
	public UserPreset decode(String text) throws PresetException {
		if (text == null) {
			throw new PresetException(Reason.NOT_PRESET);
		}
		checkSize(text);
		String body = (text.startsWith("\uFEFF") ? text.substring(1) : text).strip();
		if (!body.startsWith("{")) {
			throw new PresetException(Reason.NOT_PRESET);
		}
		try {
			JsonObject root = JsonParser.parseString(body).getAsJsonObject();
			String format = string(root, "format");
			if (!FORMAT.equals(format) && !OLD_FORMAT.equals(format)) {
				throw new PresetException(Reason.NOT_PRESET);
			}
			double version = root.get("schema").getAsDouble();
			if (version > schema) {
				throw new PresetException(Reason.TOO_NEW);
			}
			if (version < FIRST_SCHEMA || version != Math.rint(version)) {
				throw new PresetException(Reason.BROKEN);
			}
			// 版を上げて中身の形が変わったら、ここで version を見て読み分ける
			PresetSettings settings = GSON.fromJson(root.getAsJsonObject("settings"), PresetSettings.class);
			if (settings == null || settings.parts == null) {
				throw new PresetException(Reason.BROKEN);
			}
			settings.normalize();
			fixNames.accept(settings);
			return new UserPreset(PresetNames.clean(string(root, "name")), settings);
		} catch (RuntimeException | StackOverflowError e) {
			// Gson の例外、型の違い（ClassCastException など）、深すぎる入れ子
			throw new PresetException(Reason.BROKEN, e);
		}
	}

	private static String string(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
	}
}
