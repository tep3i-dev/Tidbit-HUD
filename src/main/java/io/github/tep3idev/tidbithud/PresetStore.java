package io.github.tep3idev.tidbithud;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.tep3idev.tidbithud.PresetException.Reason;

/**
 * 自分のプリセットのフォルダ（1 プリセット 1 ファイルの JSON）。読み書き・削除はフォルダの直下の .json の普通のファイルだけで、
 * シンボリックリンクはたどらない。ファイル名は表示名と関係ない連番。壊れたファイルは飛ばすだけで、消しも書き換えもしない。
 */
public final class PresetStore {
	/** 一覧に出すプリセットの数の上限。 */
	public static final int MAX_PRESETS = 100;
	/** 一覧を作るときに中を読むファイルの数の上限。 */
	private static final int MAX_SCANNED = 500;
	private static final Pattern NUMBERED = Pattern.compile("preset-(\\d{1,8})\\.json");

	/** 一覧の 1 つ。 */
	public record Entry(Path file, UserPreset preset) {
		public String name() {
			return preset.name();
		}
	}

	/** 読めなくて飛ばしたファイル。 */
	public record Skipped(Path file, Reason reason) {
	}

	public record Listing(List<Entry> entries, List<Skipped> skipped) {
	}

	private final Path dir;
	private final PresetCodec codec;

	public PresetStore(Path dir, PresetCodec codec) {
		this.dir = dir.toAbsolutePath().normalize();
		this.codec = codec;
	}

	public Path dir() {
		return dir;
	}

	/** ファイル名の順の一覧。同じ名前のファイルが混ざっていたら、後のものの表示名に番号を付ける。 */
	public Listing load(IntFunction<String> defaultName) {
		List<Entry> entries = new ArrayList<>();
		List<Skipped> skipped = new ArrayList<>();
		Set<String> names = new HashSet<>();
		List<Path> files = files();
		for (int i = 0; i < files.size(); i++) {
			Path file = files.get(i);
			if (entries.size() >= MAX_PRESETS || i >= MAX_SCANNED) {
				skipped.add(new Skipped(file, Reason.LIMIT));
				continue;
			}
			try {
				UserPreset read = read(file);
				String name = read.name().isEmpty() ? PresetNames.numbered(defaultName, names)
						: PresetNames.unique(read.name(), names);
				names.add(name);
				entries.add(new Entry(file, new UserPreset(name, read.settings())));
			} catch (PresetException e) {
				skipped.add(new Skipped(file, e.reason()));
			}
		}
		return new Listing(entries, skipped);
	}

	/** 直下の .json の普通のファイル（名前の順）。 */
	private List<Path> files() {
		List<Path> files = new ArrayList<>();
		if (!Files.isDirectory(dir)) {
			return files;
		}
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
			for (Path file : stream) {
				if (isPresetFile(file)) {
					files.add(file);
				}
			}
		} catch (IOException | java.nio.file.DirectoryIteratorException e) {
			// 読めたところまで
		}
		files.sort((a, b) -> a.getFileName().toString().compareTo(b.getFileName().toString()));
		return files;
	}

	private boolean isPresetFile(Path file) {
		return dir.equals(file.getParent()) && file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")
				&& Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS);
	}

	private UserPreset read(Path file) throws PresetException {
		try {
			if (Files.size(file) > PresetCodec.MAX_BYTES) {
				throw new PresetException(Reason.TOO_LARGE);
			}
			byte[] bytes;
			try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
				bytes = in.readNBytes(PresetCodec.MAX_BYTES + 1);
			}
			if (bytes.length > PresetCodec.MAX_BYTES) {
				throw new PresetException(Reason.TOO_LARGE);
			}
			return codec.decode(new String(bytes, StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new PresetException(Reason.IO, e);
		}
	}

	/** 新しいプリセットを足す。name が空なら「マイプリセット 1」のような空いている番号の名前にする。 */
	public Entry add(String name, PresetSettings settings, IntFunction<String> defaultName) throws PresetException {
		List<Entry> entries = load(defaultName).entries();
		if (entries.size() >= MAX_PRESETS) {
			throw new PresetException(Reason.LIMIT);
		}
		Set<String> names = names(entries, null);
		String cleaned = PresetNames.clean(name);
		String unique = cleaned.isEmpty() ? PresetNames.numbered(defaultName, names) : PresetNames.unique(cleaned, names);
		UserPreset preset = new UserPreset(unique, settings.copy());
		Path file = newFile();
		write(file, codec.encode(preset), false);
		return new Entry(file, preset);
	}

	/** 文字（クリップボード）から 1 つ足す。 */
	public Entry addText(String text, IntFunction<String> defaultName) throws PresetException {
		UserPreset preset = codec.decode(text);
		return add(preset.name(), preset.settings(), defaultName);
	}

	/** 書き出す文字。 */
	public String export(Entry entry) throws PresetException {
		return codec.encode(entry.preset());
	}

	/** 中身を置き換える（名前とファイルはそのまま）。 */
	public Entry overwrite(Entry entry, PresetSettings settings) throws PresetException {
		verify(entry);
		UserPreset preset = new UserPreset(entry.name(), settings.copy());
		write(entry.file(), codec.encode(preset), true);
		return new Entry(entry.file(), preset);
	}

	/** 名前を変える。掃除して空になる名前なら何もしない（元の entry を返す）。 */
	public Entry rename(Entry entry, String name, IntFunction<String> defaultName) throws PresetException {
		String cleaned = PresetNames.clean(name);
		if (cleaned.isEmpty() || cleaned.equals(entry.name())) {
			return entry;
		}
		verify(entry);
		Set<String> names = names(load(defaultName).entries(), entry.file());
		UserPreset preset = new UserPreset(PresetNames.unique(cleaned, names), entry.preset().settings());
		write(entry.file(), codec.encode(preset), true);
		return new Entry(entry.file(), preset);
	}

	public void delete(Entry entry) throws PresetException {
		verify(entry);
		try {
			Files.delete(entry.file());
		} catch (IOException e) {
			throw new PresetException(Reason.IO, e);
		}
	}

	private static Set<String> names(List<Entry> entries, Path except) {
		Set<String> names = new HashSet<>();
		for (Entry entry : entries) {
			if (!entry.file().equals(except)) {
				names.add(entry.name());
			}
		}
		return names;
	}

	/** 書き換え・削除の前に、対象がいまも直下の読めるプリセットかを確かめる。 */
	private void verify(Entry entry) throws PresetException {
		if (!isPresetFile(entry.file())) {
			throw new PresetException(Reason.GONE);
		}
		try {
			read(entry.file());
		} catch (PresetException e) {
			throw new PresetException(Reason.GONE, e);
		}
	}

	/** まだ使われていない連番のファイル。いちばん大きい番号の次にして、一覧の後ろに出るようにする。 */
	private Path newFile() {
		int max = 0;
		for (Path file : files()) {
			Matcher matcher = NUMBERED.matcher(file.getFileName().toString());
			if (matcher.matches()) {
				max = Math.max(max, Integer.parseInt(matcher.group(1)));
			}
		}
		Path file;
		do {
			file = dir.resolve(String.format(Locale.ROOT, "preset-%04d.json", ++max));
		} while (Files.exists(file, LinkOption.NOFOLLOW_LINKS));
		return file;
	}

	/** フォルダが無ければ作る。 */
	public void createDir() throws PresetException {
		try {
			if (!Files.isDirectory(dir)) {
				Files.createDirectories(dir);
			}
		} catch (IOException e) {
			throw new PresetException(Reason.IO, e);
		}
	}

	/** 一時ファイルに書いてから置き換える。replace が false なら、既にあるファイルは置き換えない。 */
	private void write(Path file, String text, boolean replace) throws PresetException {
		createDir();
		Path temp = null;
		try {
			temp = Files.createTempFile(dir, "preset-", ".tmp");
			Files.writeString(temp, text, StandardCharsets.UTF_8);
			if (!replace) {
				Files.move(temp, file);
				return;
			}
			try {
				Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			throw new PresetException(Reason.IO, e);
		} finally {
			if (temp != null) {
				try {
					Files.deleteIfExists(temp);
				} catch (IOException e) {
					// 一時ファイルは .json ではないので一覧には出ない
				}
			}
		}
	}
}
