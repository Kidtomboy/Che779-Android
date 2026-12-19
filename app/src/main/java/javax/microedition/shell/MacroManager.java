/*
 *  Che779 Emulator - macro phím: ghi lại thao tác trên bàn phím Che779 rồi phát lại (có đồng bộ nhóm khi bật).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ghi và phát macro phím cho tab đang chọn. Chạy trên luồng giao diện. */
final class MacroManager {
	private static final long LOOP_GAP_MS = 300;

	private final MicroActivity act;
	private final Handler handler = new Handler(Looper.getMainLooper());
	/** Mã cho thao tác chạm: TOUCH_BASE + hành động MotionEvent (0 chạm xuống, 1 nhấc, 2 kéo). */
	static final int TOUCH_BASE = -1000;
	/**
	 * Mỗi phần tử: {độ trễ ms so với lúc bắt đầu, mã phím, 1 = nhấn / 0 = nhả, x, y}. Với thao tác chạm,
	 * mã là TOUCH_BASE + hành động, x và y là vị trí theo phần nghìn của màn hình game.
	 */
	private final List<long[]> events = new ArrayList<>();
	private final Set<Integer> held = new HashSet<>();
	private boolean recording;
	private float speed = 1f;
	private boolean playing;
	private boolean touching;
	private float lastTx, lastTy;
	private long startedAt;

	MacroManager(MicroActivity act) {
		this.act = act;
	}

	boolean isRecording() {
		return recording;
	}

	boolean isPlaying() {
		return playing;
	}

	/** Được gọi mỗi khi bàn phím Che779 gửi phím (không gọi khi đang phát). */
	void onKey(int code, boolean down) {
		if (recording) {
			events.add(new long[]{SystemClock.uptimeMillis() - startedAt, code, down ? 1 : 0, 0, 0});
		}
	}

	private long lastMoveAt;

	/** Ghi một thao tác chạm trên màn hình game; fx, fy trong khoảng 0 đến 1. */
	void onTouch(int action, float fx, float fy) {
		if (!recording || (action != 0 && action != 1 && action != 2)) {
			return;
		}
		long t = SystemClock.uptimeMillis() - startedAt;
		if (action == 2) {
			if (t - lastMoveAt < 40) {
				return;
			}
			lastMoveAt = t;
		}
		events.add(new long[]{t, TOUCH_BASE + action, action == 1 ? 0 : 1,
				Math.round(Math.max(0f, Math.min(1f, fx)) * 1000), Math.round(Math.max(0f, Math.min(1f, fy)) * 1000)});
	}

	/** Danh sách bước của macro tab {@code slot} để người dùng xem và sửa. */
	List<long[]> steps(int slot) {
		load(slot);
		return new ArrayList<>(events);
	}

	/** Thay toàn bộ macro tab {@code slot} bằng danh sách đã sửa (sắp lại theo thời gian). */
	void replace(int slot, List<long[]> steps) {
		stop();
		events.clear();
		events.addAll(steps);
		java.util.Collections.sort(events, (a, b) -> Long.compare(a[0], b[0]));
		if (events.isEmpty()) {
			prefs().edit().remove(key(slot)).apply();
		} else {
			save(slot);
		}
	}

	static String describe(long[] e) {
		String t = String.format(java.util.Locale.US, "%.2fs", e[0] / 1000.0);
		if (e[1] <= TOUCH_BASE + 2 && e[1] >= TOUCH_BASE) {
			String what = e[1] == TOUCH_BASE ? "Chạm xuống" : e[1] == TOUCH_BASE + 1 ? "Nhấc tay" : "Kéo";
			return t + " · " + what + " (" + e[3] / 10 + "%, " + e[4] / 10 + "%)";
		}
		return t + " · " + (e[2] == 1 ? "Nhấn" : "Nhả") + " phím " + e[1];
	}

	void startRecording() {
		stop();
		events.clear();
		startedAt = SystemClock.uptimeMillis();
		recording = true;
	}

	/** Dừng ghi và lưu cho tab có số {@code slot}. @return số lần bấm đã ghi (mỗi lần bấm gồm nhấn và nhả) */
	int stopRecording(int slot) {
		recording = false;
		save(slot);
		return presses();
	}

	private int presses() {
		int n = 0;
		for (long[] e : events) {
			if (e[2] == 1 && e[1] != TOUCH_BASE + 2) {
				n++;
			}
		}
		return n;
	}

	/** Số lần bấm của macro đã lưu cho tab {@code slot}. */
	int pressCount(int slot) {
		load(slot);
		return presses();
	}

	boolean has(int slot) {
		load(slot);
		return !events.isEmpty();
	}

	void clear(int slot) {
		stop();
		events.clear();
		prefs().edit().remove(key(slot)).apply();
	}

	/** @param times số lần phát; 0 = lặp liên tục tới khi bấm dừng */
	void play(int slot, int times) {
		stop();
		load(slot);
		if (events.isEmpty()) {
			return;
		}
		playing = true;
		round(times);
	}

	private void round(final int times) {
		if (!playing) {
			return;
		}
		long last = 0;
		for (final long[] e : events) {
			last = Math.max(last, Math.round(e[0] / speed));
			handler.postDelayed(() -> {
				if (!playing) {
					return;
				}
				int code = (int) e[1];
				boolean down = e[2] == 1;
				if (code <= TOUCH_BASE + 2 && code >= TOUCH_BASE) {
					int action = code - TOUCH_BASE;
					touching = action != 1;
					lastTx = e[3] / 1000f;
					lastTy = e[4] / 1000f;
					act.injectTouch(action, e[3] / 1000f, e[4] / 1000f);
					return;
				}
				if (down) {
					held.add(code);
				} else {
					held.remove(code);
				}
				act.sendKey(code, down);
			}, Math.round(e[0] / speed));
		}
		handler.postDelayed(() -> {
			if (!playing) {
				return;
			}
			if (times == 1) {
				stop();
				return;
			}
			round(times == 0 ? 0 : times - 1);
		}, last + LOOP_GAP_MS);
	}

	/** Dừng ghi/phát và nhả mọi phím đang giữ. */
	void stop() {
		boolean wasPlaying = playing;
		playing = false;
		recording = false;
		handler.removeCallbacksAndMessages(null);
		if (wasPlaying) {
			for (Integer c : new ArrayList<>(held)) {
				act.sendKey(c, false);
			}
		}
		held.clear();
		if (wasPlaying && touching) {
			act.injectTouch(1, lastTx, lastTy);
		}
		touching = false;
	}

	private SharedPreferences prefs() {
		return act.getSharedPreferences("che779_macro", android.content.Context.MODE_PRIVATE);
	}

	private static String key(int slot) {
		return "tab_" + slot;
	}

	private void save(int slot) {
		StringBuilder sb = new StringBuilder();
		for (long[] e : events) {
			sb.append(e[0]).append(',').append(e[1]).append(',').append(e[2]).append(',').append(e[3]).append(',')
					.append(e[4]).append(';');
		}
		prefs().edit().putString(key(slot), sb.toString()).apply();
	}

	private void load(int slot) {
		events.clear();
		String s = prefs().getString(key(slot), "");
		if (s == null || s.isEmpty()) {
			return;
		}
		try {
			for (String part : s.split(";")) {
				if (part.isEmpty()) {
					continue;
				}
				String[] f = part.split(",");
				events.add(new long[]{Long.parseLong(f[0]), Long.parseLong(f[1]), Long.parseLong(f[2]),
						f.length > 3 ? Long.parseLong(f[3]) : 0, f.length > 4 ? Long.parseLong(f[4]) : 0});
			}
		} catch (NumberFormatException ex) {
			events.clear();
		}
	}


	/** Tốc độ phát: 0.5, 1, 2 lần. */
	void setSpeed(float s) {
		speed = s <= 0 ? 1f : s;
	}

	float speed() {
		return speed;
	}

	private static String encode(List<long[]> list) {
		StringBuilder sb = new StringBuilder();
		for (long[] e : list) {
			sb.append(e[0]).append(',').append(e[1]).append(',').append(e[2]).append(',').append(e[3]).append(',')
					.append(e[4]).append(';');
		}
		return sb.toString();
	}

	private static List<long[]> decode(String s) {
		List<long[]> out = new ArrayList<>();
		if (s == null || s.isEmpty()) {
			return out;
		}
		try {
			for (String part : s.split(";")) {
				if (part.isEmpty()) {
					continue;
				}
				String[] f = part.split(",");
				out.add(new long[]{Long.parseLong(f[0]), Long.parseLong(f[1]), Long.parseLong(f[2]),
						f.length > 3 ? Long.parseLong(f[3]) : 0, f.length > 4 ? Long.parseLong(f[4]) : 0});
			}
		} catch (NumberFormatException ex) {
			out.clear();
		}
		return out;
	}

	/** Tên các macro đã lưu có đặt tên, dùng chung giữa các tab. */
	List<String> savedNames() {
		List<String> l = new ArrayList<>();
		String s = prefs().getString("lib_names", "");
		if (s != null) {
			for (String n : s.split("\n")) {
				if (!n.isEmpty()) {
					l.add(n);
				}
			}
		}
		return l;
	}

	int savedSteps(String name) {
		int n = 0;
		for (long[] e : decode(prefs().getString("lib_" + name, ""))) {
			if (e[2] == 1 && e[1] != TOUCH_BASE + 2) {
				n++;
			}
		}
		return n;
	}

	/** Lưu macro hiện có của tab {@code slot} thành macro có tên. @return false nếu tab chưa có macro. */
	boolean saveNamed(int slot, String name) {
		load(slot);
		name = name.replace('\n', ' ').trim();
		if (events.isEmpty() || name.isEmpty()) {
			return false;
		}
		List<String> names = savedNames();
		if (!names.contains(name)) {
			names.add(name);
		}
		prefs().edit().putString("lib_" + name, encode(events))
				.putString("lib_names", android.text.TextUtils.join("\n", names)).apply();
		return true;
	}

	/** Chép macro có tên vào tab {@code slot} để phát. */
	boolean useNamed(int slot, String name) {
		List<long[]> l = decode(prefs().getString("lib_" + name, ""));
		if (l.isEmpty()) {
			return false;
		}
		stop();
		events.clear();
		events.addAll(l);
		save(slot);
		return true;
	}

	void deleteNamed(String name) {
		List<String> names = savedNames();
		names.remove(name);
		prefs().edit().remove("lib_" + name).putString("lib_names", android.text.TextUtils.join("\n", names)).apply();
	}

	/** Đã hiện cảnh báo lần đầu chưa. */
	boolean warned() {
		return prefs().getBoolean("warned", false);
	}

	void setWarned() {
		prefs().edit().putBoolean("warned", true).apply();
	}
}
