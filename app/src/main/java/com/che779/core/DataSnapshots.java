/*
 *  Che779 Android - bản chụp dữ liệu lưu của game (RMS) để khôi phục khi cần.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Chụp thư mục dữ liệu của một game thành tệp zip, liệt kê và khôi phục.
 * Khôi phục luôn chụp bản hiện tại trước, và chỉ thay thư mục khi đã giải nén xong.
 */
public final class DataSnapshots {
	public static final int MAX_KEEP = 10;
	private static final long MAX_UNPACKED = 512L * 1024 * 1024;

	public static final class Snapshot {
		public final File file;
		public final long time;
		public final boolean auto;
		public final String label;

		Snapshot(File file, long time, boolean auto, String label) {
			this.file = file;
			this.time = time;
			this.auto = auto;
			this.label = label;
		}
	}

	private DataSnapshots() {
	}

	private static String cleanLabel(String s) {
		if (s == null) {
			return "";
		}
		StringBuilder b = new StringBuilder();
		for (char c : s.toCharArray()) {
			b.append(Character.isLetterOrDigit(c) || c == '-' ? c : '-');
		}
		return b.length() > 40 ? b.substring(0, 40) : b.toString();
	}

	private static boolean hasFiles(File dir) {
		File[] kids = dir.listFiles();
		return kids != null && kids.length > 0;
	}

	/**
	 * Chụp dataDir vào root. Trả về null nếu không có gì để chụp (thư mục trống hoặc không có).
	 */
	public static File create(File dataDir, File root, boolean auto, String label, long now) throws IOException {
		if (dataDir == null || !dataDir.isDirectory() || !hasFiles(dataDir)) {
			return null;
		}
		if (!root.isDirectory() && !root.mkdirs()) {
			throw new IOException("Không tạo được thư mục " + root);
		}
		File out = new File(root, now + "_" + (auto ? "auto" : "tay") + "_" + cleanLabel(label) + ".zip");
		File tmp = new File(root, out.getName() + ".tmp");
		try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
			addDir(z, dataDir, "");
		} catch (IOException e) {
			tmp.delete();
			throw e;
		}
		if (!tmp.renameTo(out)) {
			tmp.delete();
			throw new IOException("Không đổi được tên " + tmp);
		}
		prune(root);
		return out;
	}

	private static void addDir(ZipOutputStream z, File dir, String prefix) throws IOException {
		File[] kids = dir.listFiles();
		if (kids == null) {
			return;
		}
		byte[] buf = new byte[16384];
		for (File k : kids) {
			String name = prefix + k.getName();
			if (k.isDirectory()) {
				addDir(z, k, name + "/");
			} else {
				z.putNextEntry(new ZipEntry(name));
				try (InputStream in = new BufferedInputStream(new FileInputStream(k))) {
					int n;
					while ((n = in.read(buf)) > 0) {
						z.write(buf, 0, n);
					}
				}
				z.closeEntry();
			}
		}
	}

	/** Thời điểm sửa gần nhất của mọi tệp trong thư mục (0 nếu không có tệp). */
	public static long newestModified(File dir) {
		long best = 0;
		File[] kids = dir == null ? null : dir.listFiles();
		if (kids != null) {
			for (File k : kids) {
				best = Math.max(best, k.isDirectory() ? newestModified(k) : k.lastModified());
			}
		}
		return best;
	}

	/** Như {@link #create} nhưng bỏ qua nếu dữ liệu không đổi kể từ bản chụp gần nhất. */
	public static File createIfChanged(File dataDir, File root, boolean auto, String label, long now) throws IOException {
		List<Snapshot> l = list(root);
		if (!l.isEmpty() && newestModified(dataDir) <= l.get(0).time) {
			return null;
		}
		return create(dataDir, root, auto, label, now);
	}

	/** Danh sách bản chụp, mới nhất trước. */
	public static List<Snapshot> list(File root) {
		List<Snapshot> out = new ArrayList<>();
		File[] files = root == null ? null : root.listFiles();
		if (files != null) {
			for (File f : files) {
				String n = f.getName();
				if (!n.endsWith(".zip")) {
					continue;
				}
				String[] p = n.substring(0, n.length() - 4).split("_", 3);
				if (p.length < 3) {
					continue;
				}
				try {
					out.add(new Snapshot(f, Long.parseLong(p[0]), "auto".equals(p[1]), p[2]));
				} catch (NumberFormatException ignored) {
				}
			}
		}
		Collections.sort(out, new Comparator<Snapshot>() {
			@Override
			public int compare(Snapshot a, Snapshot b) {
				return Long.compare(b.time, a.time);
			}
		});
		return out;
	}

	/** Giữ tối đa MAX_KEEP bản: xoá bản tự động cũ nhất trước, bản chụp tay chỉ xoá khi hết bản tự động. */
	static void prune(File root) {
		List<Snapshot> all = list(root);
		int extra = all.size() - MAX_KEEP;
		for (int i = all.size() - 1; i >= 0 && extra > 0; i--) {
			if (all.get(i).auto) {
				all.get(i).file.delete();
				extra--;
			}
		}
		for (int i = all.size() - 1; i >= 0 && extra > 0; i--) {
			if (!all.get(i).auto && all.get(i).file.exists()) {
				all.get(i).file.delete();
				extra--;
			}
		}
	}

	/**
	 * Khôi phục snapshot vào dataDir. Chụp bản hiện tại trước (tự động), giải nén ra thư mục tạm,
	 * rồi mới thay. Lỗi giữa chừng thì giữ nguyên dữ liệu cũ.
	 */
	public static void restore(File dataDir, File root, File snapshot, long now) throws IOException {
		create(dataDir, root, true, "truoc-khi-khoi-phuc", now);
		File parent = dataDir.getParentFile();
		File tmp = new File(parent, dataDir.getName() + ".restore");
		File old = new File(parent, dataDir.getName() + ".old");
		deleteTree(tmp);
		deleteTree(old);
		if (!tmp.mkdirs()) {
			throw new IOException("Không tạo được thư mục tạm");
		}
		try {
			unzip(snapshot, tmp);
		} catch (IOException e) {
			deleteTree(tmp);
			throw e;
		}
		boolean hadOld = dataDir.exists();
		if (hadOld && !dataDir.renameTo(old)) {
			deleteTree(tmp);
			throw new IOException("Không thay được dữ liệu cũ");
		}
		if (!tmp.renameTo(dataDir)) {
			if (hadOld) {
				old.renameTo(dataDir);
			}
			deleteTree(tmp);
			throw new IOException("Không đưa được dữ liệu khôi phục vào chỗ");
		}
		deleteTree(old);
	}

	private static void unzip(File zip, File dest) throws IOException {
		String base = dest.getCanonicalPath() + File.separator;
		long total = 0;
		byte[] buf = new byte[16384];
		try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
			ZipEntry e;
			while ((e = z.getNextEntry()) != null) {
				File f = new File(dest, e.getName());
				if (!f.getCanonicalPath().startsWith(base)) {
					throw new IOException("Đường dẫn không hợp lệ trong bản chụp: " + e.getName());
				}
				if (e.isDirectory()) {
					f.mkdirs();
					continue;
				}
				File dir = f.getParentFile();
				if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
					throw new IOException("Không tạo được thư mục " + dir);
				}
				try (OutputStream out = new BufferedOutputStream(new FileOutputStream(f))) {
					int n;
					while ((n = z.read(buf)) > 0) {
						total += n;
						if (total > MAX_UNPACKED) {
							throw new IOException("Bản chụp quá lớn");
						}
						out.write(buf, 0, n);
					}
				}
			}
		}
	}

	static void deleteTree(File f) {
		File[] kids = f.listFiles();
		if (kids != null) {
			for (File k : kids) {
				deleteTree(k);
			}
		}
		f.delete();
	}
}
