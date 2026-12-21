package javax.microedition.shell;

import android.app.Activity;

/** Điểm vào của chức năng sửa bộ nhớ: mở cửa sổ nổi {@link MemoryPanel}. */
final class MemoryEditorDialog {
	private MemoryEditorDialog() {
	}

	static void show(Activity a) {
		MemoryPanel.show(a);
	}
}
