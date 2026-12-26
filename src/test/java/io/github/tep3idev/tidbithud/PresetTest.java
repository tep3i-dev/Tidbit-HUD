package io.github.tep3idev.tidbithud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.tep3idev.tidbithud.PresetException.Reason;

class PresetTest {
	private static final int SCHEMA = 6;
	private static final IntFunction<String> NAMES = n -> "マイプリセット " + n;
	private static final PresetCodec CODEC = new PresetCodec(SCHEMA, s -> {
		if (!"SHADOW".equals(s.edge)) {
			s.edge = "THIN";
		}
	});

	@TempDir
	Path temp;

	private PresetStore store() {
		return new PresetStore(temp.resolve("tidbithud-presets"), CODEC);
	}

	private static PresetSettings settings() {
		PresetSettings s = new PresetSettings();
		s.parts = HudParts.cards();
		s.parts.get(0).offset(-4, 8).with(HudPart.OPT_AXIS_COLOR, HudPart.OFF);
		s.parts.add(HudPart.of(PartKind.GROUP, HudAnchor.HOTBAR, PartLook.LINE, 85).withItems(PartKind.FPS, PartKind.TIME));
		s.margin = 12;
		s.color = 0xE6C35C;
		s.edge = "SHADOW";
		s.mono = true;
		s.font = "K8X12";
		s.background = true;
		s.opacity = 70;
		s.slowLifeClock = SlowLifeClock.REAL;
		return s;
	}

	private static String json(String settings) {
		return "{\"format\":\"tidbithud-preset\",\"schema\":6,\"name\":\"a\",\"settings\":" + settings + "}";
	}

	private static Reason reason(String text) {
		return assertThrows(PresetException.class, () -> CODEC.decode(text)).reason();
	}

	@Test
	void roundTripKeepsEverything() throws Exception {
		PresetSettings before = settings();
		UserPreset read = CODEC.decode(CODEC.encode(new UserPreset("建築用", before)));
		assertEquals("建築用", read.name());
		assertTrue(before.sameAs(read.settings()));
		assertFalse(read.settings().parts.get(5).enabled, "オフのパーツも残る");
	}

	@Test
	void sameAsLooksAtEverySavedValue() {
		PresetSettings base = settings();
		List<java.util.function.Consumer<PresetSettings>> changes = List.of(s -> s.margin++, s -> s.color++,
				s -> s.edge = "THIN", s -> s.mono = false, s -> s.font = "PMPLUS10", s -> s.background = false,
				s -> s.opacity--, s -> s.slowLifeClock = SlowLifeClock.GAME, s -> s.parts.get(0).dx++,
				s -> s.parts.get(5).enabled = true, s -> s.parts.get(0).sizePercent++, s -> s.parts.remove(5));
		for (java.util.function.Consumer<PresetSettings> change : changes) {
			PresetSettings other = base.copy();
			assertTrue(base.sameAs(other));
			change.accept(other);
			assertFalse(base.sameAs(other));
		}
	}

	@Test
	void copyDoesNotShareParts() {
		PresetSettings a = settings();
		PresetSettings b = a.copy();
		assertNotSame(a.parts.get(0), b.parts.get(0));
		b.parts.get(0).options.put(HudPart.OPT_NETHER, HudPart.OFF);
		assertNull(a.parts.get(0).options.get(HudPart.OPT_NETHER));
	}

	@Test
	void readsOldFormatAndWritesNewFormat() throws Exception {
		PresetSettings before = settings();
		String written = CODEC.encode(new UserPreset("建築用", before));
		assertTrue(written.contains("\"format\": \"tidbithud-preset\""), written);
		String old = written.replace("tidbithud-preset", "hudkit-preset");
		UserPreset read = CODEC.decode(old);
		assertEquals("建築用", read.name());
		assertTrue(before.sameAs(read.settings()));
		assertTrue(CODEC.encode(read).contains("\"format\": \"tidbithud-preset\""), "書き出しは新しい名前");
	}

	@Test
	void rejectsForeignBrokenLargeAndNewerText() {
		assertEquals(Reason.NOT_PRESET, reason(null));
		assertEquals(Reason.NOT_PRESET, reason(""));
		assertEquals(Reason.NOT_PRESET, reason("こんにちは"));
		assertEquals(Reason.NOT_PRESET, reason("{\"schema\":6}"));
		assertEquals(Reason.NOT_PRESET, reason("{\"format\":\"other\",\"schema\":6,\"settings\":{\"parts\":[]}}"));
		assertEquals(Reason.BROKEN, reason("{\"format\":"));
		assertEquals(Reason.BROKEN, reason("{\"format\":\"tidbithud-preset\"}"));
		assertEquals(Reason.BROKEN, reason(json("{}")));
		assertEquals(Reason.BROKEN, reason(json("[]")));
		assertEquals(Reason.BROKEN, reason(json("{\"parts\":3}")));
		assertEquals(Reason.BROKEN, reason(json("{\"parts\":[],\"margin\":\"x\"}")));
		assertEquals(Reason.BROKEN, reason(json("{\"parts\":[{\"kind\":\"FPS\",\"options\":{\"a\":{}}}]}")));
		assertEquals(Reason.BROKEN, reason(json("{\"parts\":[]}").replace("\"schema\":6", "\"schema\":5")));
		assertEquals(Reason.BROKEN, reason("{\"a\":" + "[".repeat(30000)));
		assertEquals(Reason.TOO_NEW, reason(json("{\"parts\":[]}").replace("\"schema\":6", "\"schema\":7")));
		assertEquals(Reason.TOO_NEW, reason(json("{\"parts\":[]}").replace("\"schema\":6", "\"schema\":1e30")));
		assertEquals(Reason.TOO_LARGE, reason(json("{\"parts\":[]}") + " ".repeat(PresetCodec.MAX_BYTES)));
		// 文字数は上限内でも、バイト数で超える
		assertEquals(Reason.TOO_LARGE, reason(json("{\"parts\":[],\"x\":\"" + "あ".repeat(30000) + "\"}")));
	}

	@Test
	void clampsValuesAndDropsUnknownThings() throws Exception {
		String parts = "[null,{\"kind\":\"NOPE\"},{\"kind\":\"COORDS\",\"anchor\":\"??\",\"sizePercent\":99999,"
				+ "\"dx\":99999,\"dy\":-99999,\"future\":1,\"options\":{\"nether\":\"off\",\"evil\":\"x\","
				+ "\"design\":\"" + "x".repeat(100) + "\"}},{\"kind\":\"GROUP\",\"items\":[\"FPS\",\"NOPE\",\"COMPASS\"]}]";
		PresetSettings s = CODEC.decode(json("{\"parts\":" + parts
				+ ",\"margin\":999,\"color\":-1,\"opacity\":-5,\"edge\":\"??\",\"slowLifeClock\":\"??\",\"new\":{}}"))
				.settings();
		assertEquals(2, s.parts.size());
		HudPart coords = s.parts.get(0);
		assertEquals(HudAnchor.TOP_LEFT, coords.anchor);
		assertEquals(HudPart.OFFSET_MAX, coords.dx);
		assertEquals(-HudPart.OFFSET_MAX, coords.dy);
		assertEquals(TextScale.clampPercent(99999), coords.sizePercent);
		assertEquals(Set.of("nether"), coords.options.keySet());
		assertEquals(List.of(PartKind.FPS), s.parts.get(1).items);
		assertEquals(HudAnchor.MARGIN_MAX, s.margin);
		assertEquals(0xFFFFFF, s.color);
		assertEquals(0, s.opacity);
		assertEquals("THIN", s.edge);
		assertEquals(SlowLifeClock.GAME, s.slowLifeClock);
	}

	@Test
	void namesAreCleanedAndCut() {
		assertEquals("ab", PresetNames.clean(" a§\u0000\n\u200Bb "));
		assertEquals("", PresetNames.clean(" § "));
		assertEquals("", PresetNames.clean(null));
		assertEquals(32, PresetNames.clean("あ".repeat(50)).length());
		assertEquals(32, PresetNames.clean("😀".repeat(50)).codePointCount(0, 64));
		assertEquals("a (2)", PresetNames.unique("a", Set.of("a")));
		assertEquals("a (3)", PresetNames.unique("a", Set.of("a", "a (2)")));
		String longest = "x".repeat(32);
		assertEquals("x".repeat(28) + " (2)", PresetNames.unique(longest, Set.of(longest)));
		assertEquals("マイプリセット 2", PresetNames.numbered(NAMES, Set.of("マイプリセット 1", "マイプリセット 3")));
	}

	@Test
	void addsWithNumberedAndDistinctNames() throws Exception {
		PresetStore store = store();
		assertTrue(store.load(NAMES).entries().isEmpty(), "フォルダが無くても空の一覧");
		assertEquals("マイプリセット 1", store.add("", settings(), NAMES).name());
		assertEquals("マイプリセット 2", store.add("", settings(), NAMES).name());
		assertEquals("マイプリセット 1 (2)", store.add("マイプリセット 1", settings(), NAMES).name());
		assertEquals(3, store.load(NAMES).entries().size());
	}

	@Test
	void fileNamesNeverComeFromTheDisplayName() throws Exception {
		PresetStore store = store();
		for (String name : List.of("../../evil", "CON", "a/b\\c", "..")) {
			PresetStore.Entry entry = store.add(name, settings(), NAMES);
			assertEquals(name, entry.name());
			assertEquals(store.dir(), entry.file().getParent());
			assertTrue(entry.file().getFileName().toString().matches("preset-\\d{4}\\.json"));
		}
		try (Stream<Path> all = Files.walk(temp)) {
			assertEquals(4, all.filter(Files::isRegularFile).count(), "一時ファイルも残らない");
		}
	}

	@Test
	void overwriteRenameDelete() throws Exception {
		PresetStore store = store();
		PresetStore.Entry first = store.add("one", settings(), NAMES);
		PresetStore.Entry second = store.add("two", settings(), NAMES);
		PresetSettings changed = settings();
		changed.margin = 1;
		store.overwrite(first, changed);
		assertEquals(1, store.load(NAMES).entries().get(0).preset().settings().margin);

		assertEquals("one (2)", store.rename(second, "one", NAMES).name());
		assertEquals("three", store.rename(second, " three ", NAMES).name());
		assertEquals(second, store.rename(second, " § ", NAMES), "空の名前は変えない");
		assertEquals(List.of("one", "three"), store.load(NAMES).entries().stream().map(PresetStore.Entry::name).toList());

		store.delete(first);
		assertEquals(1, store.load(NAMES).entries().size());
		assertEquals(Reason.GONE, assertThrows(PresetException.class, () -> store.delete(first)).reason());
		assertEquals(Reason.GONE, assertThrows(PresetException.class, () -> store.overwrite(first, changed)).reason());
	}

	@Test
	void brokenFilesAreSkippedAndLeftAlone() throws Exception {
		PresetStore store = store();
		PresetStore.Entry good = store.add("good", settings(), NAMES);
		Path dir = store.dir();
		Files.writeString(dir.resolve("broken.json"), "{oops");
		Files.writeString(dir.resolve("large.json"), " ".repeat(PresetCodec.MAX_BYTES + 1));
		Files.writeString(dir.resolve("note.txt"), "x");
		Files.createDirectory(dir.resolve("folder.json"));
		PresetStore.Listing listing = store.load(NAMES);
		assertEquals(List.of("good"), listing.entries().stream().map(PresetStore.Entry::name).toList());
		assertEquals(Set.of(Reason.BROKEN, Reason.TOO_LARGE),
				Set.copyOf(listing.skipped().stream().map(PresetStore.Skipped::reason).toList()));
		// 読めなくなったファイルは、上書きも削除もしない
		Files.writeString(good.file(), "{oops");
		assertEquals(Reason.GONE,
				assertThrows(PresetException.class, () -> store.overwrite(good, settings())).reason());
		assertEquals(Reason.GONE, assertThrows(PresetException.class, () -> store.delete(good)).reason());
		assertEquals("{oops", Files.readString(good.file()));
		assertEquals("{oops", Files.readString(dir.resolve("broken.json")));
		// 新しく足しても、壊れたファイルの番号は使わない
		assertFalse(store.add("next", settings(), NAMES).file().equals(good.file()));
	}

	@Test
	void duplicateNamesInFilesGetNumbers() throws Exception {
		PresetStore store = store();
		PresetStore.Entry entry = store.add("same", settings(), NAMES);
		Files.copy(entry.file(), store.dir().resolve("shared.json"));
		assertEquals(List.of("same", "same (2)"),
				store.load(NAMES).entries().stream().map(PresetStore.Entry::name).toList());
	}

	@Test
	void stopsAtTheLimit() throws Exception {
		PresetStore store = store();
		for (int i = 0; i < PresetStore.MAX_PRESETS; i++) {
			store.add("", settings(), NAMES);
		}
		assertEquals(Reason.LIMIT,
				assertThrows(PresetException.class, () -> store.add("", settings(), NAMES)).reason());
		Files.copy(store.dir().resolve("preset-0001.json"), store.dir().resolve("zz.json"));
		assertEquals(PresetStore.MAX_PRESETS, store.load(NAMES).entries().size());
	}

	@Test
	void doesNotFollowSymbolicLinks() throws Exception {
		PresetStore store = store();
		store.add("a", settings(), NAMES);
		Path outside = temp.resolve("outside.json");
		Files.copy(store.dir().resolve("preset-0001.json"), outside);
		try {
			Files.createSymbolicLink(store.dir().resolve("link.json"), outside);
		} catch (IOException | UnsupportedOperationException e) {
			assumeTrue(false, "この環境ではリンクを作れない");
		}
		assertEquals(1, store.load(NAMES).entries().size());
	}
}
