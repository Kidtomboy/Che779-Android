/*
 *  Che779 Emulator - danh sách tác vụ (game) đang chạy, chia sẻ giữa tiến trình :midlet (ghi) và màn hình chính (đọc).
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public final class RunningTasks {
	private static final String FILE = "running_tasks.txt";

	public static final class Task {
		public final int id;
		public final String name;
		public final long startedAt;

		Task(int id, String name, long startedAt) {
			this.id = id;
			this.name = name;
			this.startedAt = startedAt;
		}

		public long elapsedMs() {
			return Math.max(0, SystemClock.elapsedRealtime() - startedAt);
		}
	}

	private RunningTasks() {
	}

	/** Gọi từ tiến trình :midlet mỗi khi danh sách tab thay đổi. */
	public static void publish(Context c) {
		if (c == null) {
			return;
		}
		try {
			StringBuilder sb = new StringBuilder();
			for (Session s : Session.all()) {
				String n = s.label != null && !s.label.isEmpty() ? s.label : s.appName;
				if (n == null) {
					n = "";
				}
				sb.append(s.id).append('\t').append(n.replace('\t', ' ').replace('\n', ' '))
						.append('\t').append(s.startedAt).append('\n');
			}
			File f = new File(c.getFilesDir(), FILE);
			File tmp = new File(c.getFilesDir(), FILE + ".tmp");
			try (FileOutputStream out = new FileOutputStream(tmp)) {
				out.write(sb.toString().getBytes("UTF-8"));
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
		try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) {
			String line;
			while ((line = r.readLine()) != null) {
				String[] p = line.split("\t", -1);
				if (p.length < 3) {
					continue;
				}
				list.add(new Task(Integer.parseInt(p[0]), p[1], Long.parseLong(p[2])));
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

	public static String formatElapsed(long ms) {
		return BubbleService.formatElapsed(ms);
	}
}
