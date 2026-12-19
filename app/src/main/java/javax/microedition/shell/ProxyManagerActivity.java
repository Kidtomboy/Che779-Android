/*
 *  Che779 Emulator - quản lý proxy trong Thiết lập: lọc theo loại, nhập file/dán, kiểm tra hàng loạt, xóa hàng loạt.
 *  Licensed under the Apache License, Version 2.0 (same as J2ME Loader).
 */
package javax.microedition.shell;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Proxy không giới hạn số lượng; chia theo HTTP/SOCKS4/SOCKS5; kiểm tra và xóa hàng loạt. */
public class ProxyManagerActivity extends Activity {
	private static final int REQ_FILE = 7801;
	private static final int THREADS = 20;
	private static final int TIMEOUT_MS = 6000;
	private static final String[] FILTERS = {"Tất cả", "HTTP", "SOCKS4", "SOCKS5"};
	private static final String[] MODES = {"Tự động", "HTTP", "SOCKS4", "SOCKS5"};

	private static final class Result {
		int ms; // >=0 sống; -1 chết
	}

	private final Handler ui = new Handler(Looper.getMainLooper());
	private SharedPreferences sp;
	private final ArrayList<NetConfig> all = new ArrayList<>();
	private final ArrayList<NetConfig> shown = new ArrayList<>();
	private final HashSet<String> sel = new HashSet<>();
	private final HashMap<String, Result> res = new HashMap<>();
	private int filter; // 0 tất cả, 1 http, 2 socks4, 3 socks5
	private int mode; // kiểu kiểm tra: 0 tự động ...
	private BaseAdapter adapter;
	private TextView status;
	private TextView[] chips;
	private TextView modeBtn;
	private EditText importText;
	private volatile boolean testing;
	private volatile ExecutorService pool;
	private boolean refreshQueued;

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		setTitle("Quản lý proxy");
		sp = getSharedPreferences(getPackageName() + "_preferences", Context.MODE_MULTI_PROCESS);
		buildUi();
		reload();
	}

	@Override
	protected void onPause() {
		super.onPause();
		Che779Backup.saveAsync(this);
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		stopTest();
	}

	private int dp(int v) {
		return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
	}

	private static final int BLUE = 0xFF9CC5B5;
	private static final int ON_ACCENT = 0xFF10201B;
	private static final int CARD = 0xFF1B1F23;
	private static final int CARD2 = 0xFF22272C;
	private static final int ACCENT_BG = 0xFF243630;
	private static final int TEXT = 0xFFD8DDE2;
	private static final int DIM = 0xFF8B949C;
	private static final int ROSE = 0xFFD49A9A;
	private static final int ROSE_BG = 0xFF3B2A2B;
	private static final int SAND = 0xFFD9C7A0;
	private static final int SKY = 0xFF9DB7D5;
	private static final int SKY_BG = 0xFF26313F;
	private static final int SAND_BG = 0xFF3A3426;

	private GradientDrawable pill(int color, int radiusDp) {
		GradientDrawable g = new GradientDrawable();
		g.setCornerRadius(dp(radiusDp));
		g.setColor(color);
		return g;
	}

	/** Nút bo tròn chiếm đều bề rộng hàng (weight 1). */
	private TextView button(String text, int color, int textColor, View.OnClickListener l) {
		TextView t = new TextView(this);
		t.setText(text);
		t.setGravity(Gravity.CENTER);
		t.setTextSize(13);
		t.setTextColor(textColor);
		t.setPadding(dp(6), dp(9), dp(6), dp(9));
		t.setBackground(pill(color, 18));
		t.setSingleLine(true);
		t.setOnClickListener(l);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
		lp.setMargins(dp(3), dp(3), dp(3), dp(3));
		t.setLayoutParams(lp);
		return t;
	}

	private TextView button(String text, View.OnClickListener l) {
		return button(text, CARD2, TEXT, l);
	}

	private LinearLayout row() {
		LinearLayout l = new LinearLayout(this);
		l.setOrientation(LinearLayout.HORIZONTAL);
		return l;
	}

	private static int badgeColor(int type) {
		return type == NetConfig.HTTP ? SKY_BG : type == NetConfig.SOCKS4 ? ROSE_BG : ACCENT_BG;
	}

	private static int badgeText(int type) {
		return type == NetConfig.HTTP ? SKY : type == NetConfig.SOCKS4 ? ROSE : BLUE;
	}

	private void buildUi() {
		LinearLayout root = new LinearLayout(this);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(14), dp(10), dp(14), dp(10));
		root.setBackgroundColor(0xFF14171A);

		LinearLayout head = row();
		head.setGravity(Gravity.CENTER_VERTICAL);
		TextView back = new TextView(this);
		back.setText("←");
		back.setTextSize(20);
		back.setTextColor(TEXT);
		back.setPadding(dp(4), dp(4), dp(14), dp(4));
		back.setOnClickListener(v -> finish());
		TextView ttl = new TextView(this);
		ttl.setText("Quản lý proxy");
		ttl.setTextSize(18);
		ttl.setTypeface(null, android.graphics.Typeface.BOLD);
		ttl.setTextColor(TEXT);
		head.addView(back);
		head.addView(ttl);
		head.setPadding(0, 0, 0, dp(8));
		root.addView(head);

		LinearLayout r1 = row();
		chips = new TextView[FILTERS.length];
		for (int i = 0; i < FILTERS.length; i++) {
			final int f = i;
			chips[i] = button(FILTERS[i], v -> {
				filter = f;
				applyFilter();
			});
			r1.addView(chips[i]);
		}
		root.addView(r1);

		LinearLayout r2 = row();
		r2.addView(button("Thêm", BLUE, ON_ACCENT, v -> showEdit(null)));
		r2.addView(button("Nhập", ACCENT_BG, BLUE, v -> showImport()));
		r2.addView(button("Kiểm tra", ACCENT_BG, BLUE, v -> startTest()));
		r2.addView(button("Dừng", v -> stopTest()));
		modeBtn = button("Kiểu: " + MODES[0], v -> {
			mode = (mode + 1) % MODES.length;
			modeBtn.setText("Kiểu: " + MODES[mode]);
		});
		r2.addView(modeBtn);
		root.addView(r2);

		LinearLayout r3 = row();
		r3.addView(button("Chọn tất cả", v -> {
			for (NetConfig c : shown) {
				sel.add(c.serialize());
			}
			refresh();
		}));
		r3.addView(button("Bỏ chọn", v -> {
			sel.clear();
			refresh();
		}));
		root.addView(r3);

		LinearLayout r4 = row();
		r4.addView(button("Xóa đã chọn", ROSE_BG, ROSE, v -> deleteSelected()));
		r4.addView(button("Xóa chết", ROSE_BG, ROSE, v -> deleteDead()));
		r4.addView(button("Xóa đang lọc", ROSE_BG, ROSE, v -> deleteShown()));
		root.addView(r4);

		status = new TextView(this);
		status.setTextSize(13);
		status.setTextColor(DIM);
		status.setPadding(dp(4), dp(6), 0, dp(6));
		root.addView(status);

		ListView lv = new ListView(this);
		lv.setDividerHeight(0);
		lv.setSelector(android.R.color.transparent);
		adapter = new BaseAdapter() {
			@Override
			public int getCount() {
				return shown.size();
			}

			@Override
			public Object getItem(int i) {
				return shown.get(i);
			}

			@Override
			public long getItemId(int i) {
				return i;
			}

			@Override
			public View getView(int i, View convert, ViewGroup parent) {
				LinearLayout l;
				CheckBox cb;
				TextView badge;
				TextView label;
				TextView st;
				if (convert == null) {
					l = new LinearLayout(ProxyManagerActivity.this);
					l.setGravity(Gravity.CENTER_VERTICAL);
					l.setPadding(dp(8), dp(8), dp(10), dp(8));
					cb = new CheckBox(ProxyManagerActivity.this);
					cb.setFocusable(false);
					cb.setClickable(false);
					androidx.core.widget.CompoundButtonCompat.setButtonTintList(cb,
							android.content.res.ColorStateList.valueOf(BLUE));
					badge = new TextView(ProxyManagerActivity.this);
					badge.setTextSize(11);
					badge.setGravity(Gravity.CENTER);
					badge.setPadding(dp(6), dp(2), dp(6), dp(2));
					label = new TextView(ProxyManagerActivity.this);
					label.setSingleLine(true);
					label.setTextSize(15);
					label.setTextColor(TEXT);
					label.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
					st = new TextView(ProxyManagerActivity.this);
					st.setTextSize(13);
					st.setPadding(dp(8), 0, 0, 0);
					l.addView(cb);
					l.addView(badge);
					LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
					llp.leftMargin = dp(8);
					l.addView(label, llp);
					l.addView(st);
					TextView ed = new TextView(ProxyManagerActivity.this);
					ed.setText("Sửa");
					ed.setTextSize(13);
					ed.setTextColor(SKY);
					ed.setPadding(dp(10), dp(8), dp(6), dp(8));
					TextView rm = new TextView(ProxyManagerActivity.this);
					rm.setText("Xóa");
					rm.setTextSize(13);
					rm.setTextColor(ROSE);
					rm.setPadding(dp(6), dp(8), dp(4), dp(8));
					l.addView(ed);
					l.addView(rm);
				} else {
					l = (LinearLayout) convert;
					cb = (CheckBox) l.getChildAt(0);
					badge = (TextView) l.getChildAt(1);
					label = (TextView) l.getChildAt(2);
					st = (TextView) l.getChildAt(3);
				}
				final NetConfig c = shown.get(i);
				String k = c.serialize();
				boolean on = sel.contains(k);
				l.getChildAt(4).setOnClickListener(v -> showEdit(c));
				l.getChildAt(5).setOnClickListener(v -> deleteOne(c));
				cb.setChecked(on);
				l.setBackground(pill(on ? ACCENT_BG : 0x00000000, 10));
				badge.setText(NetConfig.scheme(c.type).toUpperCase());
				badge.setBackground(pill(badgeColor(c.type), 8));
				badge.setTextColor(badgeText(c.type));
				label.setText(c.host + ":" + c.port + (c.user != null && !c.user.isEmpty() ? "  (" + c.user + ")" : ""));
				Result r = res.get(k);
				if (r == null) {
					st.setText("");
				} else if (r.ms >= 0) {
					st.setText("✓ " + r.ms + " ms");
					st.setTextColor(r.ms < 600 ? BLUE : SAND);
				} else {
					st.setText("✗ chết");
					st.setTextColor(ROSE);
				}
				return l;
			}
		};
		lv.setAdapter(adapter);
		lv.setOnItemClickListener((p, v, pos, id) -> {
			String k = shown.get(pos).serialize();
			if (!sel.remove(k)) {
				sel.add(k);
			}
			refresh();
		});
		lv.setBackground(pill(CARD, 18));
		lv.setPadding(dp(4), dp(6), dp(4), dp(6));
		root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		setContentView(root);
	}

	private void reload() {
		new Thread(() -> {
			final List<NetConfig> l = ProxyStore.list(sp);
			ui.post(() -> {
				all.clear();
				all.addAll(l);
				applyFilter();
			});
		}, "che779-proxy-load").start();
	}

	private void applyFilter() {
		shown.clear();
		int[] cnt = new int[4];
		for (NetConfig c : all) {
			int idx = c.type == NetConfig.HTTP ? 1 : c.type == NetConfig.SOCKS4 ? 2 : 3;
			cnt[0]++;
			cnt[idx]++;
			if (filter == 0 || filter == idx) {
				shown.add(c);
			}
		}
		for (int i = 0; i < chips.length; i++) {
			chips[i].setText(FILTERS[i] + " (" + cnt[i] + ")");
			chips[i].setBackground(pill(i == filter ? ACCENT_BG : CARD2, 18));
			chips[i].setTextColor(i == filter ? BLUE : DIM);
		}
		refresh();
	}

	private void refresh() {
		int alive = 0;
		int dead = 0;
		for (NetConfig c : all) {
			Result r = res.get(c.serialize());
			if (r != null) {
				if (r.ms >= 0) {
					alive++;
				} else {
					dead++;
				}
			}
		}
		status.setText("Hiện " + shown.size() + " / " + all.size() + " · chọn " + sel.size()
				+ " · sống " + alive + " · chết " + dead);
		adapter.notifyDataSetChanged();
	}

	private void refreshSoon() {
		if (refreshQueued) {
			return;
		}
		refreshQueued = true;
		ui.postDelayed(() -> {
			refreshQueued = false;
			refresh();
		}, 300);
	}

	// ---- kiểm tra hàng loạt

	private void startTest() {
		if (testing) {
			Toast.makeText(this, "Đang kiểm tra", Toast.LENGTH_SHORT).show();
			return;
		}
		final ArrayList<NetConfig> targets = new ArrayList<>();
		for (NetConfig c : shown) {
			if (sel.isEmpty() || sel.contains(c.serialize())) {
				targets.add(c);
			}
		}
		if (targets.isEmpty()) {
			Toast.makeText(this, "Không có proxy để kiểm tra", Toast.LENGTH_SHORT).show();
			return;
		}
		testing = true;
		final int total = targets.size();
		final AtomicInteger done = new AtomicInteger();
		final int testMode = mode;
		final ExecutorService ex = Executors.newFixedThreadPool(THREADS);
		pool = ex;
		Toast.makeText(this, "Kiểm tra " + total + " proxy…", Toast.LENGTH_SHORT).show();
		for (final NetConfig c : targets) {
			ex.execute(() -> {
				if (!testing) {
					return;
				}
				final int[] types = typesToTry(c, testMode);
				int ms = -1;
				int okType = c.type;
				for (int t : types) {
					if (!testing) {
						return;
					}
					ms = ProxyTester.test(c, t, TIMEOUT_MS);
					if (ms >= 0) {
						okType = t;
						break;
					}
				}
				final int fms = ms;
				final int ft = okType;
				ui.post(() -> {
					String old = c.serialize();
					if (fms >= 0 && testMode == 0 && ft != c.type) {
						c.type = ft; // tự nhận ra loại đúng
						String nk = c.serialize();
						if (sel.remove(old)) {
							sel.add(nk);
						}
						res.remove(old);
					}
					Result r = new Result();
					r.ms = fms;
					res.put(c.serialize(), r);
					if (done.incrementAndGet() >= total) {
						finishTest(total);
					} else {
						refreshSoon();
					}
				});
			});
		}
	}

	private static int[] typesToTry(NetConfig c, int testMode) {
		if (testMode == 1) {
			return new int[]{NetConfig.HTTP};
		} else if (testMode == 2) {
			return new int[]{NetConfig.SOCKS4};
		} else if (testMode == 3) {
			return new int[]{NetConfig.SOCKS5};
		}
		int[] order = {NetConfig.HTTP, NetConfig.SOCKS5, NetConfig.SOCKS4};
		int[] out = new int[3];
		out[0] = c.type;
		int n = 1;
		for (int t : order) {
			if (t != c.type) {
				out[n++] = t;
			}
		}
		return out;
	}

	private void finishTest(int total) {
		testing = false;
		ExecutorService ex = pool;
		if (ex != null) {
			ex.shutdown();
		}
		saveAll();
		applyFilter();
		Toast.makeText(this, "Kiểm tra xong " + total + " proxy", Toast.LENGTH_SHORT).show();
	}

	private void stopTest() {
		testing = false;
		ExecutorService ex = pool;
		if (ex != null) {
			ex.shutdownNow();
			pool = null;
		}
		if (adapter != null) {
			saveAll();
			applyFilter();
		}
	}

	/** Ghi lại cả danh sách (bỏ trùng sau khi loại proxy được nhận ra khác loại). */
	private void saveAll() {
		HashSet<String> seen = new HashSet<>();
		ArrayList<NetConfig> keep = new ArrayList<>();
		for (NetConfig c : all) {
			if (seen.add(c.serialize())) {
				keep.add(c);
			}
		}
		all.clear();
		all.addAll(keep);
		ProxyStore.saveList(sp, all);
	}

	// ---- xóa hàng loạt

	private void deleteSelected() {
		confirmDelete("đã chọn", k -> sel.contains(k));
	}

	private void deleteDead() {
		confirmDelete("chết (theo kết quả kiểm tra)", k -> {
			Result r = res.get(k);
			return r != null && r.ms < 0;
		});
	}

	private void deleteShown() {
		final Set<String> keys = new HashSet<>();
		for (NetConfig c : shown) {
			keys.add(c.serialize());
		}
		confirmDelete("đang hiện theo bộ lọc", keys::contains);
	}

	private void confirmDelete(final String what, final java.util.function.Predicate<String> match) {
		int n = 0;
		for (NetConfig c : all) {
			if (match.test(c.serialize())) {
				n++;
			}
		}
		if (n == 0) {
			Toast.makeText(this, "Không có proxy " + what, Toast.LENGTH_SHORT).show();
			return;
		}
		final int count = n;
		new AlertDialog.Builder(this)
				.setTitle("Xóa " + count + " proxy?")
				.setMessage("Xóa các proxy " + what + ". Không hoàn tác được.")
				.setPositiveButton("Xóa", (d, w) -> {
					ArrayList<NetConfig> keep = new ArrayList<>();
					for (NetConfig c : all) {
						String k = c.serialize();
						if (match.test(k)) {
							sel.remove(k);
							res.remove(k);
						} else {
							keep.add(c);
						}
					}
					all.clear();
					all.addAll(keep);
					persist();
					applyFilter();
					Toast.makeText(this, "Đã xóa " + count + " proxy", Toast.LENGTH_SHORT).show();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	// ---- thêm, sửa, xóa từng proxy

	private EditText field(LinearLayout box, String hint, String value, int inputType) {
		EditText e = new EditText(this);
		e.setHint(hint);
		e.setText(value == null ? "" : value);
		e.setSingleLine(true);
		e.setInputType(inputType);
		box.addView(e);
		return e;
	}

	/** {@code old} null là thêm mới, khác null là sửa chính mục đó. */
	private void showEdit(final NetConfig old) {
		LinearLayout box = new LinearLayout(this);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding(dp(20), dp(8), dp(20), 0);
		final EditText host = field(box, "Máy chủ (host hoặc IP)", old == null ? "" : old.host,
				InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
		final EditText port = field(box, "Cổng", old == null ? "" : String.valueOf(old.port), InputType.TYPE_CLASS_NUMBER);
		final EditText user = field(box, "Tài khoản (nếu có)", old == null ? "" : old.user, InputType.TYPE_CLASS_TEXT);
		final EditText pass = field(box, "Mật khẩu (nếu có)", old == null ? "" : old.pass, InputType.TYPE_CLASS_TEXT);
		final Spinner type = new Spinner(this);
		final String[] names = {"HTTP", "SOCKS4", "SOCKS5"};
		type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
		int cur = old == null || old.type == NetConfig.HTTP ? 0 : old.type == NetConfig.SOCKS4 ? 1 : 2;
		type.setSelection(cur);
		box.addView(type);
		final AlertDialog dlg = new AlertDialog.Builder(this)
				.setTitle(old == null ? "Thêm proxy" : "Sửa proxy")
				.setView(box)
				.setPositiveButton("Lưu", null)
				.setNegativeButton(android.R.string.cancel, null)
				.create();
		dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
			String h = host.getText().toString().trim();
			int p;
			try {
				p = Integer.parseInt(port.getText().toString().trim());
			} catch (NumberFormatException e) {
				p = -1;
			}
			if (h.isEmpty() || p < 1 || p > 65535) {
				Toast.makeText(this, "Cần máy chủ và cổng từ 1 đến 65535", Toast.LENGTH_SHORT).show();
				return;
			}
			int sel0 = type.getSelectedItemPosition();
			NetConfig c = new NetConfig();
			c.type = sel0 == 0 ? NetConfig.HTTP : sel0 == 1 ? NetConfig.SOCKS4 : NetConfig.SOCKS5;
			c.host = h;
			c.port = p;
			c.user = user.getText().toString().trim();
			c.pass = pass.getText().toString();
			String ck = c.serialize();
			for (NetConfig o : all) {
				if (o != old && o.serialize().equals(ck)) {
					Toast.makeText(this, "Proxy này đã có trong danh sách", Toast.LENGTH_SHORT).show();
					return;
				}
			}
			if (old == null) {
				all.add(c);
			} else {
				int idx = all.indexOf(old);
				sel.remove(old.serialize());
				res.remove(old.serialize());
				if (idx >= 0) {
					all.set(idx, c);
				} else {
					all.add(c);
				}
			}
			persist();
			applyFilter();
			dlg.dismiss();
		}));
		dlg.show();
	}

	private void deleteOne(final NetConfig c) {
		new AlertDialog.Builder(this)
				.setTitle("Xóa proxy này?")
				.setMessage(c.host + ":" + c.port)
				.setPositiveButton("Xóa", (d, w) -> {
					all.remove(c);
					sel.remove(c.serialize());
					res.remove(c.serialize());
					persist();
					applyFilter();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	/** Ghi danh sách ra bộ nhớ ở luồng nền, không chặn giao diện. */
	private void persist() {
		final ArrayList<NetConfig> copy = new ArrayList<>(all);
		new Thread(() -> ProxyStore.saveList(sp, copy), "che779-proxy-save").start();
	}

	// ---- nhập

	private void showImport() {
		LinearLayout box = new LinearLayout(this);
		box.setOrientation(LinearLayout.VERTICAL);
		box.setPadding(dp(16), dp(8), dp(16), 0);
		TextView hint = new TextView(this);
		hint.setText(ProxyStore.FORMAT_HELP);
		hint.setTextSize(12);
		importText = new EditText(this);
		importText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		importText.setMinLines(5);
		importText.setGravity(Gravity.TOP);
		importText.setHint("Dán danh sách proxy ở đây, hoặc bấm \"Chọn file\"");
		TextView lbl = new TextView(this);
		lbl.setText("Loại cho mọi dòng nhập (Tự động = giữ loại trong dòng, kiểm tra sau):");
		final Spinner type = new Spinner(this);
		type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, MODES));
		box.addView(importText);
		box.addView(lbl);
		box.addView(type);
		box.addView(hint);
		android.widget.ScrollView sv = new android.widget.ScrollView(this);
		sv.addView(box);
		new AlertDialog.Builder(this)
				.setTitle("Nhập proxy")
				.setView(sv)
				.setPositiveButton("Nhập", (d, w) -> doImport(importText.getText().toString(), type.getSelectedItemPosition()))
				.setNeutralButton("Chọn file", (d, w) -> {
					try {
						Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
						i.addCategory(Intent.CATEGORY_OPENABLE);
						i.setType("*/*");
						startActivityForResult(i, REQ_FILE);
						pendingType = type.getSelectedItemPosition();
					} catch (Exception e) {
						Toast.makeText(this, "Không mở được trình chọn file, hãy dán văn bản", Toast.LENGTH_LONG).show();
					}
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private int pendingType;

	@Override
	protected void onActivityResult(int req, int result, Intent data) {
		super.onActivityResult(req, result, data);
		if (req != REQ_FILE || result != RESULT_OK || data == null || data.getData() == null) {
			return;
		}
		final Uri uri = data.getData();
		final int t = pendingType;
		new Thread(() -> {
			String text = null;
			try (InputStream in = getContentResolver().openInputStream(uri)) {
				ByteArrayOutputStream bo = new ByteArrayOutputStream();
				byte[] buf = new byte[65536];
				int n;
				while (in != null && (n = in.read(buf)) > 0) {
					bo.write(buf, 0, n);
				}
				text = bo.toString("UTF-8");
			} catch (Exception ignored) {
			}
			final String fin = text;
			ui.post(() -> {
				if (fin == null) {
					Toast.makeText(this, "Không đọc được file", Toast.LENGTH_LONG).show();
				} else {
					doImport(fin, t);
				}
			});
		}, "che779-proxy-file").start();
	}

	private void doImport(final String text, final int typeMode) {
		Toast.makeText(this, "Đang nhập…", Toast.LENGTH_SHORT).show();
		new Thread(() -> {
			ProxyStore.Parsed p = ProxyStore.parseImport(text);
			if (typeMode > 0) {
				int t = typeMode == 1 ? NetConfig.HTTP : typeMode == 2 ? NetConfig.SOCKS4 : NetConfig.SOCKS5;
				for (NetConfig c : p.ok) {
					c.type = t;
				}
			}
			final int added = ProxyStore.addAll(sp, p.ok);
			final int dup = p.ok.size() - added;
			final int bad = p.bad;
			final List<NetConfig> l = ProxyStore.list(sp);
			ui.post(() -> {
				all.clear();
				all.addAll(l);
				applyFilter();
				Toast.makeText(this, "Thêm " + added + ", trùng " + dup + ", sai định dạng " + bad, Toast.LENGTH_LONG).show();
			});
		}, "che779-proxy-import").start();
	}
}
