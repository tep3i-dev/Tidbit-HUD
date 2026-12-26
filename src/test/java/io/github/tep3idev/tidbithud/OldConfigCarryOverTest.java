package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 旧名の設定ファイルとプリセットの引き継ぎのテスト。 */
class OldConfigCarryOverTest {
	@TempDir
	Path dir;

	private void write(String name, String text) throws IOException {
		Path file = dir.resolve(name);
		Files.createDirectories(file.getParent());
		Files.writeString(file, text);
	}

	private String read(String name) throws IOException {
		return Files.readString(dir.resolve(name));
	}

	@Test
	void copiesHudKitFileWhenNewIsMissing() throws IOException {
		write("hudkit.json", "{\"schema\":6}");
		assertEquals("hudkit.json", OldConfigCarryOver.run(dir));
		assertEquals("{\"schema\":6}", read("tidbithud.json"));
		assertEquals("{\"schema\":6}", read("hudkit.json"), "古いファイルは残す");
	}

	@Test
	void copiesSimpleHudFileWhenOnlyItExists() throws IOException {
		write("simplehud.json", "{\"schema\":4}");
		assertEquals("simplehud.json", OldConfigCarryOver.run(dir));
		assertEquals("{\"schema\":4}", read("tidbithud.json"));
		assertEquals("{\"schema\":4}", read("simplehud.json"), "古いファイルは残す");
	}

	@Test
	void prefersHudKitOverSimpleHud() throws IOException {
		write("hudkit.json", "hudkit");
		write("simplehud.json", "simplehud");
		assertEquals("hudkit.json", OldConfigCarryOver.run(dir));
		assertEquals("hudkit", read("tidbithud.json"));
	}

	@Test
	void keepsNewFileWhenItExists() throws IOException {
		write("hudkit.json", "old");
		write("simplehud.json", "older");
		write("tidbithud.json", "new");
		assertNull(OldConfigCarryOver.run(dir));
		assertEquals("new", read("tidbithud.json"));
	}

	@Test
	void doesNothingWhenNeitherExists() throws IOException {
		assertNull(OldConfigCarryOver.run(dir));
		assertEquals(0, OldConfigCarryOver.runPresets(dir));
		assertFalse(Files.exists(dir.resolve("tidbithud.json")));
		assertFalse(Files.exists(dir.resolve("tidbithud-presets")));
	}

	@Test
	void copiesOnlyJsonFilesDirectlyInPresetFolder() throws IOException {
		write("hudkit-presets/preset-0001.json", "one");
		write("hudkit-presets/mine.JSON", "two");
		write("hudkit-presets/memo.txt", "memo");
		write("hudkit-presets/sub.json/preset-0002.json", "nested");
		assertEquals(2, OldConfigCarryOver.runPresets(dir));
		assertEquals("one", read("tidbithud-presets/preset-0001.json"));
		assertEquals("two", read("tidbithud-presets/mine.JSON"));
		assertFalse(Files.exists(dir.resolve("tidbithud-presets/memo.txt")));
		assertFalse(Files.exists(dir.resolve("tidbithud-presets/sub.json")));
		assertTrue(Files.exists(dir.resolve("hudkit-presets/preset-0001.json")), "古いファイルは残す");
	}

	@Test
	void keepsNewPresetFolderWhenItExists() throws IOException {
		write("hudkit-presets/preset-0001.json", "old");
		Files.createDirectory(dir.resolve("tidbithud-presets"));
		assertEquals(0, OldConfigCarryOver.runPresets(dir));
		assertFalse(Files.exists(dir.resolve("tidbithud-presets/preset-0001.json")), "削除したプリセットは戻さない");
	}
}
