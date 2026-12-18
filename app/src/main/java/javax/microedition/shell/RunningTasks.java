/*
 *  Che779 Emulator - danh sách tác vụ (game) đang chạy, chia sẻ giữa tiến trình :midlet (ghi) và màn hình chính (đọc).
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public final class RunningTasks {
	private static final String FILE = "running_tasks.txt";

	public static final class Task {
		public final int id;
		public final String name;
		public final long startedAt;
		public final com.che779.core.SessionState state;
		public final boolean locked;
		public final boolean online;
		public final String appPath;

		Task(int id, String name, long startedAt, com.che779.core.SessionState state, boolean locked, boolean online, String appPath) {
			this.id = id;
			this.name = name;
			this.startedAt = startedAt;
			this.state = state;
			this.locked = locked;
			this.online = online;
			this.appPath = appPath;
		}

		public long elapsedMs() {
			return Math.max(0, SystemClock.elapsedRealtime() - startedAt);
		}
	}

	private RunningTasks() {
	}

	/** Gọi từ tiến trình :midlet mỗi khi danh sách tab thay đổi. */
	public static final String EXTRA_OPEN_TAB = "che779_open_tab";

	/** Mở lại màn hình game và chọn đúng tab. Tiến trình game phải còn sống. */
	public static void openTab(Context c, int id) {
		try {
			Intent i = new Intent(c, MicroActivity.class);
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
			i.putExtra(EXTRA_OPEN_TAB, id);
			c.startActivity(i);
		} catch (Exception ignored) {
		}
	}

	public static synchronized void publish(Context c) {
		if (c == null) {
			return;
		}
		try {
			TaskCore.syncNames();
			String text = com.che779.core.SessionCodec.encode(TaskCore.STORE.snapshot());
			File f = new File(c.getFilesDir(), FILE);
			File tmp = new File(c.getFilesDir(), FILE + ".tmp");
			try (FileOutputStream out = new FileOutputStream(tmp)) {
				out.write(text.getBytes("UTF-8"));
			}
			if (!tmp.renameTo(f)) {
				f.delete();
				tmp.renameTo(f);
			}
		} catch (Exception ignored) {
		}
	}

	/** Gọi từ tiến trình chính. Trả về rỗng nếu tiến trình game không còn sống. */
	public static List<Task> read(Context c) {
		List<Task> list = new ArrayList<>();
		File f = new File(c.getFilesDir(), FILE);
		if (!f.exists()) {
			return list;
		}
		if (!gameProcessAlive(c)) {
			f.delete();
			return list;
		}
		try (java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
				FileInputStream in = new FileInputStream(f)) {
			byte[] chunk = new byte[4096];
			int n;
			while ((n = in.read(chunk)) > 0) {
				buf.write(chunk, 0, n);
			}
			for (com.che779.core.SessionInfo i : com.che779.core.SessionCodec.decode(buf.toString("UTF-8"))) {
				list.add(new Task(i.id, i.name, i.startedAt, i.state, i.locked, i.online, i.appPath));
			}
		} catch (Exception ignored) {
		}
		return list;
	}

	private static boolean gameProcessAlive(Context c) {
		try {
			ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
			List<ActivityManager.RunningAppProcessInfo> ps = am == null ? null : am.getRunningAppProcesses();
			if (ps == null) {
				return true;
			}
			for (ActivityManager.RunningAppProcessInfo p : ps) {
				if (p.processName != null && p.processName.endsWith(":midlet")) {
					return true;
				}
			}
			return false;
		} catch (Exception e) {
			return true;
		}
	}

	/** Về màn hình menu, game vẫn chạy nền; quay lại bằng chip Tác vụ ở trang chủ. */
	public static void goHome(Context c) {
		try {
			Intent i = new Intent(c, ru.playsoftware.j2meloader.MainActivity.class);
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
			c.startActivity(i);
		} catch (Exception ignored) {
		}
	}

	/** id = 0: đóng tất cả. */
	public static void requestClose(Context c, int id) {
		try {
			if (id == 0) {
				BubbleService.quitGames(c);
			} else {
				c.startService(new Intent(c, BubbleService.class).setAction(BubbleService.ACTION_CLOSE).putExtra("id", id));
			}
		} catch (Exception ignored) {
		}
	}

	/** Gửi lệnh tạm dừng, tiếp tục, khoá hoặc mở khoá tới tiến trình game; cổng lệnh quyết định có làm hay không. */
	public static void requestCommand(Context c, com.che779.core.CommandType type, int id) {
		String action;
		switch (type) {
			case PAUSE:
				action = BubbleService.ACTION_PAUSE;
				break;
			case RESUME:
				action = BubbleService.ACTION_RESUME;
				break;
			case LOCK:
				action = BubbleService.ACTION_LOCK;
				break;
			case UNLOCK:
				action = BubbleService.ACTION_UNLOCK;
				break;
			default:
				return;
		}
		try {
			c.startService(new Intent(c, BubbleService.class).setAction(action).putExtra("id", id));
		} catch (Exception ignored) {
		}
	}

	public static String formatElapsed(long ms) {
		return BubbleService.formatElapsed(ms);
	}
}
