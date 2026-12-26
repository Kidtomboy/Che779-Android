/*
 *  Che779 Emulator - proxy và chuyển hướng IP của các tab: nạp cài đặt, hộp thoại, nhập danh sách từ tệp.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.List;
import java.util.function.Consumer;

final class NetController {
	private static final int REQ_PROXY_FILE = 7791;

	private final MicroActivity a;
	private Consumer<String> fileCallback;

	NetController(MicroActivity activity) {
		a = activity;
	}

	/** Tiến trình game đọc cài đặt do tiến trình chính ghi (quản lý proxy ở Cài đặt). */
	@SuppressWarnings("deprecation")
	SharedPreferences prefs() {
		return a.getSharedPreferences(a.getPackageName() + "_preferences", Context.MODE_MULTI_PROCESS);
	}

	/** Áp proxy của tab {@code tabNo} và luật chuyển hướng IP vào phiên. */
	void load(Session s, int tabNo) {
		SharedPreferences sp = prefs();
		ProxyStore.applyTo(sp, tabNo, s);
		s.net.redirects = sp.getString("che779_redirects", "");
	}

	/** Proxy: form đơn ở chế độ danh sách; bảng theo tab ở chế độ lưới và trong cửa sổ nổi. */
	void showProxyDialog() {
		if (DialogGate.busy()) {
			return; // đang có hộp thoại: bỏ qua lần bấm dồn
		}
		final Session cur = Session.active();
		if (cur == null) {
			return;
		}
		if (a.isGridMode() || a.isFloating()) {
			ProxyUi.showTable(host());
		} else {
			ProxyUi.showForm(host(), cur, null);
		}
	}

	void editRedirects() {
		if (DialogGate.busy()) {
			return;
		}
		final EditText input = new EditText(a);
		input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
		input.setMinLines(5);
		input.setGravity(android.view.Gravity.TOP);
		input.setHint("Mỗi dòng một luật: ip_cu[:port]=ip_moi[:port]\nVí dụ: game.example.com:19129=10.0.0.5:19129");
		input.setText(prefs().getString("che779_redirects", ""));
		a.showBuilder(new DialogGate.Builder(a.dialogContext())
				.setTitle("Chuyển hướng IP")
				.setView(input)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					String text = input.getText().toString();
					prefs().edit().putString("che779_redirects", text).apply();
					for (Session t : a.sessions()) {
						t.net.redirects = text;
					}
				})
				.setNegativeButton(android.R.string.cancel, null));
	}

	/** Trả true nếu kết quả này là của việc chọn tệp proxy và đã được xử lý ở đây. */
	boolean onActivityResult(int requestCode, int resultCode, Intent data) {
		if (requestCode != REQ_PROXY_FILE) {
			return false;
		}
		final Consumer<String> cb = fileCallback;
		fileCallback = null;
		if (resultCode == android.app.Activity.RESULT_OK && data != null && data.getData() != null && cb != null) {
			final android.net.Uri uri = data.getData();
			new Thread(() -> {
				String text = null;
				try (java.io.InputStream in = a.getContentResolver().openInputStream(uri)) {
					java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
					byte[] buf = new byte[8192];
					int n;
					while (in != null && (n = in.read(buf)) > 0 && bo.size() < (2 << 20)) {
						bo.write(buf, 0, n);
					}
					text = bo.toString("UTF-8");
				} catch (Exception e) {
					e.printStackTrace();
				}
				final String t = text;
				a.runOnUiThread(() -> {
					if (t == null) {
						Toast.makeText(a, "Không đọc được file", Toast.LENGTH_SHORT).show();
					} else {
						cb.accept(t);
					}
				});
			}, "proxy-import").start();
		}
		return true;
	}

	private ProxyUi.Host host() {
		return new ProxyUi.Host() {
			@Override
			public Context ctx() {
				return a.dialogContext();
			}

			@Override
			public AlertDialog show(AlertDialog.Builder b) {
				return a.presentDialog(b);
			}

			@Override
			public void pickFile(Consumer<String> onText) {
				fileCallback = onText;
				try {
					Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
					i.addCategory(Intent.CATEGORY_OPENABLE);
					i.setType("*/*");
					i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/*", "application/json", "text/csv",
							"application/csv", "application/octet-stream"});
					a.startActivityForResult(i, REQ_PROXY_FILE);
				} catch (Exception e) {
					Toast.makeText(a, "Không mở được trình chọn file ở chế độ này, hãy dùng \"Dán văn bản\"",
							Toast.LENGTH_LONG).show();
				}
			}

			@Override
			public List<Session> tabs() {
				return a.sessions();
			}

			@Override
			public int slotOf(Session s) {
				return a.slotOfSession(s);
			}

			@Override
			public Session active() {
				return Session.active();
			}

			@Override
			public SharedPreferences prefs() {
				return NetController.this.prefs();
			}

			@Override
			public void toast(String msg) {
				Toast.makeText(a, msg, Toast.LENGTH_SHORT).show();
			}

			@Override
			public void redirect() {
				editRedirects();
			}
		};
	}
}
