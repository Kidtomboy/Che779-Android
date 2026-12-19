/*
 *  Che779 Android - sửa macro: xem từng bước (phím và chạm), xoá bước, đổi nhanh hoặc chậm cả macro.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

final class MacroEditor {
	private MacroEditor() {
	}

	static void show(final Context c, final MacroManager macro, final int slot, final Runnable done) {
		final List<long[]> steps = macro.steps(slot);
		if (steps.isEmpty()) {
			Toast.makeText(c, "Tab này chưa có macro để sửa", Toast.LENGTH_SHORT).show();
			return;
		}
		final List<String> labels = new ArrayList<>();
		final ArrayAdapter<String> ad = new ArrayAdapter<>(c, android.R.layout.simple_list_item_1, labels);
		final Runnable fill = () -> {
			labels.clear();
			for (long[] e : steps) {
				labels.add(MacroManager.describe(e));
			}
			ad.notifyDataSetChanged();
		};
		fill.run();
		ListView lv = new ListView(c);
		lv.setAdapter(ad);
		lv.setOnItemClickListener((p, v, pos, id) -> new AlertDialog.Builder(c)
				.setTitle(labels.get(pos))
				.setItems(new String[]{"Xóa bước này", "Dời sớm 0,1 giây", "Dời muộn 0,1 giây"}, (d, which) -> {
					long[] e = steps.get(pos);
					if (which == 0) {
						steps.remove(pos);
					} else {
						e[0] = Math.max(0, e[0] + (which == 1 ? -100 : 100));
					}
					fill.run();
				}).show());
		new AlertDialog.Builder(c)
				.setTitle("Sửa macro tab " + slot + " (" + steps.size() + " bước)")
				.setView(lv)
				.setPositiveButton("Lưu", (d, w) -> {
					macro.replace(slot, steps);
					if (done != null) {
						done.run();
					}
				})
				.setNeutralButton("Đổi tốc độ", (d, w) -> new AlertDialog.Builder(c)
						.setTitle("Tốc độ phát của cả macro")
						.setItems(new String[]{"Nhanh gấp đôi", "Chậm gấp đôi"}, (d2, which) -> {
							for (long[] e : steps) {
								e[0] = which == 0 ? e[0] / 2 : e[0] * 2;
							}
							macro.replace(slot, steps);
							if (done != null) {
								done.run();
							}
						}).show())
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}
}
