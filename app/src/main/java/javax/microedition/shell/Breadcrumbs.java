/*
 *  Che779 Android - vết vòng đời ngắn của tiến trình game, để biết vì sao game bị tắt khi mở lại app.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class Breadcrumbs {
	private static final String FILE = "breadcrumbs.log";
	private static final int MAX_BYTES = 6000;
	private static final Object LOCK = new Object();

	private Breadcrumbs() {
	}

	/** Thêm một dòng (kèm giờ và tên tiến trình). Không bao giờ ném lỗi. */
	public static void note(Context c, String what) {
		try {
			if (c == null) {
				return;
			}
			String proc = "?";
			try {
				proc = android.app.Application.getProcessName();
			} catch (Throwable ignored) {
			}
			proc = proc.contains(":") ? proc.substring(proc.indexOf(':')) : "chính";
			String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + proc + " " + what + "\n";
			synchronized (LOCK) {
				File f = new File(c.getApplicationContext().getFilesDir(), FILE);
				String old = f.isFile() ? read(f) : "";
				String all = old + line;
				if (all.length() > MAX_BYTES) {
					all = all.substring(all.length() - MAX_BYTES);
					int nl = all.indexOf('\n');
					all = nl >= 0 ? all.substring(nl + 1) : all;
				}
				try (FileOutputStream o = new FileOutputStream(f)) {
					o.write(all.getBytes("UTF-8"));
				}
			}
		} catch (Throwable ignored) {
		}
	}

	/** Các dòng cuối cùng, mới nhất ở cuối. */
	public static String tail(Context c, int lines) {
		try {
			File f = new File(c.getFilesDir(), FILE);
			if (!f.isFile()) {
				return "";
			}
			String[] all = read(f).split("\n");
			StringBuilder b = new StringBuilder();
			for (int i = Math.max(0, all.length - lines); i < all.length; i++) {
				b.append(all[i]).append('\n');
			}
			return b.toString();
		} catch (Throwable e) {
			return "";
		}
	}

	private static String read(File f) throws Exception {
		try (FileInputStream in = new FileInputStream(f)) {
			byte[] b = new byte[(int) f.length()];
			int n = in.read(b);
			return new String(b, 0, Math.max(n, 0), "UTF-8");
		}
	}
}
