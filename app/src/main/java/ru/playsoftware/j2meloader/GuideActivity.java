package ru.playsoftware.j2meloader;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Hướng dẫn theo việc cần làm: bốn nhóm, mỗi nhóm vài bước ngắn gắn với giao diện hiện tại. */
public class GuideActivity extends Activity {
	private static final int BG = 0xFF14171A, CARD = 0xFF1B1F23, CARD2 = 0xFF22272C, LINE = 0xFF2D343B,
			TEXT = 0xFFD8DDE2, DIM = 0xFF8B949C, ACCENT = 0xFF9CC5B5, ACCENT_BG = 0xFF243630;

	private static final String[] TABS = {"Bắt đầu", "Nhiều tab", "Phím", "Sự cố"};
	private static final String[][][] STEPS = {
			{
					{"Thêm game", "Bấm dấu + ở góc trên của Thư viện, chọn tệp .jar hoặc .jad."},
					{"Mở game", "Chạm vào ô game. Giữ ô game để mở bảng thao tác: Chơi, Tab mới, Cấu hình, Lưu dữ liệu và nhiều mục khác."},
					{"Về menu mà game vẫn chạy", "Bấm nút nhà ở thanh trên. Game xuống nền và hiện ở kệ Đang chạy đầu Thư viện."},
					{"Mở thêm tab", "Từ Thư viện chọn game khác, hoặc bấm + ở dải tab trong game."},
			},
			{
					{"Chuyển tab", "Chạm chip tab ở dải phía trên game. Giữ chip để đổi tên."},
					{"Chế độ lưới", "Mở Bảng nhanh (nút ba chấm ở thanh trên) rồi chọn Lưới để thấy nhiều tab cùng lúc."},
					{"Trang Phiên", "Mục Phiên ở thanh dưới của Thư viện: mở, tạm dừng, đóng hoặc khoá từng phiên, lọc Online và Offline."},
					{"Khoá tab", "Tab đã khoá không đóng nhầm được. Mở khoá bằng biểu tượng ổ khoá ở trang Phiên hoặc trong Bảng nhanh."},
			},
			{
					{"Bàn phím Nokia và Android", "Bảng nhanh có hai nút chọn loại bàn phím. Bấm lại để ẩn."},
					{"Đồng bộ phím", "Ở chế độ lưới, một lần bấm phím gửi tới nhiều tab. Chia nhóm theo màu."},
					{"Macro", "Bảng nhanh, mục Macro: ghi và phát lại chuỗi phím. Game online sẽ có cảnh báo."},
					{"Sửa bố cục phím", "Bảng nhanh, mục Thêm, chọn các mục bố cục phím ảo. Bố cục lưu theo từng game."},
			},
			{
					{"Game dừng đột ngột", "Đầu Thư viện hiện thẻ sự cố có nút Mở lại và Lưu nhật ký."},
					{"Mất dữ liệu", "Giữ ô game, chọn Lưu dữ liệu để chụp hoặc khôi phục. Bản tự động được chụp khi đóng tab và trước khi sửa bộ nhớ."},
					{"Game chậm hoặc nóng máy", "Bảng nhanh có Tốc độ và Pin. Tạm dừng chỉ dùng được với game offline."},
					{"Gửi nhật ký lỗi", "Trang Công cụ, mục Lưu nhật ký lỗi, rồi gửi tệp cho người hỗ trợ."},
			},
	};

	private LinearLayout list;
	private final TextView[] tabViews = new TextView[TABS.length];
	private int tab;

	private int dp(int v) {
		return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
	}

	private GradientDrawable shape(int color, int radiusDp, int stroke) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(color);
		g.setCornerRadius(dp(radiusDp));
		if (stroke != 0) {
			g.setStroke(dp(1), stroke);
		}
		return g;
	}

	private TextView text(String t, int sp, int color, boolean bold) {
		TextView v = new TextView(this);
		v.setText(t);
		v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
		v.setTextColor(color);
		if (bold) {
			v.setTypeface(null, android.graphics.Typeface.BOLD);
		}
		return v;
	}

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setTitle(R.string.guide_title);
		if (savedInstanceState != null) {
			tab = Math.max(0, Math.min(TABS.length - 1, savedInstanceState.getInt("tab")));
		}
		LinearLayout root = new LinearLayout(this);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setBackgroundColor(BG);
		root.setPadding(dp(16), dp(16), dp(16), dp(8));

		LinearLayout header = new LinearLayout(this);
		header.setOrientation(LinearLayout.HORIZONTAL);
		header.setGravity(Gravity.CENTER_VERTICAL);
		ImageView back = new ImageView(this);
		back.setImageResource(R.drawable.tki_back);
		back.setImageTintList(ColorStateList.valueOf(TEXT));
		back.setPadding(dp(11), dp(11), dp(11), dp(11));
		back.setBackground(shape(CARD2, 14, LINE));
		back.setContentDescription("Quay lại");
		back.setOnClickListener(v -> finish());
		header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
		LinearLayout col = new LinearLayout(this);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(dp(12), 0, 0, 0);
		col.addView(text("Hướng dẫn", 22, TEXT, true));
		col.addView(text("Trình bày theo việc cần làm", 12, DIM, false));
		header.addView(col);
		root.addView(header);

		LinearLayout seg = new LinearLayout(this);
		seg.setOrientation(LinearLayout.HORIZONTAL);
		seg.setBackground(shape(CARD, 16, LINE));
		seg.setPadding(dp(4), dp(4), dp(4), dp(4));
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			TextView t = text(TABS[i], 13, DIM, false);
			t.setGravity(Gravity.CENTER);
			t.setOnClickListener(v -> {
				tab = idx;
				render();
			});
			tabViews[i] = t;
			seg.addView(t, new LinearLayout.LayoutParams(0, dp(40), 1f));
		}
		LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		sl.topMargin = dp(14);
		root.addView(seg, sl);

		ScrollView sv = new ScrollView(this);
		sv.setVerticalScrollBarEnabled(false);
		list = new LinearLayout(this);
		list.setOrientation(LinearLayout.VERTICAL);
		list.setPadding(0, dp(8), 0, dp(16));
		sv.addView(list);
		root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		setContentView(root);
		render();
	}

	private void render() {
		for (int i = 0; i < tabViews.length; i++) {
			boolean on = i == tab;
			tabViews[i].setTextColor(on ? ACCENT : DIM);
			tabViews[i].setBackground(on ? shape(ACCENT_BG, 12, 0) : null);
		}
		list.removeAllViews();
		TextView label = text(tab == 3 ? "KHI GẶP LỖI" : "VIỆC CẦN LÀM", 11, DIM, true);
		label.setLetterSpacing(0.08f);
		label.setPadding(dp(4), dp(10), 0, dp(8));
		list.addView(label);
		LinearLayout card = new LinearLayout(this);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setBackground(shape(CARD, 18, LINE));
		card.setPadding(dp(14), dp(6), dp(14), dp(6));
		String[][] steps = STEPS[tab];
		for (int i = 0; i < steps.length; i++) {
			if (i > 0) {
				View d = new View(this);
				d.setBackgroundColor(LINE);
				card.addView(d, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
			}
			LinearLayout row = new LinearLayout(this);
			row.setOrientation(LinearLayout.HORIZONTAL);
			row.setPadding(0, dp(12), 0, dp(12));
			TextView n = text(String.valueOf(i + 1), 12, ACCENT, true);
			n.setGravity(Gravity.CENTER);
			n.setBackground(shape(ACCENT_BG, 14, 0));
			row.addView(n, new LinearLayout.LayoutParams(dp(28), dp(28)));
			LinearLayout col = new LinearLayout(this);
			col.setOrientation(LinearLayout.VERTICAL);
			col.setPadding(dp(12), 0, 0, 0);
			col.addView(text(steps[i][0], 16, TEXT, false));
			TextView sub = text(steps[i][1], 13, DIM, false);
			sub.setPadding(0, dp(2), 0, 0);
			col.addView(sub);
			row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
			card.addView(row);
		}
		list.addView(card);
	}

	@Override
	protected void onSaveInstanceState(Bundle out) {
		super.onSaveInstanceState(out);
		out.putInt("tab", tab);
	}
}
