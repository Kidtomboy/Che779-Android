/*
 *  Che779 Android - thư viện macro có tên, lưu thành tệp để cả tiến trình game lẫn menu cùng đọc.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MacroLibrary {
	private MacroLibrary() {
	}

	private static File dir(Context c) {
		File d = new File(c.getFilesDir(), "macros");
		if (!d.isDirectory()) {
			d.mkdirs();
		}
		return d;
	}

	/** Tên tệp an toàn từ tên người dùng (giữ chữ, số, dấu cách, gạch). */
	private static String fileName(String name) {
		StringBuilder b = new StringBuilder();
		for (char ch : name.toCharArray()) {
			b.append(Character.isLetterOrDigit(ch) || ch == ' ' || ch == '-' || ch == '_' ? ch : '_');
		}
		return b + ".txt";
	}

	static String clean(String name) {
		return name == null ? "" : name.replace('\n', ' ').replace('\r', ' ').trim();
	}

	public static List<String> names(Context c) {
		List<String> out = new ArrayList<>();
		File[] fs = dir(c).listFiles();
		if (fs != null) {
			for (File f : fs) {
				if (!f.getName().endsWith(".txt")) {
					continue;
				}
				String t = readAll(f);
				int nl = t.indexOf('\n');
				if (nl > 0) {
					out.add(t.substring(0, nl));
				}
			}
		}
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** Số lần bấm (không tính kéo) của macro có tên. */
	public static int steps(Context c, String name) {
		int n = 0;
		for (long[] e : load(c, name)) {
			if (e[2] == 1 && e[1] != MacroManager.TOUCH_BASE + 2) {
				n++;
			}
		}
		return n;
	}

	public static long durationMs(Context c, String name) {
		long m = 0;
		for (long[] e : load(c, name)) {
			m = Math.max(m, e[0]);
		}
		return m;
	}

	static List<long[]> load(Context c, String name) {
		File f = new File(dir(c), fileName(clean(name)));
		List<long[]> out = new ArrayList<>();
		if (!f.isFile()) {
			return out;
		}
		String t = readAll(f);
		int nl = t.indexOf('\n');
		if (nl < 0) {
			return out;
		}
		try {
			for (String part : t.substring(nl + 1).trim().split(";")) {
				if (part.isEmpty()) {
					continue;
				}
				String[] p = part.split(",");
				out.add(new long[]{Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2]),
						p.length > 3 ? Long.parseLong(p[3]) : 0, p.length > 4 ? Long.parseLong(p[4]) : 0});
			}
		} catch (NumberFormatException e) {
			out.clear();
		}
		return out;
	}

	static boolean save(Context c, String name, List<long[]> events) {
		name = clean(name);
		if (name.isEmpty() || events.isEmpty()) {
			return false;
		}
		StringBuilder sb = new StringBuilder(name).append('\n');
		for (long[] e : events) {
			sb.append(e[0]).append(',').append(e[1]).append(',').append(e[2]).append(',').append(e[3]).append(',')
					.append(e[4]).append(';');
		}
		try (FileOutputStream o = new FileOutputStream(new File(dir(c), fileName(name)))) {
			o.write(sb.toString().getBytes("UTF-8"));
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	public static void delete(Context c, String name) {
		new File(dir(c), fileName(clean(name))).delete();
	}

	public static boolean rename(Context c, String from, String to) {
		to = clean(to);
		if (to.isEmpty() || names(c).contains(to)) {
			return false;
		}
		List<long[]> ev = load(c, from);
		if (ev.isEmpty() || !save(c, to, ev)) {
			return false;
		}
		delete(c, from);
		return true;
	}

	/** Tốc độ phát mặc định (0.5, 1, 2), lưu thành tệp để mọi tiến trình đọc được. */
	public static float defaultSpeed(Context c) {
		try {
			String t = readAll(new File(dir(c), "_speed")).trim();
			float v = Float.parseFloat(t);
			return v == 0.5f || v == 2f ? v : 1f;
		} catch (Exception e) {
			return 1f;
		}
	}

	public static void setDefaultSpeed(Context c, float v) {
		try (FileOutputStream o = new FileOutputStream(new File(dir(c), "_speed"))) {
			o.write(String.valueOf(v).getBytes("UTF-8"));
		} catch (Exception ignored) {
		}
	}

	private static String readAll(File f) {
		try (FileInputStream in = new FileInputStream(f); ByteArrayOutputStream b = new ByteArrayOutputStream()) {
			byte[] buf = new byte[4096];
			int n;
			while ((n = in.read(buf)) > 0) {
				b.write(buf, 0, n);
			}
			return b.toString("UTF-8");
		} catch (Exception e) {
			return "";
		}
	}
}
