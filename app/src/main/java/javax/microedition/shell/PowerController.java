/*
 *  Che779 Emulator - chế độ pin (bình thường, tiết kiệm, siêu tiết kiệm, headless) và tự ngủ khi không chạm.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

final class PowerController {
	private final MicroActivity a;
	private int mode;
	private boolean prefApplied;
	private boolean skipBack;
	private boolean sleeping;
	private TextView sleepView;
	private int treoBeforeSleep;
	private final Runnable sleepRunnable = this::enterSleep;

	PowerController(MicroActivity activity) {
		a = activity;
	}

	int mode() {
		return mode;
	}

	boolean isSleeping() {
		return sleeping;
	}

	/** Áp dụng chế độ pin / headless chọn trong Cài đặt, một lần cho mỗi activity. */
	void applyPrefs() {
		if (prefApplied || Session.count() == 0) {
			return;
		}
		prefApplied = true;
		android.content.SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(a);
		MidletClock.setSpeedPercent(p.getInt("game_speed_pct", 100));
		int m = 0;
		try {
			m = Integer.parseInt(p.getString("pref_power_mode", "0"));
		} catch (NumberFormatException ignored) {
		}
		if (p.getBoolean("pref_headless", false)) {
			m = 3;
		}
		if (m > 0) {
			skipBack = true;
			apply(m);
			skipBack = false;
		}
	}

	void apply(int newMode) {
		mode = newMode;
		if (newMode == 0) {
			for (Session t : Session.all()) {
				if (t.fpsBackup >= 0) {
					t.dc.fpsLimit = t.fpsBackup;
					t.fpsBackup = -1;
				}
			}
			Session.setTreo(0);
		} else {
			int fps = newMode == 1 ? 20 : 8;
			for (Session t : Session.all()) {
				if (t.fpsBackup < 0) {
					t.fpsBackup = t.dc.fpsLimit;
				}
				if (newMode != 3) {
					t.dc.fpsLimit = fps;
				}
			}
			Session.setTreo(newMode == 3 ? 2 : 1);
		}
		if (newMode == 3) {
			a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			if (!skipBack) {
				a.moveTaskToBack(true);
			}
		}
		BubbleService.refresh(a.getApplicationContext());
	}

	/** Dùng cho ô Cài đặt nhanh. */
	void cycle() {
		a.postUi(() -> apply((mode + 1) % MicroActivity.POWER_NAMES.length), 0);
	}

	void showDialog() {
		new DialogGate.Builder(a)
				.setTitle("Chế độ pin")
				.setSingleChoiceItems(MicroActivity.POWER_NAMES, mode, (d, w) -> {
					d.dismiss();
					apply(w);
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private int sleepDelayMs() {
		try {
			String v = PreferenceManager.getDefaultSharedPreferences(a).getString("pref_auto_sleep_sec", "0");
			return Integer.parseInt(v.trim()) * 1000;
		} catch (Exception e) {
			return 0;
		}
	}

	void cancelSleepTimer() {
		a.removeUi(sleepRunnable);
	}

	void resetSleepTimer() {
		cancelSleepTimer();
		int delay = sleepDelayMs();
		if (!sleeping && delay > 0 && a.isVisible() && !a.isFloating()) {
			a.postUi(sleepRunnable, delay);
		}
	}

	/** Màn hình đen, không vẽ: game vẫn chạy nhưng máy gần như không phải làm gì. */
	void enterSleep() {
		ViewGroup frame = a.frameView();
		if (sleeping || frame == null) {
			return;
		}
		sleeping = true;
		treoBeforeSleep = Session.treo;
		Session.setTreo(2);
		WindowManager.LayoutParams lp = a.getWindow().getAttributes();
		lp.screenBrightness = 0.01f;
		a.getWindow().setAttributes(lp);
		sleepView = new TextView(a);
		sleepView.setBackgroundColor(0xFF000000);
		sleepView.setTextColor(0xFF6B7380);
		sleepView.setGravity(android.view.Gravity.CENTER);
		sleepView.setText("Ấn vào đây để trở lại game");
		sleepView.setOnClickListener(v -> wake());
		frame.addView(sleepView, new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
	}

	void wake() {
		if (!sleeping) {
			return;
		}
		sleeping = false;
		ViewGroup frame = a.frameView();
		if (sleepView != null && frame != null) {
			frame.removeView(sleepView);
		}
		sleepView = null;
		Session.setTreo(treoBeforeSleep);
		WindowManager.LayoutParams lp = a.getWindow().getAttributes();
		lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
		a.getWindow().setAttributes(lp);
		resetSleepTimer();
	}
}
