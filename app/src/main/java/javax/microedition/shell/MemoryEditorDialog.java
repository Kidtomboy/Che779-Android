package javax.microedition.shell;

import android.app.Activity;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

/** Hộp thoại tìm và sửa số trong game (chỉ dùng khi game chưa kết nối mạng). */
final class MemoryEditorDialog {
	private static MemoryScanner scanner;
	private static int scannerSession = -1;

	private MemoryEditorDialog() {
	}

	static void show(Activity a) {
		Session s = Session.active();
		if (s == null || s.thread == null || s.thread.midletInstance() == null) {
			Toast.makeText(a, "Chưa có game đang chạy để sửa", Toast.LENGTH_SHORT).show();
			return;
		}
		if (s.isOnline()) {
			new AlertDialog.Builder(a).setTitle("Sửa bộ nhớ đã khoá")
					.setMessage("Game này đã kết nối mạng trong phiên chạy. Để tránh gian lận khi chơi trực tuyến, tính năng chỉ dùng được khi game chưa online. Thoát hẳn tab rồi mở lại để dùng.")
					.setPositiveButton(android.R.string.ok, null).show();
			return;
		}
		SnapshotHelper.takeAsync(s, "truoc-khi-sua-bo-nho");
		if (scanner == null || scannerSession != s.id) {
			scanner = new MemoryScanner();
			scannerSession = s.id;
		}
		final MemoryScanner sc = scanner;
		final Session sess = s;
		int pad = (int) (16 * a.getResources().getDisplayMetrics().density);
		LinearLayout col = new LinearLayout(a);
		col.setOrientation(LinearLayout.VERTICAL);
		col.setPadding(pad, pad / 2, pad, 0);
		TextView hint = new TextView(a);
		hint.setText("1) Nhập số đang hiển thị trong game rồi bấm Tìm.\n2) Đổi số trong game, nhập số mới rồi bấm Lọc lại cho tới khi còn ít kết quả.\n3) Nhập giá trị muốn đặt rồi bấm Sửa tất cả.");
		hint.setTextSize(13);
		col.addView(hint);
		final EditText find = new EditText(a);
		find.setHint("Giá trị cần tìm");
		find.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		col.addView(find);
		LinearLayout row = new LinearLayout(a);
		Button bFind = new Button(a);
		bFind.setText("Tìm");
		Button bRefine = new Button(a);
		bRefine.setText("Lọc lại");
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
		row.addView(bFind, lp);
		row.addView(bRefine, lp);
		col.addView(row);
		final TextView result = new TextView(a);
		result.setText("Chưa tìm. Đang lưu: " + sc.count() + " vị trí");
		result.setPadding(0, pad / 2, 0, pad / 2);
		col.addView(result);
		final EditText set = new EditText(a);
		set.setHint("Giá trị mới");
		set.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		col.addView(set);
		Button bEdit = new Button(a);
		bEdit.setText("Sửa tất cả");
		col.addView(bEdit);
		ScrollView sv = new ScrollView(a);
		sv.addView(col);
		final AlertDialog dlg = new AlertDialog.Builder(a).setTitle("Sửa bộ nhớ game (ngoại tuyến)")
				.setView(sv).setPositiveButton("Đóng", null).create();

		final Runnable showCount = () -> {
			List<String> pv = sc.preview(6);
			StringBuilder b = new StringBuilder("Còn " + sc.count() + " vị trí" + (sc.truncated() ? " (đã giới hạn)" : ""));
			for (String x : pv) {
				b.append('\n').append(x);
			}
			result.setText(b.toString());
		};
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
		dlg.show();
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
