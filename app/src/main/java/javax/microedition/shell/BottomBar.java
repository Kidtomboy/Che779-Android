/*
 *  Che779 Emulator - thanh thao tác dưới: mỗi chức năng là một biểu tượng trong ô cùng độ rộng, nên biểu tượng
 *  không bao giờ chồng nhau. Bong bóng, đóng tab, tab mới, danh sách/lưới, chọn game, bàn phím Nokia / Android, đồng bộ phím
 *  và proxy (chỉ chế độ lưới), cùng menu ba chấm.
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import ru.playsoftware.j2meloader.R;

final class BottomBar extends LinearLayout {
	static final int HEIGHT_DP = 44;
	private static final int TEXT = 0xFFD8DDE2;
	private static final int ACCENT = 0xFF9CC5B5;

	interface Listener {
		void onBubble();

		void onClose();

		void onClone();

		void onPickGame();

		void onGrid();

		void onNokia();

		void onAndroid();

		void onSync();

		void onProxy();

		void onMenu();
	}

	private final ImageView grid;
	private final ImageView sync;
	private final ImageView proxy;
	private final ImageView nokia;
	private final ImageView androidKb;

	BottomBar(Context c, Listener l) {
		super(c);
		setOrientation(HORIZONTAL);
		setBackgroundColor(0xFF1B1F23);
		setGravity(Gravity.CENTER_VERTICAL);
		ImageView bubble = Icons.view(c, R.drawable.tki_download, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onBubble();
			}
		});
		add(bubble, "Bong bóng");
		ImageView close = Icons.view(c, R.drawable.tki_close, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onClose();
			}
		});
		add(close, "Đóng tab");
		ImageView plus = Icons.view(c, R.drawable.tki_plus, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onClone();
			}
		});
		plus.setOnLongClickListener(v -> {
			if (DialogGate.tap()) {
				l.onPickGame();
			}
			return true;
		});
		add(plus, "Tab mới (giữ để chọn game)");
		grid = Icons.view(c, R.drawable.tki_grid, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onGrid();
			}
		});
		add(grid, "Chuyển danh sách / lưới");
		ImageView pad = Icons.view(c, R.drawable.tki_play, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onPickGame();
			}
		});
		add(pad, "Chọn game");
		nokia = Icons.view(c, R.drawable.tki_grid, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onNokia();
			}
		});
		add(nokia, "Bàn phím Nokia");
		androidKb = Icons.view(c, R.drawable.tki_keyboard, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onAndroid();
			}
		});
		add(androidKb, "Bàn phím Android");
		sync = Icons.view(c, R.drawable.tki_refresh, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onSync();
			}
		});
		add(sync, "Đồng bộ phím");
		proxy = Icons.view(c, R.drawable.tki_share, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onProxy();
			}
		});
		add(proxy, "Proxy");
		ImageView more = Icons.view(c, R.drawable.tki_more, TEXT, 9, v -> {
			if (DialogGate.tap()) {
				l.onMenu();
			}
		});
		add(more, "Menu");
		setGridMode(false, false);
	}

	private void add(ImageView v, String description) {
		v.setContentDescription(description);
		float d = getResources().getDisplayMetrics().density;
		addView(v, new LayoutParams(0, (int) (HEIGHT_DP * d), 1f));
	}

	/** Chế độ lưới hiện các biểu tượng riêng của lưới (đồng bộ phím, proxy) và biểu tượng danh sách để quay lại. */
	void setGridMode(boolean grid, boolean syncOn) {
		this.grid.setImageResource(grid ? R.drawable.tki_sort : R.drawable.tki_grid);
		setVisibility(grid ? View.VISIBLE : View.GONE);
		this.grid.setContentDescription(grid ? "Về danh sách" : "Chế độ lưới");
		sync.setVisibility(grid ? View.VISIBLE : View.GONE);
		proxy.setVisibility(grid ? View.VISIBLE : View.GONE);
		setSyncOn(syncOn);
	}

	void setSyncOn(boolean on) {
		sync.setColorFilter(on ? ACCENT : TEXT);
	}

	/** Tô sáng loại bàn phím đang mở (hoặc không có). */
	void setKeypad(int type, boolean open) {
		nokia.setColorFilter(open && type == KeypadFactory.NOKIA ? ACCENT : TEXT);
		androidKb.setColorFilter(open && type == KeypadFactory.ANDROID ? ACCENT : TEXT);
	}

	static int heightPx(Context c) {
		return (int) (HEIGHT_DP * c.getResources().getDisplayMetrics().density + 0.5f);
	}
}
