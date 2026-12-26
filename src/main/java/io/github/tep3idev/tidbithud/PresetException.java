package io.github.tep3idev.tidbithud;

/** プリセットを読めない・保存できないときの理由。 */
public final class PresetException extends Exception {
	public enum Reason {
		/** 大きさの上限を超えている。 */
		TOO_LARGE,
		/** 形が壊れている。 */
		BROKEN,
		/** Tidbit HUD のプリセットではない（印が無い）。 */
		NOT_PRESET,
		/** 新しい版の Tidbit HUD で作られている。 */
		TOO_NEW,
		/** 数の上限。 */
		LIMIT,
		/** 対象のファイルが無い・外から書き換えられた。 */
		GONE,
		/** 読み書きの失敗。 */
		IO
	}

	private final Reason reason;

	public PresetException(Reason reason) {
		super(reason.name());
		this.reason = reason;
	}

	public PresetException(Reason reason, Throwable cause) {
		super(reason.name(), cause);
		this.reason = reason;
	}

	public Reason reason() {
		return reason;
	}
}
