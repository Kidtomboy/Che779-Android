/*
 *  Che779 Android - màn quản lý macro đã lưu (ở menu chính): xem, đổi tên, xoá và chọn tốc độ phát mặc định.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public class MacroLibraryActivity extends Activity {
	private static final int BG = 0xFF14171A;
	private static final int CARD = 0xFF1B1F23;
	private static final int CARD2 = 0xFF22272C;
	private static final int TEXT = 0xFFD8DDE2;
	private static final int DIM = 0xFF8B949C;
	private static final int ACCENT = 0xFF9CC5B5;
	private static final int ACCENT_BG = 0xFF243630;
	private static final int ROSE = 0xFFD49A9A;
	private static final int ROSE_BG = 0xFF3B2A2B;

	private LinearLayout box;

	private int dp(int v) {
		return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
	}

	private GradientDrawable shape(int color, int r) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(dp(r));
		return g;
	}

	private TextView text(String t, int sp, int color, boolean bold) {
		TextView v = new TextView(this);
		v.setText(t);
		v.setTextSize(sp);
		v.setTextColor(color);
		if (bold) {
			v.setTypeface(v.getTypeface(), Typeface.BOLD);
		}
		return v;
	}

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		if (getActionBar() != null) {
			getActionBar().hide();
		}
		LinearLayout root = new LinearLayout(this);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setBackgroundColor(BG);
		root.setPadding(dp(14), dp(10), dp(14), dp(10));
		LinearLayout head = new LinearLayout(this);
		head.setGravity(Gravity.CENTER_VERTICAL);
		TextView back = text("←", 20, TEXT, false);
		back.setPadding(dp(4), dp(4), dp(14), dp(4));
		back.setOnClickListener(v -> finish());
		head.addView(back);
		head.addView(text("Macro", 18, TEXT, true));
		root.addView(head);
		ScrollView sv = new ScrollView(this);
		box = new LinearLayout(this);
		box.setOrientation(LinearLayout.VERTICAL);
		sv.addView(box);
		root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		setContentView(root);
	}

	@Override
	protected void onResume() {
		super.onResume();
		build();
	}

	private LinearLayout card() {
		LinearLayout c = new LinearLayout(this);
		c.setOrientation(LinearLayout.VERTICAL);
		c.setBackground(shape(CARD, 18));
		c.setPadding(dp(14), dp(12), dp(14), dp(12));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.topMargin = dp(10);
		c.setLayoutParams(lp);
		return c;
	}

	private TextView chip(String label, int bg, int fg) {
		TextView t = text(label, 13, fg, false);
		t.setGravity(Gravity.CENTER);
		t.setPadding(dp(12), dp(8), dp(12), dp(8));
		t.setBackground(shape(bg, 16));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.setMarginStart(dp(6));
		t.setLayoutParams(lp);
		return t;
	}

	private void build() {
		box.removeAllViews();
		TextView l1 = text("MACRO ĐÃ LƯU", 12, DIM, true);
		l1.setPadding(dp(4), dp(14), 0, 0);
		box.addView(l1);
		List<String> names = MacroLibrary.names(this);
		LinearLayout saved = card();
		if (names.isEmpty()) {
			saved.addView(text("Chưa có macro nào. Trong game, mở thanh công cụ nổi, bấm Macro, ghi rồi chọn Đã lưu, Lưu macro tab này.",
					14, DIM, false));
		}
		for (final String n : names) {
			LinearLayout row = new LinearLayout(this);
			row.setGravity(Gravity.CENTER_VERTICAL);
			row.setPadding(0, dp(6), 0, dp(6));
			LinearLayout col = new LinearLayout(this);
			col.setOrientation(LinearLayout.VERTICAL);
			col.addView(text(n, 16, TEXT, false));
			col.addView(text(MacroLibrary.steps(this, n) + " bước · " + String.format(Locale.US, "%.1fs",
					MacroLibrary.durationMs(this, n) / 1000.0), 12, DIM, false));
			row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
			TextView ren = chip("Đổi tên", CARD2, TEXT);
			ren.setOnClickListener(v -> rename(n));
			TextView del = chip("Xóa", ROSE_BG, ROSE);
			del.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Xóa macro")
					.setMessage("Xóa macro \"" + n + "\"?")
					.setPositiveButton("Xóa", (d, w) -> {
						MacroLibrary.delete(this, n);
						build();
					}).setNegativeButton("Hủy", null).show());
			row.addView(ren);
			row.addView(del);
			saved.addView(row);
		}
		box.addView(saved);

		TextView l2 = text("CÁCH PHÁT", 12, DIM, true);
		l2.setPadding(dp(4), dp(18), 0, 0);
		box.addView(l2);
		LinearLayout play = card();
		play.addView(text("Tốc độ phát mặc định", 16, TEXT, false));
		LinearLayout chips = new LinearLayout(this);
		chips.setPadding(0, dp(8), 0, 0);
		float cur = MacroLibrary.defaultSpeed(this);
		final float[] vals = {0.5f, 1f, 2f};
		String[] labels = {"Chậm ½x", "Bình thường 1x", "Nhanh 2x"};
		for (int i = 0; i < vals.length; i++) {
			final float v = vals[i];
			boolean on = v == cur;
			TextView c = chip(labels[i], on ? ACCENT_BG : CARD2, on ? ACCENT : DIM);
			c.setOnClickListener(x -> {
				MacroLibrary.setDefaultSpeed(this, v);
				build();
			});
			chips.addView(c);
		}
		play.addView(chips);
		play.addView(text("Có hiệu lực từ lần mở game kế tiếp. Trong game vẫn đổi tạm được bằng nút 1x trên bảng macro. "
				+ "Game có mạng có thể coi macro là gian lận, hãy cân nhắc.", 12, DIM, false));
		box.addView(play);
	}

	private void rename(final String from) {
		final EditText in = new EditText(this);
		in.setSingleLine(true);
		in.setText(from);
		new AlertDialog.Builder(this).setTitle("Đổi tên macro").setView(in)
				.setPositiveButton("Lưu", (d, w) -> {
					if (!MacroLibrary.rename(this, from, in.getText().toString())) {
						Toast.makeText(this, "Tên trống hoặc đã có", Toast.LENGTH_SHORT).show();
					}
					build();
				}).setNegativeButton("Hủy", null).show();
	}
}
