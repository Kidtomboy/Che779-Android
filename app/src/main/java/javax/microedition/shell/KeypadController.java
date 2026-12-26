/*
 *  Che779 Emulator - bàn phím ảo Nokia/Android của Che779: mở, đóng, tự hiện khi vào game, gắn phía trên thanh dưới.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

final class KeypadController {
	private final MicroActivity a;
	private View keypad;
	private int type;
	/** Người dùng đã tự đóng bàn phím: không tự hiện lại cho tới khi họ mở. */
	private boolean closedByUser;

	KeypadController(MicroActivity activity) {
		a = activity;
	}

	boolean isOpen(int wanted) {
		return keypad != null && type == wanted;
	}

	/** Biểu tượng thanh dưới: mở bàn phím Nokia hoặc Android, hoặc đóng nếu đang mở. */
	void open(int wanted) {
		closedByUser = false;
		if (isOpen(wanted)) {
			close();
			return;
		}
		KeypadFactory.setType(a, wanted);
		rebuild();
	}

	/** Đóng bàn phím; bàn phím ảo J2ME vẫn ẩn sau khi đã dùng bàn phím này (tránh nút ma). */
	void close() {
		closedByUser = true;
		hide();
	}

	void rebuild() {
		hide();
		if (a.isGridMode()) {
			show(40);
		} else {
			showList();
		}
	}

	/** Chế độ danh sách: bàn phím của ta vẽ đè lên bàn phím ảo J2ME (hỏng hoặc thiếu). */
	void showList() {
		Session s = Session.active();
		hide();
		if (s == null || a.isGridMode() || a.displayColumn() == null) {
			return;
		}
		a.removeVkLayer(s);
		show(44);
	}

	/** Chế độ danh sách: tự hiện khi vào game, trừ khi người dùng đã đóng. */
	void autoShow() {
		autoShow(0);
	}

	private void autoShow(final int attempt) {
		if (keypad != null || a.isGridMode() || closedByUser || a.isFloating() || a.displayColumn() == null) {
			return;
		}
		Session s = Session.active();
		if (s != null && s.current != null) {
			showList();
		} else if (attempt < 10) {
			a.postUi(() -> autoShow(attempt + 1), 700); // game chưa hiện xong: thử lại
		}
	}

	void hide() {
		if (keypad != null) {
			try {
				if (keypad.getParent() instanceof ViewGroup) {
					((ViewGroup) keypad.getParent()).removeView(keypad);
				}
			} catch (Exception ignored) {
			}
			keypad = null;
		}
		a.setBottomKeypad(type, false);
	}

	/** Gắn phía trên thanh dưới: khung game co lại thay vì bị bàn phím che. */
	private void show(int heightDp) {
		ViewGroup column = a.displayColumn();
		if (column == null) {
			return;
		}
		type = KeypadFactory.type(a);
		keypad = KeypadFactory.create(a, type, heightDp, 20, sink(), this::rebuild);
		column.addView(keypad, Math.max(0, column.getChildCount() - 1),
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
		a.setBottomKeypad(type, true);
	}

	private KeypadView.Sink sink() {
		return new KeypadView.Sink() {
			@Override
			public void key(int[] codes, boolean down) {
				a.sendKeys(codes, down);
			}

			@Override
			public void close() {
				KeypadController.this.close();
			}
		};
	}
}
