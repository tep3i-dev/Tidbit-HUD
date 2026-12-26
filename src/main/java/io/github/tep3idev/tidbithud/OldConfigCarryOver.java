package io.github.tep3idev.tidbithud;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * 旧名（HudKit、その前の Simple HUD）の設定と自分のプリセットを、今の名前へ引き継ぐ。
 * どちらも、今の名前のものが無いときだけ中身をそのまま写す。古いファイルは消さず、書き換えない。
 * Minecraft に依らないので JUnit で試せる。
 */
public final class OldConfigCarryOver {
	private OldConfigCarryOver() {
	}

	/** 旧名の設定ファイル。新しい名前から順に見て、最初にあるものを写す。 */
	public static final List<String> OLD_FILES = List.of("hudkit.json", "simplehud.json");
	public static final String NEW_FILE = "tidbithud.json";
	public static final String OLD_PRESET_DIR = "hudkit-presets";
	public static final String NEW_PRESET_DIR = "tidbithud-presets";

	/** 設定ファイルを引き継ぐ。写したら元のファイル名、何もしなければ null。 */
	public static String run(Path configDir) throws IOException {
		Path to = configDir.resolve(NEW_FILE);
		if (Files.exists(to)) {
			return null;
		}
		for (String name : OLD_FILES) {
			Path from = configDir.resolve(name);
			if (Files.isRegularFile(from)) {
				Files.copy(from, to);
				return name;
			}
		}
		return null;
	}

	/**
	 * 自分のプリセットを引き継ぐ。今のフォルダが無いときだけ、旧名のフォルダの直下の普通の .json を写す
	 * （リンクはたどらない）。写した数を返す。写せないファイルがあっても残りは写し、最後に例外を投げる。
	 */
	public static int runPresets(Path configDir) throws IOException {
		Path from = configDir.resolve(OLD_PRESET_DIR);
		Path to = configDir.resolve(NEW_PRESET_DIR);
		if (Files.exists(to, LinkOption.NOFOLLOW_LINKS) || !Files.isDirectory(from)) {
			return 0;
		}
		int copied = 0;
		IOException failure = null;
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(from)) {
			for (Path file : stream) {
				String name = file.getFileName().toString();
				if (!name.toLowerCase(Locale.ROOT).endsWith(".json") || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
					continue;
				}
				try {
					Files.createDirectories(to);
					Files.copy(file, to.resolve(name), LinkOption.NOFOLLOW_LINKS);
					copied++;
				} catch (IOException e) {
					failure = e;
				}
			}
		} catch (DirectoryIteratorException e) {
			throw e.getCause();
		}
		if (failure != null) {
			throw failure;
		}
		return copied;
	}
}
