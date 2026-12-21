/*
 *  Che779 Android - báo cho các tiến trình game biết giao diện chính của ứng dụng đang ở phía trước,
 *  để bong bóng nổi tự ẩn đi thay vì đè lên Thư viện, Phiên, Khác...
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;

public final class UiFront {
	private static final String FILE = "ui_front.mark";
	/** Dấu hiệu quá cũ (tiến trình chính bị tắt đột ngột) thì coi như giao diện không còn ở phía trước. */
	private static final long FRESH_MS = 6000;
	private static final long BEAT_MS = 2000;

	private UiFront() {
	}

	/** Gọi một lần ở tiến trình chính: theo dõi các màn hình thuộc tiến trình này (không phải màn game). */
	public static void install(Application app) {
		final Handler h = new Handler(Looper.getMainLooper());
		final int[] started = {0};
		final Runnable[] beat = new Runnable[1];
		beat[0] = new Runnable() {
			@Override
			public void run() {
				if (started[0] > 0) {
					write(app, true);
					h.postDelayed(this, BEAT_MS);
				}
			}
		};
		app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
			@Override
			public void onActivityStarted(Activity a) {
				if (a instanceof MicroActivity) {
					return;
				}
				if (started[0]++ == 0) {
					h.removeCallbacks(beat[0]);
					beat[0].run();
				}
			}

			@Override
			public void onActivityStopped(Activity a) {
				if (a instanceof MicroActivity) {
					return;
				}
				if (started[0] > 0 && --started[0] == 0) {
					h.removeCallbacks(beat[0]);
					write(app, false);
				}
			}

			@Override
			public void onActivityCreated(Activity a, Bundle b) {
			}

			@Override
			public void onActivityResumed(Activity a) {
			}

			@Override
			public void onActivityPaused(Activity a) {
			}

			@Override
			public void onActivitySaveInstanceState(Activity a, Bundle b) {
			}

			@Override
			public void onActivityDestroyed(Activity a) {
			}
		});
	}

	private static void write(Context c, boolean front) {
		try {
			File f = new File(c.getFilesDir(), FILE);
			try (FileOutputStream o = new FileOutputStream(f)) {
				o.write(front ? '1' : '0');
			}
			f.setLastModified(System.currentTimeMillis());
		} catch (Throwable ignored) {
		}
	}

	/** Đọc từ tiến trình game: giao diện chính có đang ở phía trước không. */
	public static boolean isFront(Context c) {
		try {
			File f = new File(c.getFilesDir(), FILE);
			if (!f.exists() || System.currentTimeMillis() - f.lastModified() > FRESH_MS) {
				return false;
			}
			try (java.io.FileInputStream i = new java.io.FileInputStream(f)) {
				return i.read() == '1';
			}
		} catch (Throwable e) {
			return false;
		}
	}
}
