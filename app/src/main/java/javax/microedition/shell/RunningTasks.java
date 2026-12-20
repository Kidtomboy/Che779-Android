/*
 *  Che779 Emulator - danh sách tác vụ (game) đang chạy, chia sẻ giữa tiến trình :midlet (ghi) và màn hình chính (đọc).
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public final class RunningTasks {

	public static final class Task {
		public final int id;
		public final String name;
		public final long startedAt;
		public final com.che779.core.SessionState state;
		public final boolean locked;
		public final boolean online;
		public final String appPath;
		/** 0 là tiến trình chính, 1 đến IsoSlots.COUNT là tiến trình cô lập. */
		public int slot;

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
		openTab(c, 0, id);
	}

	/** Mở lại màn hình game của tiến trình {@code slot} và chọn đúng tab. */
	public static void openTab(Context c, int slot, int id) {
		try {
			Intent i = new Intent(c, IsoSlots.activity(slot));
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
			i.putExtra(EXTRA_OPEN_TAB, id);
			c.startActivity(i);
		} catch (Exception ignored) {
		}
	}

	private static volatile boolean beating;

	/** Ghi lại danh sách mỗi 4 giây khi còn phiên, để màn hình chính biết tiến trình game vẫn sống. */
	private static void startHeartbeat(final Context app) {
		if (beating) {
			return;
		}
		beating = true;
		Thread t = new Thread(() -> {
			try {
				while (true) {
					try {
						Thread.sleep(4000);
					} catch (InterruptedException e) {
						return;
					}
					if (TaskCore.STORE.snapshot().isEmpty()) {
						return;
					}
					publish(app);
				}
			} finally {
				beating = false;
			}
		}, "che779-heartbeat");
		t.setDaemon(true);
		t.start();
	}

	public static synchronized void publish(Context c) {
		if (c == null) {
			return;
		}
		startHeartbeat(c.getApplicationContext());
		try {
			TaskCore.syncNames();
			String text = com.che779.core.SessionCodec.encode(TaskCore.STORE.snapshot());
			String name = IsoSlots.tasksFile(IsoSlots.current());
			File f = new File(c.getFilesDir(), name);
			File tmp = new File(c.getFilesDir(), name + ".tmp");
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
		for (int slot = 0; slot <= IsoSlots.COUNT; slot++) {
			File f = new File(c.getFilesDir(), IsoSlots.tasksFile(slot));
			if (!f.exists()) {
				continue;
			}
			boolean fresh = System.currentTimeMillis() - f.lastModified() < 20000;
			if (!fresh && !IsoSlots.alive(c, slot)) {
				f.delete();
				continue;
			}
			try (java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
					FileInputStream in = new FileInputStream(f)) {
				byte[] chunk = new byte[4096];
				int n;
				while ((n = in.read(chunk)) > 0) {
					buf.write(chunk, 0, n);
				}
				for (com.che779.core.SessionInfo i : com.che779.core.SessionCodec.decode(buf.toString("UTF-8"))) {
					Task t = new Task(i.id, i.name, i.startedAt, i.state, i.locked, i.online, i.appPath);
					t.slot = slot;
					list.add(t);
				}
			} catch (Exception ignored) {
			}
		}
		java.util.Collections.sort(list, (a, b) -> Long.compare(a.startedAt, b.startedAt));
		return list;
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
		requestClose(c, 0, id);
	}

	/** id = 0: đóng tất cả. */
	public static void requestClose(Context c, int slot, int id) {
		try {
			if (id == 0) {
				BubbleService.quitGames(c);
			} else {
				c.startService(new Intent(c, IsoSlots.service(slot)).setAction(BubbleService.ACTION_CLOSE).putExtra("id", id));
			}
		} catch (Exception ignored) {
		}
	}

	/** Gửi lệnh tạm dừng, tiếp tục, khoá hoặc mở khoá tới tiến trình game; cổng lệnh quyết định có làm hay không. */
	public static void requestCommand(Context c, com.che779.core.CommandType type, int id) {
		requestCommand(c, type, 0, id);
	}

	/** Như trên nhưng tới đúng tiến trình {@code slot}. */
	public static void requestCommand(Context c, com.che779.core.CommandType type, int slot, int id) {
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
			c.startService(new Intent(c, IsoSlots.service(slot)).setAction(action).putExtra("id", id));
		} catch (Exception ignored) {
		}
	}

	public static String formatElapsed(long ms) {
		return BubbleService.formatElapsed(ms);
	}
}
