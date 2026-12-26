package io.github.tep3idev.tidbithud.client;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import io.github.tep3idev.tidbithud.TidbitHud;

/**
 * バイオームの英語名（ゲームの言語に関係なく、各 namespace の lang/en_us.json の biome.*）。
 * 設定で「英語」を選んだときだけ、最初に 1 度、リソースから読んで覚える。
 */
final class BiomeNames {
	private static final Map<String, Map<String, String>> BY_NAMESPACE = new HashMap<>();

	private BiomeNames() {
	}

	/** id（minecraft:plains の形）の英語名。訳が読めなければ、path を単語に分けて頭文字を大きくしたもの（Dark Forest など）。 */
	static String english(String id) {
		int colon = id.indexOf(':');
		String namespace = colon < 0 ? Identifier.DEFAULT_NAMESPACE : id.substring(0, colon);
		String path = colon < 0 ? id : id.substring(colon + 1);
		String key = "biome." + namespace + "." + path.replace('/', '.');
		String name = namespace(namespace).get(key);
		return name != null ? name : titleCase(path);
	}

	private static Map<String, String> namespace(String namespace) {
		Map<String, String> cached = BY_NAMESPACE.get(namespace);
		if (cached == null) {
			cached = load(namespace);
			BY_NAMESPACE.put(namespace, cached);
		}
		return cached;
	}

	/** その namespace の en_us.json（リソースパックが重なっていれば、後ろのものが勝つ）から biome.* だけ取り出す。 */
	private static Map<String, String> load(String namespace) {
		Map<String, String> names = new HashMap<>();
		Identifier file = Identifier.tryBuild(namespace, "lang/en_us.json");
		if (file == null) {
			return names;
		}
		List<Resource> stack = Minecraft.getInstance().getResourceManager().getResourceStack(file);
		for (Resource resource : stack) {
			try (Reader reader = resource.openAsReader()) {
				JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
				for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
					if (entry.getKey().startsWith("biome.") && entry.getValue().isJsonPrimitive()) {
						names.put(entry.getKey(), entry.getValue().getAsString());
					}
				}
			} catch (IOException | RuntimeException e) {
				TidbitHud.LOGGER.warn("英語のバイオーム名を読めなかった: {}", file, e);
			}
		}
		return names;
	}

	private static String titleCase(String path) {
		StringBuilder out = new StringBuilder();
		for (String word : path.replace('/', '_').split("_")) {
			if (word.isEmpty()) {
				continue;
			}
			if (out.length() > 0) {
				out.append(' ');
			}
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}
		return out.toString();
	}
}
