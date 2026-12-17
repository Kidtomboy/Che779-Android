/*
 *  Che779 Android - ghi lại lần game dừng đột ngột để Thư viện hiện thẻ sự cố (Mở lại, Lưu nhật ký, Bỏ qua).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

import javax.microedition.util.ContextHolder;

public final class CrashNote {
	private static final String FILE = "last_crash.txt";
	/** Thẻ sự cố chỉ có giá trị trong khoảng này. */
	private static final long MAX_AGE_MS = 24L * 60 * 60 * 1000;

	public static final class Note {
		public final long time;
		public final String appPath;
		public final String name;
		public final String message;

		Note(long time, String appPath, String name, String message) {
			this.time = time;
			this.appPath = appPath;
			this.name = name;
			this.message = message;
		}
	}

	private CrashNote() {
	}

	private static String oneLine(String s) {
		return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ');
	}

	/** Gọi từ bộ bắt lỗi chung của tiến trình game. Không bao giờ ném lỗi. */
	static void record(Throwable e) {
		try {
			Context c = ContextHolder.getAppContext();
			Session s = Session.current();
			if (c == null || s == null || s.appPath == null) {
				return;
			}
			String text = System.currentTimeMillis() + "\n" + oneLine(s.appPath) + "\n"
					+ oneLine(TaskCore.displayName(s)) + "\n" + oneLine(String.valueOf(e)) + "\n";
			try (FileOutputStream out = new FileOutputStream(new File(c.getFilesDir(), FILE))) {
				out.write(text.getBytes("UTF-8"));
			}
		} catch (Throwable ignored) {
		}
	}

	/** Đọc thẻ sự cố gần nhất còn hạn, hoặc null. */
	public static Note read(Context c) {
		File f = new File(c.getFilesDir(), FILE);
		if (!f.isFile()) {
			return null;
		}
		try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) {
			long t = Long.parseLong(r.readLine().trim());
			String path = r.readLine();
			String name = r.readLine();
			String msg = r.readLine();
			if (path == null || path.isEmpty() || System.currentTimeMillis() - t > MAX_AGE_MS) {
				return null;
			}
			return new Note(t, path, name == null ? "" : name, msg == null ? "" : msg);
		} catch (Exception e) {
			return null;
		}
	}

	public static void clear(Context c) {
		new File(c.getFilesDir(), FILE).delete();
	}
}
