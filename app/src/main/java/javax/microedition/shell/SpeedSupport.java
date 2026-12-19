/*
 *  Che779 Android - kiểm tra game đã được dịch với đồng hồ ảo (tốc độ) hay chưa.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import java.io.File;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Map;

final class SpeedSupport {
	private static final byte[] KEY = "javax/microedition/shell/MidletClock".getBytes();
	private static final Map<String, Boolean> CACHE = new HashMap<>();

	private SpeedSupport() {
	}

	/** Đúng nếu mã game đã dịch có gọi MidletClock. Game cài trước khi có tính năng này trả về sai. */
	static synchronized boolean supported(String appDir) {
		if (appDir == null) {
			return true;
		}
		Boolean c = CACHE.get(appDir);
		if (c != null) {
			return c;
		}
		boolean ok = false;
		boolean any = false;
		for (int i = 1; i <= 8 && !ok; i++) {
			File f = new File(appDir, i == 1 ? "converted.dex" : "converted" + i + ".dex");
			if (!f.exists()) {
				continue;
			}
			any = true;
			ok = contains(f);
		}
		boolean res = ok || !any;
		CACHE.put(appDir, res);
		return res;
	}

	private static boolean contains(File f) {
		try (FileInputStream in = new FileInputStream(f)) {
			byte[] buf = new byte[1 << 16];
			int keep = KEY.length - 1;
			int have = 0;
			int n;
			while ((n = in.read(buf, have, buf.length - have)) > 0) {
				int len = have + n;
				for (int i = 0; i + KEY.length <= len; i++) {
					int k = 0;
					while (k < KEY.length && buf[i + k] == KEY[k]) {
						k++;
					}
					if (k == KEY.length) {
						return true;
					}
				}
				System.arraycopy(buf, len - keep, buf, 0, keep);
				have = keep;
			}
		} catch (Exception ignored) {
		}
		return false;
	}
}
