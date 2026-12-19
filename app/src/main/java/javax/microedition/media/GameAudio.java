/*
 *  Che779 Android - công tắc tắt tiếng chung cho mọi bộ phát âm thanh của game.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.media;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class GameAudio {
	private static volatile boolean muted;
	private static final Map<BasePlayer, Boolean> LIVE = Collections.synchronizedMap(new WeakHashMap<>());

	private GameAudio() {
	}

	static void register(BasePlayer p) {
		LIVE.put(p, Boolean.TRUE);
	}

	static boolean isMuted() {
		return muted;
	}

	public static boolean muted() {
		return muted;
	}

	/** Bật hoặc tắt tiếng mọi bộ phát đang có và các bộ phát mở sau đó. */
	public static void setMuted(boolean m) {
		muted = m;
		java.util.List<BasePlayer> copy;
		synchronized (LIVE) {
			copy = new java.util.ArrayList<>(LIVE.keySet());
		}
		for (BasePlayer p : copy) {
			p.refreshVolume();
		}
	}
}
