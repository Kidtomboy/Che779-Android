/*
 *  Che779 Android - Bảng nhanh trong game: danh sách phiên, công cụ nhanh, khoá tab, cửa sổ nổi và rời game.
 *  Chỉ dựng giao diện; mọi thao tác thật do MicroActivity thực hiện qua Host.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import java.util.ArrayList;
import java.util.List;

import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.applist.TileStyle;

final class QuickPanel {
	interface Host {
		List<Session> sessions();

		Session active();

		void select(Session s);

		void openSessionsPage();

		String speedText();

		String powerText();

		String syncText();

		boolean keypadOpen(int type);

		boolean gridMode();

		boolean online();

		default boolean soundOn() {
			return true;
		}

		default void toggleSound() {
		}

		void speed();

		void screenshot();

		void power();

		void fps();

		void keypad(int type);

		void sync();

		void macro();

		void memory();

		void proxy();

		void toggleGrid();

		void newTab();

		void restart();

		void more();

		void floatWindow();

		void toggleLock();

		void leave();
	}

	private final Context ctx;
	private final Host host;
	private final boolean overlay;
	private Dialog dialog;
	private final float d;

	QuickPanel(Context ctx, Host host, boolean overlay) {
		this.ctx = ctx;
		this.host = host;
		this.overlay = overlay;
		this.d = ctx.getResources().getDisplayMetrics().density;
	}

	private int dp(int v) {
		return (int) (v * d + 0.5f);
	}

	private int col(@ColorRes int id) {
		return ContextCompat.getColor(ctx, id);
	}

	private GradientDrawable shape(@ColorRes int fill, int radiusDp, @ColorRes int stroke) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(col(fill));
		g.setCornerRadius(dp(radiusDp));
		if (stroke != 0) {
			g.setStroke(dp(1), col(stroke));
		}
		return g;
	}

	private TextView text(String t, int sp, @ColorRes int color, boolean bold) {
		TextView v = new TextView(ctx);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(col(color));
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	private ImageView icon(@DrawableRes int res, @ColorRes int tint, int size) {
		ImageView v = new ImageView(ctx);
		v.setImageResource(res);
		ImageViewCompat.setImageTintList(v, ColorStateList.valueOf(col(tint)));
		v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
		return v;
	}

	void show() {
		LinearLayout root = new LinearLayout(ctx);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(18), dp(10), dp(18), dp(22));
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(col(R.color.tk_card));
		float r = dp(26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		root.setBackground(bg);

		View handle = new View(ctx);
		handle.setBackground(shape(R.color.tk_line, 3, 0));
		LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(40), dp(5));
		hl.gravity = Gravity.CENTER_HORIZONTAL;
		hl.bottomMargin = dp(14);
		root.addView(handle, hl);

		buildSessions(root);

		TextView label = text("CÔNG CỤ NHANH", 11, R.color.tk_dim, true);
		label.setLetterSpacing(0.08f);
		label.setPadding(dp(4), dp(16), 0, dp(8));
		root.addView(label);
		buildTools(root);
		buildFooter(root);

		ScrollView scroll = new ScrollView(ctx);
		scroll.setVerticalScrollBarEnabled(false);
		scroll.addView(root);

		dialog = new Dialog(ctx);
		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
		dialog.setContentView(scroll);
		Window w = dialog.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
			w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			w.setGravity(Gravity.BOTTOM);
			w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
			if (overlay) {
				w.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2003);
			}
		}
		DialogGate.present(dialog);
	}

	private void buildSessions(LinearLayout root) {
		final List<Session> list = host.sessions();
		LinearLayout head = new LinearLayout(ctx);
		head.setOrientation(LinearLayout.HORIZONTAL);
		TextView t = text("TÁC VỤ · " + list.size() + " PHIÊN", 11, R.color.tk_dim, true);
		t.setLetterSpacing(0.08f);
		head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		TextView all = text("MỞ TRANG PHIÊN", 11, R.color.tk_accent, true);
		all.setLetterSpacing(0.08f);
		all.setOnClickListener(v -> run(host::openSessionsPage));
		head.addView(all);
		head.setPadding(dp(4), 0, dp(4), dp(8));
		root.addView(head);

		HorizontalScrollView hs = new HorizontalScrollView(ctx);
		hs.setHorizontalScrollBarEnabled(false);
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		Session act = host.active();
		for (final Session s : list) {
			boolean on = s == act;
			LinearLayout card = new LinearLayout(ctx);
			card.setOrientation(LinearLayout.VERTICAL);
			card.setBackground(shape(on ? R.color.tk_accent_bg : R.color.tk_card2, 16,
					on ? R.color.tk_accent : R.color.tk_line));
			card.setPadding(dp(6), dp(6), dp(6), dp(8));
			String name = TaskCore.displayName(s);
			TextView tile = new TextView(ctx);
			tile.setText(TileStyle.initialsOf(name));
			tile.setGravity(Gravity.CENTER);
			tile.setTextSize(18);
			tile.setTextColor(0xFFE6EAEC);
			tile.setTypeface(tile.getTypeface(), android.graphics.Typeface.BOLD);
			tile.setBackground(TileStyle.tileFor(ctx, name, 12));
			card.addView(tile, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
			TextView n = text("Tab " + s.slot + (s.isLocked() ? " · khoá" : ""), 13, R.color.tk_text, true);
			n.setPadding(dp(4), dp(6), 0, 0);
			card.addView(n);
			TextView sub = text(stateOf(s) + " · " + RunningTasks.formatElapsed(
					Math.max(0, android.os.SystemClock.elapsedRealtime() - s.startedAt)), 11, R.color.tk_dim, false);
			sub.setPadding(dp(4), 0, 0, 0);
			sub.setSingleLine(true);
			card.addView(sub);
			card.setOnClickListener(v -> run(() -> host.select(s)));
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(124), ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.setMarginEnd(dp(8));
			row.addView(card, lp);
		}
		hs.addView(row);
		root.addView(hs);
	}

	private String stateOf(Session s) {
		com.che779.core.SessionInfo info = TaskCore.STORE.get(s.id);
		if (info == null) {
			return "";
		}
		switch (info.state) {
			case RUNNING:
				return "Chạy";
			case BACKGROUND:
				return "Nền";
			case SLEEPING:
				return "Ngủ";
			default:
				return info.state.label;
		}
	}

	private final List<View> tiles = new ArrayList<>();

	private void tile(@DrawableRes int ic, String label, String sub, boolean on, boolean enabled, final Runnable act) {
		LinearLayout t = new LinearLayout(ctx);
		t.setOrientation(LinearLayout.VERTICAL);
		t.setGravity(Gravity.CENTER);
		t.setBackground(shape(on ? R.color.tk_accent_bg : R.color.tk_card2, 16, on ? R.color.tk_accent : R.color.tk_line));
		t.setPadding(dp(4), dp(10), dp(4), dp(10));
		@ColorRes int c = on ? R.color.tk_accent : R.color.tk_text;
		t.addView(icon(ic, c, 24));
		TextView l = text(label, 12, c, false);
		l.setGravity(Gravity.CENTER);
		l.setSingleLine(true);
		l.setPadding(0, dp(5), 0, 0);
		t.addView(l);
		TextView s = text(sub == null ? " " : sub, 10, R.color.tk_dim, false);
		s.setGravity(Gravity.CENTER);
		s.setSingleLine(true);
		t.addView(s);
		if (enabled) {
			t.setOnClickListener(v -> run(act));
		} else {
			t.setAlpha(0.45f);
			t.setOnClickListener(v -> android.widget.Toast.makeText(ctx, sub == null ? "Không dùng được lúc này" : sub,
					android.widget.Toast.LENGTH_SHORT).show());
		}
		tiles.add(t);
	}

	private void buildTools(LinearLayout root) {
		tiles.clear();
		tile(R.drawable.tki_speed, "Tốc độ", host.speedText(), false, true, host::speed);
		tile(R.drawable.tki_record, "Âm thanh", host.soundOn() ? "bật" : "đã tắt", !host.soundOn(), true, host::toggleSound);
		tile(R.drawable.tki_camera, "Chụp ảnh", null, false, true, host::screenshot);
		tile(R.drawable.tki_battery, "Pin", host.powerText(), false, true, host::power);
		tile(R.drawable.tki_sort, "Giới hạn FPS", null, false, true, host::fps);
		tile(R.drawable.tki_keyboard, "Phím Nokia", null, host.keypadOpen(KeypadFactory.NOKIA), true,
				() -> host.keypad(KeypadFactory.NOKIA));
		tile(R.drawable.tki_keyboard, "Phím Android", null, host.keypadOpen(KeypadFactory.ANDROID), true,
				() -> host.keypad(KeypadFactory.ANDROID));
		tile(R.drawable.tki_refresh, "Đồng bộ phím", host.syncText(), false, host.gridMode(), host::sync);
		tile(R.drawable.tki_record, "Macro", null, false, true, host::macro);
		boolean online = host.online();
		tile(R.drawable.tki_chip, "Sửa bộ nhớ", online ? "game đã online" : "chỉ offline", false, !online, host::memory);
		tile(R.drawable.tki_share, "Proxy", null, false, true, host::proxy);
		tile(R.drawable.tki_grid, host.gridMode() ? "Danh sách" : "Lưới", null, host.gridMode(), true, host::toggleGrid);
		tile(R.drawable.tki_plus, "Tab mới", null, false, true, host::newTab);
		tile(R.drawable.tki_refresh, "Khởi động lại", "tab này", false, true, host::restart);
		tile(R.drawable.tki_more, "Thêm", "menu đầy đủ", false, true, host::more);

		for (int i = 0; i < tiles.size(); i += 4) {
			LinearLayout row = new LinearLayout(ctx);
			row.setOrientation(LinearLayout.HORIZONTAL);
			for (int j = 0; j < 4; j++) {
				LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(84), 1f);
				lp.setMargins(dp(3), dp(3), dp(3), dp(3));
				if (i + j < tiles.size()) {
					row.addView(tiles.get(i + j), lp);
				} else {
					row.addView(new View(ctx), lp);
				}
			}
			root.addView(row);
		}
	}

	private void buildFooter(LinearLayout root) {
		LinearLayout row = new LinearLayout(ctx);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setPadding(0, dp(10), 0, 0);
		Session act = host.active();
		boolean locked = act != null && act.isLocked();
		row.addView(footerButton(R.drawable.tki_window, "Cửa sổ nổi", R.color.tk_card2, R.color.tk_text, host::floatWindow),
				footerParams(1f));
		row.addView(footerButton(R.drawable.tki_lock, locked ? "Mở khoá" : "Khoá tab",
				locked ? R.color.tk_accent_bg : R.color.tk_card2, locked ? R.color.tk_accent : R.color.tk_text,
				host::toggleLock), footerParams(1f));
		row.addView(footerButton(R.drawable.tki_exit, "Rời game", R.color.tk_rose_bg, R.color.tk_rose, host::leave),
				footerParams(1f));
		root.addView(row);
	}

	private LinearLayout.LayoutParams footerParams(float w) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), w);
		lp.setMargins(dp(3), 0, dp(3), 0);
		return lp;
	}

	private View footerButton(@DrawableRes int ic, String label, @ColorRes int bgColor, @ColorRes int color,
							  final Runnable act) {
		LinearLayout b = new LinearLayout(ctx);
		b.setOrientation(LinearLayout.HORIZONTAL);
		b.setGravity(Gravity.CENTER);
		b.setBackground(shape(bgColor, 16, 0));
		b.addView(icon(ic, color, 18));
		TextView t = text(label, 13, color, false);
		t.setPadding(dp(6), 0, 0, 0);
		t.setSingleLine(true);
		b.addView(t);
		b.setOnClickListener(v -> run(act));
		return b;
	}

	/** Đóng bảng trước rồi mới làm, để các hộp thoại mở tiếp không bị cổng hộp thoại chặn. */
	private void run(Runnable act) {
		if (dialog != null) {
			dialog.dismiss();
		}
		act.run();
	}
}
