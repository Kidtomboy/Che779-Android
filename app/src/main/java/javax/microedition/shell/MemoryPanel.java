/*
 *  Che779 Emulator - cửa sổ nổi tìm và sửa số trong game; kéo được, không che bàn phím thao tác.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.lang.ref.WeakReference;
import java.util.List;

/** Bảng nhỏ nổi trên game: tìm một giá trị, lọc lại sau khi nó đổi, rồi sửa. Game mạng vẫn dùng được kèm cảnh báo. */
final class MemoryPanel extends LinearLayout {
	private static final int CARD2 = 0xFF22272C, LINE = 0xFF2D343B, TEXT = 0xFFD8DDE2, DIM = 0xFF8B949C,
			ACCENT = 0xFF9CC5B5, ACCENT_BG = 0xFF243630, ON_ACCENT = 0xFF10201B, SAND = 0xFFD9C08A, SAND_BG = 0xFF3A3326;
	private static final int MAX_ROWS = 4;

	private static WeakReference<MemoryPanel> current = new WeakReference<>(null);
	private static MemoryScanner scanner;
	private static int scannerSession = -1;

	private final Activity activity;
	private final float dp;
	private final MemoryScanner sc;
	private final TextView status;
	private final LinearLayout rows;
	private final EditText find;
	private final EditText set;
	private final TextView bEdit;
	private int selected = -1;
	private float downX, downY, startTx, startTy;

	/** Mở bảng cho tab đang chạy; mở lại khi đã có thì chỉ đưa lên trước. */
	static void show(Activity a) {
		MemoryPanel old = current.get();
		if (old != null && old.getParent() != null) {
			old.bringToFront();
			return;
		}
		Session s = Session.active();
		if (s == null || s.thread == null || s.thread.midletInstance() == null) {
			Toast.makeText(a, "Chưa có game đang chạy để sửa", Toast.LENGTH_SHORT).show();
			return;
		}
		ViewGroup root = a.findViewById(android.R.id.content);
		if (root == null) {
			return;
		}
		SnapshotHelper.takeAsync(s, "truoc-khi-sua-bo-nho");
		if (scanner == null || scannerSession != s.id) {
			scanner = new MemoryScanner();
			scannerSession = s.id;
		}
		MemoryPanel p = new MemoryPanel(a, scanner, s.isOnline());
		current = new WeakReference<>(p);
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
		int m = (int) (8 * a.getResources().getDisplayMetrics().density);
		lp.setMargins(m, m * 14, m, 0);
		root.addView(p, lp);
	}

	static void close() {
		MemoryPanel p = current.get();
		if (p != null) {
			p.dismiss();
		}
	}

	private MemoryPanel(Activity a, MemoryScanner scanner, boolean online) {
		super(a);
		activity = a;
		sc = scanner;
		dp = a.getResources().getDisplayMetrics().density;
		setOrientation(VERTICAL);
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(0xF014171A);
		bg.setCornerRadius(12 * dp);
		bg.setStroke((int) dp, LINE);
		setBackground(bg);
		int pad = (int) (8 * dp);
		setPadding(pad, pad, pad, pad);
		setMinimumWidth((int) (250 * dp));

		LinearLayout head = new LinearLayout(a);
		head.setGravity(Gravity.CENTER_VERTICAL);
		TextView handle = chip("⠿", false);
		handle.setOnTouchListener(this::drag);
		head.addView(handle);
		TextView title = label("Sửa bộ nhớ", 13, TEXT);
		title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
		title.setPadding((int) (8 * dp), 0, 0, 0);
		head.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		TextView x = chip("✕", false);
		x.setOnClickListener(v -> dismiss());
		head.addView(x);
		addView(head);

		if (online) {
			TextView warn = label("Game mạng: server giữ số liệu thật nên giá trị có thể không ăn, "
					+ "hoặc bị phát hiện. Dùng có chừng mực.", 11, SAND);
			warn.setBackground(box(SAND_BG, 8));
			warn.setPadding((int) (8 * dp), (int) (6 * dp), (int) (8 * dp), (int) (6 * dp));
			LayoutParams wl = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			wl.topMargin = (int) (6 * dp);
			addView(warn, wl);
		}

		LinearLayout r1 = new LinearLayout(a);
		r1.setGravity(Gravity.CENTER_VERTICAL);
		find = field("Giá trị cần tìm");
		r1.addView(find, new LayoutParams(0, (int) (38 * dp), 1f));
		TextView bFind = chip("Tìm", true);
		TextView bRefine = chip("Lọc", false);
		r1.addView(bFind, gap());
		r1.addView(bRefine, gap());
		LayoutParams l1 = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		l1.topMargin = (int) (6 * dp);
		addView(r1, l1);

		LinearLayout kinds = new LinearLayout(a);
		final String[] kn = {"Nguyên", "Dài", "Thực", "Mảng"};
		final int[] km = {MemoryScanner.T_INT, MemoryScanner.T_LONG, MemoryScanner.T_REAL, MemoryScanner.T_ARRAY};
		final int[] mask = {15};
		for (int i = 0; i < kn.length; i++) {
			final int bit = km[i];
			final TextView c = chip(kn[i], true);
			c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
			c.setOnClickListener(v -> {
				mask[0] ^= bit;
				paintChip(c, (mask[0] & bit) != 0);
				sc.retainKinds(mask[0]);
				showCount();
			});
			kinds.addView(c, gap());
		}
		LayoutParams lk = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		lk.topMargin = (int) (6 * dp);
		addView(kinds, lk);

		status = label("Chưa tìm. Đang lưu: " + sc.count() + " vị trí", 12, DIM);
		LayoutParams ls = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		ls.topMargin = (int) (8 * dp);
		addView(status, ls);
		rows = new LinearLayout(a);
		rows.setOrientation(VERTICAL);
		addView(rows);

		LinearLayout r2 = new LinearLayout(a);
		r2.setGravity(Gravity.CENTER_VERTICAL);
		set = field("Giá trị mới");
		r2.addView(set, new LayoutParams(0, (int) (38 * dp), 1f));
		bEdit = chip("Sửa hết", true);
		bEdit.setBackground(box(ACCENT, 8));
		bEdit.setTextColor(ON_ACCENT);
		TextView bUndo = chip("↶", false);
		r2.addView(bEdit, gap());
		r2.addView(bUndo, gap());
		LayoutParams l2 = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		l2.topMargin = (int) (6 * dp);
		addView(r2, l2);

		bFind.setOnClickListener(v -> search());
		bRefine.setOnClickListener(v -> {
			Double t = parse(find);
			if (t != null) {
				sc.refine(t);
				selected = -1;
				showCount();
			}
		});
		bEdit.setOnClickListener(v -> edit());
		bUndo.setOnClickListener(v -> {
			int n = sc.undo();
			Toast.makeText(activity, n > 0 ? "Đã hoàn tác " + n + " vị trí" : "Không có gì để hoàn tác",
					Toast.LENGTH_SHORT).show();
			showCount();
		});
		if (sc.count() > 0) {
			showCount();
		}
	}

	private void search() {
		Double t = parse(find);
		Session s = Session.active();
		if (t == null || s == null || s.thread == null || s.thread.midletInstance() == null) {
			return;
		}
		status.setText("Đang quét...");
		final Object root = s.thread.midletInstance();
		new Thread(() -> {
			try {
				sc.search(root, t);
			} catch (Throwable e) {
				activity.runOnUiThread(() -> status.setText("Quét lỗi: " + e));
				return;
			}
			activity.runOnUiThread(() -> {
				selected = -1;
				showCount();
			});
		}, "mem-scan").start();
	}

	private void edit() {
		final Double t = parse(set);
		if (t == null) {
			return;
		}
		if (sc.count() == 0) {
			Toast.makeText(activity, "Chưa có vị trí nào để sửa", Toast.LENGTH_SHORT).show();
			return;
		}
		if (selected >= 0) {
			Toast.makeText(activity, sc.editAt(selected, t) ? "Đã sửa" : "Không sửa được", Toast.LENGTH_SHORT).show();
			showCount();
			return;
		}
		if (sc.count() > 200) {
			new AlertDialog.Builder(activity).setTitle("Còn quá nhiều vị trí")
					.setMessage("Sửa " + sc.count() + " vị trí cùng lúc có thể làm game lỗi. Nên lọc lại cho còn ít hơn.")
					.setPositiveButton("Vẫn sửa", (d, w) -> {
						Toast.makeText(activity, "Đã sửa " + sc.editAll(t) + " vị trí", Toast.LENGTH_SHORT).show();
						showCount();
					}).setNegativeButton(android.R.string.cancel, null).show();
			return;
		}
		Toast.makeText(activity, "Đã sửa " + sc.editAll(t) + " vị trí", Toast.LENGTH_SHORT).show();
		showCount();
	}

	private void showCount() {
		List<String> pv = sc.preview(MAX_ROWS);
		status.setText("Còn " + sc.count() + " vị trí" + (sc.truncated() ? " (đã giới hạn)" : "")
				+ (selected >= 0 ? " · chọn dòng " + (selected + 1) : ""));
		bEdit.setText(selected >= 0 ? "Sửa dòng" : "Sửa hết");
		rows.removeAllViews();
		for (int i = 0; i < pv.size(); i++) {
			final int idx = i;
			TextView r = label(pv.get(i) + "  [" + sc.kindOfAt(i) + "]", 12, TEXT);
			r.setPadding((int) (6 * dp), (int) (4 * dp), (int) (6 * dp), (int) (4 * dp));
			r.setBackground(selected == i ? box(ACCENT_BG, 6) : null);
			r.setOnClickListener(v -> {
				selected = selected == idx ? -1 : idx;
				showCount();
			});
			rows.addView(r);
		}
		if (sc.count() > pv.size()) {
			rows.addView(label("… còn " + (sc.count() - pv.size()) + " vị trí nữa, hãy đổi số trong game rồi bấm Lọc", 11, DIM));
		}
	}

	void dismiss() {
		hideIme();
		if (getParent() instanceof ViewGroup) {
			((ViewGroup) getParent()).removeView(this);
		}
		if (current.get() == this) {
			current = new WeakReference<>(null);
		}
	}

	private void hideIme() {
		try {
			android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager)
					activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
			im.hideSoftInputFromWindow(getWindowToken(), 0);
		} catch (Exception ignored) {
		}
	}

	private Double parse(EditText e) {
		try {
			return Double.parseDouble(e.getText().toString().trim());
		} catch (NumberFormatException ex) {
			e.setError("Nhập một số");
			return null;
		}
	}

	private boolean drag(View v, MotionEvent e) {
		switch (e.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
				downX = e.getRawX();
				downY = e.getRawY();
				startTx = getTranslationX();
				startTy = getTranslationY();
				return true;
			case MotionEvent.ACTION_MOVE:
				setTranslationX(startTx + e.getRawX() - downX);
				setTranslationY(startTy + e.getRawY() - downY);
				return true;
			default:
				return true;
		}
	}

	private GradientDrawable box(int color, int radius) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(radius * dp);
		return g;
	}

	private TextView label(String t, int sp, int color) {
		TextView v = new TextView(activity);
		v.setText(t);
		v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
		v.setTextColor(color);
		return v;
	}

	private TextView chip(String t, boolean toggle) {
		TextView v = label(t, 12, toggle ? ACCENT : TEXT);
		v.setGravity(Gravity.CENTER);
		v.setBackground(box(toggle ? ACCENT_BG : CARD2, 8));
		v.setPadding((int) (10 * dp), (int) (7 * dp), (int) (10 * dp), (int) (7 * dp));
		return v;
	}

	private void paintChip(TextView c, boolean on) {
		c.setBackground(box(on ? ACCENT_BG : CARD2, 8));
		c.setTextColor(on ? ACCENT : DIM);
	}

	private LayoutParams gap() {
		LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMarginStart((int) (5 * dp));
		return lp;
	}

	private EditText field(String hint) {
		EditText e = new EditText(activity);
		e.setHint(hint);
		e.setHintTextColor(DIM);
		e.setTextColor(TEXT);
		e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
		e.setSingleLine(true);
		e.setBackground(box(CARD2, 8));
		e.setPadding((int) (10 * dp), 0, (int) (10 * dp), 0);
		e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		return e;
	}
}
