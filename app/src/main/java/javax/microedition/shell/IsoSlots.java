/*
 *  Che779 Android - chế độ Cô lập: ba tiến trình dự phòng (:midlet1 đến :midlet3) ngoài tiến trình chính :midlet.
 *  Mỗi tiến trình có bộ nhớ, danh sách phiên và dịch vụ riêng, nên game treo hay hết bộ nhớ không kéo các tiến trình khác.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.List;

public final class IsoSlots {
	/** Số tiến trình cô lập tối đa. */
	public static final int COUNT = 3;
	public static final String EXTRA_ISOLATED = "che779_isolated";
	public static final String PREF_ISOLATE_ALL = "che779_isolate_all";

	private static volatile int current = -1;

	private IsoSlots() {
	}

	/** Số thứ tự tiến trình hiện tại: 0 là tiến trình chính (:midlet), 1 đến COUNT là tiến trình cô lập. */
	public static int current() {
		int c = current;
		if (c < 0) {
			c = slotOfProcessName(processName());
			current = c;
		}
		return c;
	}

	static int slotOfProcessName(String name) {
		if (name == null) {
			return 0;
		}
		for (int s = 1; s <= COUNT; s++) {
			if (name.endsWith(":midlet" + s)) {
				return s;
			}
		}
		return 0;
	}

	private static String processName() {
		try {
			if (Build.VERSION.SDK_INT >= 28) {
				return Application.getProcessName();
			}
			try (BufferedReader r = new BufferedReader(new FileReader("/proc/self/cmdline"))) {
				String line = r.readLine();
				return line == null ? null : line.trim();
			}
		} catch (Exception e) {
			return null;
		}
	}

	public static Class<? extends MicroActivity> activity(int slot) {
		switch (slot) {
			case 1:
				return MicroActivityIso1.class;
			case 2:
				return MicroActivityIso2.class;
			case 3:
				return MicroActivityIso3.class;
			default:
				return MicroActivity.class;
		}
	}

	public static Class<? extends BubbleService> service(int slot) {
		switch (slot) {
			case 1:
				return BubbleServiceIso1.class;
			case 2:
				return BubbleServiceIso2.class;
			case 3:
				return BubbleServiceIso3.class;
			default:
				return BubbleService.class;
		}
	}

	/** Tên tệp danh sách phiên của một tiến trình. */
	static String tasksFile(int slot) {
		return slot == 0 ? "running_tasks.txt" : "running_tasks_" + slot + ".txt";
	}

	/** Tiến trình của slot này còn sống không (không biết thì coi là còn sống). */
	public static boolean alive(Context c, int slot) {
		try {
			ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
			List<ActivityManager.RunningAppProcessInfo> ps = am == null ? null : am.getRunningAppProcesses();
			if (ps == null) {
				return true;
			}
			String suffix = slot == 0 ? ":midlet" : ":midlet" + slot;
			for (ActivityManager.RunningAppProcessInfo p : ps) {
				if (p.processName != null && p.processName.endsWith(suffix)) {
					return true;
				}
			}
			return false;
		} catch (Exception e) {
			return true;
		}
	}

	/** Slot cô lập còn trống đầu tiên (1 đến COUNT), hoặc 0 nếu đã hết chỗ. */
	public static int freeSlot(Context c) {
		for (int s = 1; s <= COUNT; s++) {
			if (!alive(c, s)) {
				return s;
			}
		}
		return 0;
	}

	public static boolean isolateAllPreferred(Context c) {
		try {
			return androidx.preference.PreferenceManager.getDefaultSharedPreferences(c)
					.getBoolean(PREF_ISOLATE_ALL, false);
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * Intent mở game. Cô lập thì dùng tiến trình trống đầu tiên; hết chỗ thì mở ở tiến trình chính và báo cho người dùng.
	 */
	public static Intent launchIntent(Context c, Uri data, boolean isolated) {
		int slot = 0;
		if (isolated || isolateAllPreferred(c)) {
			slot = freeSlot(c);
			if (slot == 0) {
				android.widget.Toast.makeText(c, "Đã dùng hết " + COUNT + " tiến trình cô lập, game mở ở tiến trình chính",
						android.widget.Toast.LENGTH_LONG).show();
			}
		}
		return new Intent(Intent.ACTION_DEFAULT, data, c, activity(slot));
	}
}
