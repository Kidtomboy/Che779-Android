package javax.microedition.shell;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

/** Bảng tìm và sửa số trong game (chỉ dùng khi game chưa kết nối mạng). */
final class MemoryEditorDialog {
	private static final int CARD = 0xFF1B1F23, CARD2 = 0xFF22272C, LINE = 0xFF2D343B, TEXT = 0xFFD8DDE2,
			DIM = 0xFF8B949C, ACCENT = 0xFF9CC5B5, ON_ACCENT = 0xFF10201B, ROSE = 0xFFD49A9A, ROSE_BG = 0xFF3B2A2B,
			SKY = 0xFF9DB7D5, SKY_BG = 0xFF26313F;

	private static MemoryScanner scanner;
	private static int scannerSession = -1;

	private MemoryEditorDialog() {
	}

	private static int dp(Activity a, int v) {
		return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
	}

	private static GradientDrawable shape(Activity a, int color, int radiusDp, int stroke) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(dp(a, radiusDp));
		if (stroke != 0) {
			g.setStroke(dp(a, 1), stroke);
		}
		return g;
	}

	private static TextView text(Activity a, String t, int sp, int color, boolean bold) {
		TextView v = new TextView(a);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(color);
		if (bold) {
			v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
		}
		return v;
	}

	private static TextView button(Activity a, String label, boolean primary) {
		TextView b = text(a, label, 14, primary ? ON_ACCENT : TEXT, primary);
		b.setGravity(Gravity.CENTER);
		b.setBackground(shape(a, primary ? ACCENT : CARD2, 14, primary ? 0 : LINE));
		b.setPadding(dp(a, 16), 0, dp(a, 16), 0);
		return b;
	}

	private static EditText field(Activity a, String hint) {
		EditText e = new EditText(a);
		e.setHint(hint);
		e.setHintTextColor(DIM);
		e.setTextColor(TEXT);
		e.setTextSize(15);
		e.setSingleLine(true);
		e.setBackground(shape(a, CARD2, 12, 0));
		e.setPadding(dp(a, 14), 0, dp(a, 14), 0);
		e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		return e;
	}

	private static LinearLayout card(Activity a) {
		LinearLayout c = new LinearLayout(a);
		c.setOrientation(LinearLayout.VERTICAL);
		c.setBackground(shape(a, CARD, 18, LINE));
		c.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.topMargin = dp(a, 10);
		c.setLayoutParams(lp);
		return c;
	}

	private static Dialog sheet(Activity a, LinearLayout content, String title, String sub) {
		LinearLayout root = new LinearLayout(a);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 18));
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(0xFF14171A);
		float r = dp(a, 26);
		bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
		root.setBackground(bg);
		root.addView(text(a, title, 20, TEXT, true));
		TextView s = text(a, sub, 12, DIM, false);
		s.setPadding(0, dp(a, 2), 0, dp(a, 4));
		root.addView(s);
		root.addView(content);
		ScrollView sv = new ScrollView(a);
		sv.addView(root);
		final Dialog d = new Dialog(a);
		d.requestWindowFeature(Window.FEATURE_NO_TITLE);
		d.setContentView(sv);
		d.setCanceledOnTouchOutside(false);
		Window w = d.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
			int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.5f);
			w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			w.setGravity(Gravity.BOTTOM);
			// không chắn game: chạm ở phía trên vẫn đi vào game, để đổi số rồi Lọc lại
			w.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
			w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
			w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
			sv.setMinimumHeight(0);
			root.measure(View.MeasureSpec.makeMeasureSpec(a.getResources().getDisplayMetrics().widthPixels,
					View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
			if (root.getMeasuredHeight() > maxH) {
				w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, maxH);
			}
		}
		TextView x = text(a, "Đóng", 13, DIM, false);
		x.setPadding(dp(a, 8), dp(a, 6), dp(a, 8), dp(a, 6));
		x.setOnClickListener(v -> d.dismiss());
		root.addView(x, 0, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT));
		return d;
	}

	static void show(Activity a) {
		Session s = Session.active();
		if (s == null || s.thread == null || s.thread.midletInstance() == null) {
			Toast.makeText(a, "Chưa có game đang chạy để sửa", Toast.LENGTH_SHORT).show();
			return;
		}
		if (s.isOnline()) {
			LinearLayout c = new LinearLayout(a);
			c.setOrientation(LinearLayout.VERTICAL);
			TextView warn = text(a, "Bị khoá với game có mở mạng, vì sửa dữ liệu ở máy khách có thể bị server phát hiện. "
					+ "Thoát hẳn tab rồi mở lại để dùng.", 13, ROSE, false);
			warn.setBackground(shape(a, ROSE_BG, 14, 0));
			warn.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
			LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
					ViewGroup.LayoutParams.WRAP_CONTENT);
			wl.topMargin = dp(a, 10);
			c.addView(warn, wl);
			final Dialog d = sheet(a, c, "Sửa bộ nhớ game", "Chỉ game offline");
			TextView close = button(a, "Đóng", false);
			close.setOnClickListener(v -> d.dismiss());
			LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 50));
			cl.topMargin = dp(a, 12);
			c.addView(close, cl);
			DialogGate.present(d);
			return;
		}
		SnapshotHelper.takeAsync(s, "truoc-khi-sua-bo-nho");
		if (scanner == null || scannerSession != s.id) {
			scanner = new MemoryScanner();
			scannerSession = s.id;
		}
		final MemoryScanner sc = scanner;
		final Session sess = s;

		LinearLayout col = new LinearLayout(a);
		col.setOrientation(LinearLayout.VERTICAL);

		LinearLayout search = card(a);
		final EditText find = field(a, "Giá trị cần tìm");
		search.addView(find, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 46)));
		LinearLayout btns = new LinearLayout(a);
		btns.setOrientation(LinearLayout.HORIZONTAL);
		btns.setPadding(0, dp(a, 10), 0, 0);
		TextView bFind = button(a, "Tìm", true);
		TextView bRefine = button(a, "Lọc lại", false);
		LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(0, dp(a, 46), 1f);
		fl.setMarginEnd(dp(a, 6));
		btns.addView(bFind, fl);
		LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(0, dp(a, 46), 1f);
		rl.setMarginStart(dp(a, 6));
		btns.addView(bRefine, rl);
		search.addView(btns);
		col.addView(search);
		LinearLayout chipRow = new LinearLayout(a);
		chipRow.setOrientation(LinearLayout.HORIZONTAL);
		chipRow.setPadding(0, dp(a, 8), 0, 0);
		final String[] kn = {"Số nguyên", "Dài", "Số thực", "Mảng"};
		final int[] km = {MemoryScanner.T_INT, MemoryScanner.T_LONG, MemoryScanner.T_REAL, MemoryScanner.T_ARRAY};
		final int[] mask = {15};
		final Runnable[] after = new Runnable[1];
		for (int i = 0; i < kn.length; i++) {
			final int bit = km[i];
			final TextView chip = text(a, kn[i], 12, ACCENT, false);
			chip.setPadding(dp(a, 12), dp(a, 6), dp(a, 12), dp(a, 6));
			chip.setBackground(shape(a, 0xFF243630, 14, 0));
			chip.setOnClickListener(v -> {
				mask[0] ^= bit;
				boolean on = (mask[0] & bit) != 0;
				chip.setBackground(shape(a, on ? 0xFF243630 : CARD2, 14, 0));
				chip.setTextColor(on ? ACCENT : DIM);
				sc.retainKinds(mask[0]);
				if (after[0] != null) {
					after[0].run();
				}
			});
			LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
					ViewGroup.LayoutParams.WRAP_CONTENT);
			cl.setMarginEnd(dp(a, 6));
			chipRow.addView(chip, cl);
		}
		col.addView(chipRow);

		LinearLayout resCard = card(a);
		final TextView result = text(a, "Chưa tìm. Đang lưu: " + sc.count() + " vị trí", 14, TEXT, false);
		resCard.addView(result);
		final LinearLayout rows = new LinearLayout(a);
		rows.setOrientation(LinearLayout.VERTICAL);
		resCard.addView(rows);
		col.addView(resCard);

		LinearLayout editCard = card(a);
		final EditText set = field(a, "Giá trị mới");
		editCard.addView(set, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 46)));
		TextView bEdit = button(a, "Sửa tất cả", true);
		LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 46));
		el.topMargin = dp(a, 10);
		editCard.addView(bEdit, el);
		TextView bUndo = button(a, "Hoàn tác lần sửa gần nhất", false);
		LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 42));
		ul.topMargin = dp(a, 8);
		editCard.addView(bUndo, ul);
		bUndo.setOnClickListener(v -> {
			int n = sc.undo();
			Toast.makeText(a, n > 0 ? "Đã hoàn tác " + n + " vị trí" : "Không có gì để hoàn tác",
					Toast.LENGTH_SHORT).show();
		});
		col.addView(editCard);

		TextView tip = text(a, "Mẹo: bảng này không chắn game. Tìm số hiện tại, chơi để số đổi (chạm vào game phía trên), nhập số mới rồi bấm Lọc lại; "
				+ "lặp lại tới khi còn ít vị trí thì Sửa. "
				+ "Dữ liệu được chụp tự động trước khi sửa.", 13, SKY, false);
		tip.setBackground(shape(a, SKY_BG, 14, 0));
		tip.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
		LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		tl.topMargin = dp(a, 10);
		col.addView(tip, tl);

		final Dialog dlg = sheet(a, col, "Sửa bộ nhớ game", "Chỉ game offline");

		final Runnable[] showCountRef = new Runnable[1];
		final Runnable showCount = () -> {
			List<String> pv = sc.preview(6);
			StringBuilder b = new StringBuilder("Còn " + sc.count() + " vị trí" + (sc.truncated() ? " (đã giới hạn)" : ""));
			for (String x : pv) {
				b.append('\n').append(x);
			}
			result.setText("Còn " + sc.count() + " vị trí" + (sc.truncated() ? " (đã giới hạn)" : ""));
			rows.removeAllViews();
			for (int i = 0; i < pv.size(); i++) {
				final int idx = i;
				LinearLayout r = new LinearLayout(a);
				r.setOrientation(LinearLayout.HORIZONTAL);
				r.setGravity(Gravity.CENTER_VERTICAL);
				r.setPadding(0, dp(a, 6), 0, 0);
				TextView label = text(a, pv.get(i) + "  [" + sc.kindOfAt(i) + "]", 13, TEXT, false);
				r.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
				TextView edit = button(a, "Sửa", false);
				edit.setOnClickListener(v -> {
					final EditText input = field(a, "Giá trị mới");
					new AlertDialog.Builder(a).setTitle("Sửa vị trí này").setView(input)
							.setPositiveButton("Sửa", (d, w) -> {
								Double t = parse(input);
								if (t != null) {
									Toast.makeText(a, sc.editAt(idx, t) ? "Đã sửa" : "Không sửa được", Toast.LENGTH_SHORT).show();
									showCountRef[0].run();
								}
							}).setNegativeButton(android.R.string.cancel, null).show();
				});
				r.addView(edit, new LinearLayout.LayoutParams(dp(a, 64), dp(a, 36)));
				rows.addView(r);
			}
		};
		showCountRef[0] = showCount;
		after[0] = showCount;
		bFind.setOnClickListener(v -> {
			Double t = parse(find);
			if (t == null) {
				return;
			}
			result.setText("Đang quét...");
			final Object root = sess.thread.midletInstance();
			new Thread(() -> {
				try {
					sc.search(root, t);
				} catch (Throwable e) {
					a.runOnUiThread(() -> result.setText("Quét lỗi: " + e));
					return;
				}
				a.runOnUiThread(showCount);
			}, "mem-scan").start();
		});
		bRefine.setOnClickListener(v -> {
			Double t = parse(find);
			if (t == null) {
				return;
			}
			sc.refine(t);
			showCount.run();
		});
		bEdit.setOnClickListener(v -> {
			Double t = parse(set);
			if (t == null) {
				return;
			}
			if (sc.count() == 0) {
				Toast.makeText(a, "Chưa có vị trí nào để sửa", Toast.LENGTH_SHORT).show();
				return;
			}
			if (sc.count() > 200) {
				new AlertDialog.Builder(a).setTitle("Còn quá nhiều vị trí")
						.setMessage("Sửa " + sc.count() + " vị trí cùng lúc có thể làm game lỗi. Nên lọc lại cho còn ít hơn.")
						.setPositiveButton("Vẫn sửa", (d, w) -> {
							int ok = sc.editAll(t);
							Toast.makeText(a, "Đã sửa " + ok + " vị trí", Toast.LENGTH_SHORT).show();
						}).setNegativeButton(android.R.string.cancel, null).show();
				return;
			}
			int ok = sc.editAll(t);
			Toast.makeText(a, "Đã sửa " + ok + " vị trí", Toast.LENGTH_SHORT).show();
		});
		DialogGate.present(dlg);
	}

	private static Double parse(EditText e) {
		try {
			return Double.parseDouble(e.getText().toString().trim());
		} catch (NumberFormatException ex) {
			e.setError("Nhập một số");
			return null;
		}
	}
}
