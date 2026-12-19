/*
 *  Che779 Android - xuất và nhập dữ liệu lưu của cả thư viện game thành một tệp zip.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.applist;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

final class LibraryBackup {
	private static final long MAX_UNPACKED = 1024L * 1024 * 1024;

	private LibraryBackup() {
	}

	/** Nén toàn bộ thư mục dữ liệu game. @return số tệp đã ghi */
	static int export(ContentResolver cr, Uri out, File dataDir) throws IOException {
		int[] n = {0};
		try (OutputStream os = cr.openOutputStream(out)) {
			if (os == null) {
				throw new IOException("không mở được tệp đích");
			}
			ZipOutputStream z = new ZipOutputStream(os);
			add(z, dataDir, "", n);
			z.finish();
		}
		return n[0];
	}

	private static void add(ZipOutputStream z, File f, String name, int[] n) throws IOException {
		File[] kids = f.listFiles();
		if (kids == null) {
			return;
		}
		for (File k : kids) {
			String p = name + k.getName();
			if (k.isDirectory()) {
				add(z, k, p + "/", n);
			} else {
				z.putNextEntry(new ZipEntry(p));
				byte[] buf = new byte[16384];
				try (InputStream in = new FileInputStream(k)) {
					int r;
					while ((r = in.read(buf)) > 0) {
						z.write(buf, 0, r);
					}
				}
				z.closeEntry();
				n[0]++;
			}
		}
	}

	/** Giải nén đè vào thư mục dữ liệu; từ chối đường dẫn thoát ra ngoài. @return số tệp đã ghi */
	static int importZip(ContentResolver cr, Uri in, File dataDir) throws IOException {
		int n = 0;
		long total = 0;
		String base = dataDir.getCanonicalPath() + File.separator;
		try (InputStream is = cr.openInputStream(in)) {
			if (is == null) {
				throw new IOException("không mở được tệp");
			}
			ZipInputStream z = new ZipInputStream(is);
			ZipEntry e;
			byte[] buf = new byte[16384];
			while ((e = z.getNextEntry()) != null) {
				if (e.isDirectory()) {
					continue;
				}
				File t = new File(dataDir, e.getName());
				if (!t.getCanonicalPath().startsWith(base)) {
					throw new IOException("tệp có đường dẫn không hợp lệ");
				}
				File parent = t.getParentFile();
				if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
					throw new IOException("không tạo được thư mục");
				}
				try (FileOutputStream os = new FileOutputStream(t)) {
					int r;
					while ((r = z.read(buf)) > 0) {
						total += r;
						if (total > MAX_UNPACKED) {
							throw new IOException("tệp quá lớn");
						}
						os.write(buf, 0, r);
					}
				}
				n++;
			}
		}
		return n;
	}
}
