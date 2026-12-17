/*
 *  Che779 Android - chụp dữ liệu lưu của game ở nền (trước khi sửa bộ nhớ, khi đóng tab).
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import com.che779.core.DataSnapshots;

import java.io.File;

import ru.playsoftware.j2meloader.config.Config;

public final class SnapshotHelper {
	private SnapshotHelper() {
	}

	/** Thư mục chứa các bản chụp của một thư mục dữ liệu game. */
	public static File rootFor(File dataDir) {
		return new File(Config.getEmulatorDir(), "Che779Data/snapshots/" + dataDir.getName());
	}

	/** Chụp ở luồng riêng, bỏ qua nếu dữ liệu không đổi từ bản chụp gần nhất. Không bao giờ ném lỗi. */
	static void takeAsync(Session s, final String label) {
		final String path = s == null ? null : s.dataDir;
		if (path == null || path.isEmpty()) {
			return;
		}
		new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					File data = new File(path);
					DataSnapshots.createIfChanged(data, rootFor(data), true, label, System.currentTimeMillis());
				} catch (Throwable ignored) {
				}
			}
		}, "Che779-Snapshot").start();
	}
}
