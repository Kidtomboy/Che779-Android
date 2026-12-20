/*
 * Copyright 2015-2016 Nickolay Savchenko
 * Copyright 2017-2020 Nikita Shakarun
 * Copyright 2018-2022 Yury Kharchenko
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ru.playsoftware.j2meloader.applist;

import static ru.playsoftware.j2meloader.util.Constants.KEY_APP_URI;
import static ru.playsoftware.j2meloader.util.Constants.KEY_MIDLET_NAME;
import static ru.playsoftware.j2meloader.util.Constants.PREF_APP_SORT;
import static ru.playsoftware.j2meloader.util.Constants.PREF_LAST_PATH;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDiskIOException;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import io.reactivex.Observable;
import io.reactivex.ObservableOnSubscribe;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.Disposable;
import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.appsdb.AppRepository;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.config.ConfigActivity;
import ru.playsoftware.j2meloader.config.ProfilesActivity;
import ru.playsoftware.j2meloader.databinding.FragmentAppsListBinding;
import ru.playsoftware.j2meloader.filepicker.FilteredFilePickerFragment;
import ru.playsoftware.j2meloader.info.AboutDialogFragment;
import ru.playsoftware.j2meloader.info.HelpDialogFragment;
import ru.playsoftware.j2meloader.settings.SettingsActivity;
import ru.playsoftware.j2meloader.util.AppUtils;
import ru.playsoftware.j2meloader.util.Constants;
import ru.playsoftware.j2meloader.util.FileUtils;
import ru.playsoftware.j2meloader.util.LogUtils;
import ru.woesss.j2me.installer.InstallerDialog;

public class AppsListFragment extends Fragment {
	private static final String TAG = AppsListFragment.class.getSimpleName();
	private final AppsListAdapter adapter = new AppsListAdapter();
	private Uri appUri;
	private SharedPreferences preferences;
	private AppRepository appRepository;
	private Disposable searchViewDisposable;

	FragmentAppsListBinding binding;

	private final ActivityResultLauncher<String> openFileLauncher = registerForActivityResult(
			FileUtils.getFilePicker(),
			this::onPickFileResult);

	private final ActivityResultLauncher<String> backupOut = registerForActivityResult(
			new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
			uri -> {
				if (uri == null) {
					return;
				}
				final Context app = requireContext().getApplicationContext();
				new Thread(() -> {
					try {
						int n = LibraryBackup.export(app.getContentResolver(), uri, new File(Config.getDataDir()));
						toastFromWorker("Đã xuất " + n + " tệp dữ liệu");
					} catch (IOException e) {
						toastFromWorker("Không xuất được: " + e.getMessage());
					}
				}, "Che779-Export").start();
			});
	private final ActivityResultLauncher<String[]> backupIn = registerForActivityResult(
			new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
			uri -> {
				if (uri == null) {
					return;
				}
				final Context app = requireContext().getApplicationContext();
				new Thread(() -> {
					try {
						int n = LibraryBackup.importZip(app.getContentResolver(), uri, new File(Config.getDataDir()));
						toastFromWorker("Đã nhập " + n + " tệp dữ liệu");
					} catch (IOException e) {
						toastFromWorker("Không nhập được: " + e.getMessage());
					}
				}, "Che779-Import").start();
			});
	private final ActivityResultLauncher<String[]> zipLauncher = registerForActivityResult(
			new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
			this::onZipPicked);

	/** Reads a ZIP of games on a worker thread: only .jar/.jad/.kjx entries are taken, by file name only. */
	private void onZipPicked(Uri uri) {
		if (uri == null) {
			return;
		}
		final Context ctx = requireContext().getApplicationContext();
		final Activity activity = requireActivity();
		new Thread(() -> {
			final java.util.ArrayList<java.io.File> found = new java.util.ArrayList<>();
			String error = null;
			try {
				java.io.File dir = new java.io.File(ctx.getCacheDir(), "zipimport");
				deleteTree(dir);
				if (!dir.mkdirs()) {
					throw new java.io.IOException("Can't create " + dir);
				}
				try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(
						ctx.getContentResolver().openInputStream(uri))) {
					java.util.zip.ZipEntry e;
					byte[] buf = new byte[16384];
					while ((e = zin.getNextEntry()) != null) {
						if (e.isDirectory()) {
							continue;
						}
						String name = new java.io.File(e.getName()).getName();
						String low = name.toLowerCase(java.util.Locale.ROOT);
						if (!(low.endsWith(".jar") || low.endsWith(".jad") || low.endsWith(".kjx"))) {
							continue;
						}
						java.io.File out = new java.io.File(dir, name);
						long total = 0;
						try (java.io.FileOutputStream fo = new java.io.FileOutputStream(out)) {
							int n;
							while ((n = zin.read(buf)) > 0) {
								total += n;
								if (total > 300L * 1024 * 1024) {
									throw new java.io.IOException("File too large: " + name);
								}
								fo.write(buf, 0, n);
							}
						}
						found.add(out);
					}
				}
			} catch (Exception ex) {
				error = ex.getMessage();
			}
			final String err = error;
			activity.runOnUiThread(() -> {
				if (!isAdded()) {
					return;
				}
				if (err != null) {
					Toast.makeText(activity, getString(R.string.error) + ": " + err, Toast.LENGTH_LONG).show();
					return;
				}
				offerZipGames(found);
			});
		}, "Che779-ZipImport").start();
	}

	private static void deleteTree(java.io.File f) {
		java.io.File[] kids = f.listFiles();
		if (kids != null) {
			for (java.io.File k : kids) {
				deleteTree(k);
			}
		}
		f.delete();
	}

	/** Installs the game found in the ZIP; with several games the user picks one. */
	private void offerZipGames(java.util.List<java.io.File> found) {
		java.util.ArrayList<java.io.File> games = new java.util.ArrayList<>();
		for (String ext : new String[]{".jar", ".kjx", ".jad"}) {
			for (java.io.File f : found) {
				if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(ext)) {
					games.add(f);
				}
			}
			if (!games.isEmpty()) {
				break;
			}
		}
		if (games.isEmpty()) {
			Toast.makeText(requireActivity(), "Không thấy game (.jar, .jad, .kjx) trong file ZIP", Toast.LENGTH_LONG).show();
			return;
		}
		if (games.size() == 1) {
			installZipGame(games.get(0));
			return;
		}
		final String[] names = new String[games.size()];
		for (int i = 0; i < names.length; i++) {
			names[i] = games.get(i).getName();
		}
		new AlertDialog.Builder(requireActivity())
				.setTitle("Chọn game trong ZIP")
				.setItems(names, (d, which) -> installZipGame(games.get(which)))
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void installZipGame(java.io.File file) {
		InstallerDialog.newInstance(Uri.fromFile(file)).show(getParentFragmentManager(), "installer");
	}

	public static AppsListFragment newInstance(Uri data) {
		AppsListFragment fragment = new AppsListFragment();
		Bundle args = new Bundle();
		args.putParcelable(KEY_APP_URI, data);
		fragment.setArguments(args);
		return fragment;
	}

	@Override
	public void onCreate(@Nullable Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		Bundle args = requireArguments();
		appUri = args.getParcelable(KEY_APP_URI);
		args.remove(KEY_APP_URI);
		preferences = PreferenceManager.getDefaultSharedPreferences(requireActivity());
		AppListModel appListModel = new ViewModelProvider(requireActivity()).get(AppListModel.class);
		appRepository = appListModel.getAppRepository();
		appRepository.observeErrors(this, this::alertDbError);
		appRepository.observeApps(this, this::onDbUpdated);
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		binding = FragmentAppsListBinding.inflate(inflater, container, false);
		return binding.getRoot();
	}

	@Override
	public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		setHasOptionsMenu(false);
		androidx.appcompat.app.ActionBar bar =
				((androidx.appcompat.app.AppCompatActivity) requireActivity()).getSupportActionBar();
		if (bar != null) {
			bar.hide();
		}
		android.widget.ImageView wall = requireActivity().findViewById(R.id.main_background);
		if (wall != null && wall.getDrawable() != null) {
			binding.homeRoot.setBackgroundColor(androidx.core.graphics.ColorUtils.setAlphaComponent(
					getResources().getColor(R.color.tk_bg), 0xCC));
		}
		binding.homeGrid.setAdapter(adapter);
		binding.homeGrid.setEmptyView(binding.homeEmpty);
		binding.homeGrid.setOnItemClickListener((parent, v, position, id) -> {
			AppItem item = adapter.getItem(position);
			Config.startApp(requireActivity(), item.getTitle(), item.getPathExt(), false);
		});
		binding.homeGrid.setOnItemLongClickListener((parent, v, position, id) -> {
			showGameSheet(adapter.getItem(position), position);
			return true;
		});
		binding.btnSort.setOnClickListener(v -> showSortDialog());
		binding.btnAdd.setOnClickListener(v -> showAddSheet());
		binding.btnCloseAll.setOnClickListener(v -> closeAllSessions());
		binding.btnCrashDismiss.setOnClickListener(v -> {
			javax.microedition.shell.CrashNote.clear(requireContext().getApplicationContext());
			refreshCrash();
		});
		binding.btnCrashLog.setOnClickListener(v -> {
			try {
				LogUtils.writeLog();
				Toast.makeText(requireContext(), R.string.log_saved, Toast.LENGTH_SHORT).show();
			} catch (IOException e) {
				Toast.makeText(requireContext(), R.string.error, Toast.LENGTH_SHORT).show();
			}
		});
		binding.btnCrashRetry.setOnClickListener(v -> {
			javax.microedition.shell.CrashNote.Note n = javax.microedition.shell.CrashNote.read(requireContext().getApplicationContext());
			if (n != null) {
				javax.microedition.shell.CrashNote.clear(requireContext().getApplicationContext());
				Config.startApp(requireActivity(), n.name, n.appPath, false);
			}
		});
		binding.navLibrary.setOnClickListener(v -> showPage(PAGE_LIBRARY));
		binding.navSessions.setOnClickListener(v -> showPage(PAGE_SESSIONS));
		binding.navTools.setOnClickListener(v -> showPage(PAGE_TOOLS));
		binding.navMore.setOnClickListener(v -> showPage(PAGE_MORE));
		binding.shelfAll.setOnClickListener(v -> showPage(PAGE_SESSIONS));
		binding.segAll.setOnClickListener(v -> setSessionFilter(SEG_ALL));
		binding.segOnline.setOnClickListener(v -> setSessionFilter(SEG_ONLINE));
		binding.segOffline.setOnClickListener(v -> setSessionFilter(SEG_OFFLINE));
		morePage = new MorePage(requireActivity(), preferences, binding.moreBox,
				() -> new AboutDialogFragment().show(getChildFragmentManager(), "about"));
		buildTools();
		lastSig = null;
		showPage(page);
		updateSortChip();
		refreshTasks();
	}

	private static final int PAGE_LIBRARY = 0;
	private static final int PAGE_SESSIONS = 1;
	private static final int PAGE_TOOLS = 2;
	private static final int PAGE_MORE = 3;
	private MorePage morePage;
	private int sessionFilter = SEG_ALL;
	private static final int SEG_ALL = 0;
	private static final int SEG_ONLINE = 1;
	private static final int SEG_OFFLINE = 2;
	private int page = PAGE_LIBRARY;
	private String lastSig;

		private void showPage(int p) {
		page = p;
		if (binding == null) {
			return;
		}
		binding.pageLibrary.setVisibility(p == PAGE_LIBRARY ? View.VISIBLE : View.GONE);
		binding.pageSessions.setVisibility(p == PAGE_SESSIONS ? View.VISIBLE : View.GONE);
		binding.pageTools.setVisibility(p == PAGE_TOOLS ? View.VISIBLE : View.GONE);
		binding.pageMore.setVisibility(p == PAGE_MORE ? View.VISIBLE : View.GONE);
		styleNav(binding.navLibrary, p == PAGE_LIBRARY);
		styleNav(binding.navSessions, p == PAGE_SESSIONS);
		styleNav(binding.navTools, p == PAGE_TOOLS);
		styleNav(binding.navMore, p == PAGE_MORE);
		if (p == PAGE_MORE && morePage != null) {
			morePage.build();
		}
	}

		private void styleNav(TextView v, boolean on) {
		v.setBackgroundResource(on ? R.drawable.tk_dock_on : android.R.color.transparent);
		int col = getResources().getColor(on ? R.color.tk_accent : R.color.tk_dim);
		v.setTextColor(col);
		androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(v,
				android.content.res.ColorStateList.valueOf(col));
	}

		private void buildTools() {
		final Context ctx = requireContext();
		final FragmentActivity activity = requireActivity();
		binding.toolsBox.removeAllViews();
		View proxy = SessionRows.toolCard(ctx, R.drawable.tki_share, "Proxy",
				"Quản lý proxy, lọc HTTP, SOCKS4, SOCKS5, mỗi tab một đường mạng", null, 0,
				() -> startActivity(new Intent(activity, javax.microedition.shell.ProxyManagerActivity.class)));
		View profiles = SessionRows.toolCard(ctx, R.drawable.tki_save, "Hồ sơ cấu hình",
				"Cấu hình đã lưu, dùng lại cho game khác", null, 0,
				() -> startActivity(new Intent(activity, ProfilesActivity.class)));
		View zip = SessionRows.toolCard(ctx, R.drawable.tki_download, "Nhập từ ZIP",
				"Thêm nhiều game một lần từ file ZIP", null, 0,
				() -> zipLauncher.launch(new String[]{"application/zip", "application/x-zip-compressed",
						"application/octet-stream"}));
		View guide = SessionRows.toolCard(ctx, R.drawable.tki_info, "Hướng dẫn",
				"Cách dùng nhiều tab, phím và cửa sổ nổi", null, 0,
				() -> startActivity(new Intent(activity, ru.playsoftware.j2meloader.GuideActivity.class)));
		binding.toolsBox.addView(SessionRows.pair(ctx, proxy, profiles));
		binding.toolsBox.addView(SessionRows.pair(ctx, zip, guide));
		View macro = SessionRows.toolCard(ctx, R.drawable.tki_info, "Macro",
				"Ghi và phát lại phím, cảm ứng", "game online: cảnh báo", R.color.tk_sand,
				() -> startActivity(new Intent(activity, javax.microedition.shell.MacroLibraryActivity.class)));
		View speed = SessionRows.toolCard(ctx, R.drawable.tki_info, "Tốc độ giả lập",
				"Nhanh hoặc chậm hơn cho game", "offline", R.color.tk_sky,
				() -> toolHint("Tốc độ giả lập", "Mở trong game: thanh công cụ nổi, nút Tốc độ. Chỉ có tác dụng với game đã cài bằng bản có hỗ trợ; game cũ cần Cài lại."));
		View mem = SessionRows.toolCard(ctx, R.drawable.tki_info, "Sửa bộ nhớ",
				"Tìm và đổi giá trị đang chạy", "chỉ offline", R.color.tk_rose,
				() -> toolHint("Sửa bộ nhớ", "Mở trong game: thanh công cụ nổi, nút Bộ nhớ. Nhập giá trị, quay lại game cho nó đổi, rồi lọc tiếp bằng giá trị mới. Không dùng cho game online."));
		View keys = SessionRows.toolCard(ctx, R.drawable.tki_info, "Đồng bộ phím",
				"Dùng chung bố trí phím giữa các tab", null, 0,
				() -> toolHint("Đồng bộ phím", "Mở trong game: Menu, Đồng bộ phím, chọn các tab muốn dùng chung bố trí phím."));
		View backup = SessionRows.toolCard(ctx, R.drawable.tki_save, "Sao lưu dữ liệu",
				"Xuất hoặc nhập dữ liệu lưu của cả thư viện", "tự động", R.color.tk_accent,
				this::showBackupChoice);
		binding.toolsBox.addView(SessionRows.pair(ctx, backup, macro));
		binding.toolsBox.addView(SessionRows.pair(ctx, speed, mem));
		binding.toolsBox.addView(SessionRows.pair(ctx, keys, null));
		binding.toolsBox.addView(SessionRows.sectionLabel(ctx, "NHẬT KÝ"));
		LinearLayout g = SessionRows.group(ctx);
		SessionRows.settingRow(ctx, g, R.drawable.tki_download, "Lưu nhật ký lỗi", "Ghi nhật ký ra file để gửi khi báo lỗi",
				null, () -> {
					try {
						LogUtils.writeLog();
						Toast.makeText(activity, R.string.log_saved, Toast.LENGTH_SHORT).show();
					} catch (IOException e) {
						Toast.makeText(activity, R.string.error, Toast.LENGTH_SHORT).show();
					}
				});
		SessionRows.settingRow(ctx, g, R.drawable.tki_info, "Giới thiệu", "Phiên bản và thông tin ứng dụng", null,
				() -> new AboutDialogFragment().show(getChildFragmentManager(), "about"));
		binding.toolsBox.addView(g);
		binding.toolsBox.addView(SessionRows.sectionLabel(ctx, "KHI CÓ SỰ CỐ"));
		LinearLayout h = SessionRows.group(ctx);
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Game thoát ngoài ý muốn",
				"Mở lại game từ Thư viện, hoặc lưu nhật ký để gửi khi báo lỗi", "Nhật ký", () -> {
					try {
						LogUtils.writeLog();
						Toast.makeText(activity, R.string.log_saved, Toast.LENGTH_SHORT).show();
					} catch (IOException e) {
						Toast.makeText(activity, R.string.error, Toast.LENGTH_SHORT).show();
					}
				});
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Game không phản hồi",
				"Trong game: Menu, Tab, Khởi động lại tab. Hoặc đóng phiên ở trang Phiên", "Phiên",
				() -> showPage(PAGE_SESSIONS));
		SessionRows.settingRow(ctx, h, R.drawable.tki_share, "Mất kết nối mạng",
				"Kiểm tra mạng, hoặc đổi sang proxy khác", "Proxy", () -> startActivity(
						new Intent(activity, javax.microedition.shell.ProxyManagerActivity.class)));
		SessionRows.settingRow(ctx, h, R.drawable.tki_info, "Bộ nhớ còn thấp",
				"Đóng bớt phiên không dùng để hệ thống không tắt game", "Phiên",
				() -> showPage(PAGE_SESSIONS));
		SessionRows.settingRow(ctx, h, R.drawable.tki_download, "Không đọc được game",
				"Chọn lại file .jar hoặc .jad, hoặc nhập từ ZIP", "Chọn file", this::showAddSheet);
		binding.toolsBox.addView(h);
	}

	private void showBackupChoice() {
		new AlertDialog.Builder(requireActivity()).setTitle("Sao lưu cả thư viện")
				.setMessage("Dữ liệu lưu của mọi game được tự chụp khi đóng tab. Bạn cũng có thể xuất ra một tệp zip, hoặc nhập lại từ tệp đó. Nên đóng hết phiên trước khi nhập.")
				.setPositiveButton("Xuất ra tệp", (d, w) -> backupOut.launch("che779-du-lieu.zip"))
				.setNegativeButton("Nhập từ tệp", (d, w) -> backupIn.launch(new String[]{"application/zip",
						"application/x-zip-compressed", "application/octet-stream"}))
				.setNeutralButton("Đóng", null).show();
	}

	/** Dòng đo RAM và CPU của các tiến trình game kèm cảnh báo thiếu bộ nhớ, chỉ hiện khi có phiên đang chạy. */
	private void updateMeter(Context ctx, int sessions) {
		android.widget.TextView m = binding.sessionMeter;
		if (sessions == 0) {
			m.setVisibility(View.GONE);
			return;
		}
		javax.microedition.shell.ResourceMeter.Reading r = javax.microedition.shell.ResourceMeter.read(ctx);
		if (r.procs.isEmpty()) {
			m.setVisibility(View.GONE);
			return;
		}
		StringBuilder sb = new StringBuilder();
		boolean iso = r.procs.size() > 1;
		sb.append("RAM game ").append(javax.microedition.shell.ResourceMeter.mb(r.gameKb()))
				.append(" · CPU ").append(r.gameCpu()).append("%")
				.append(" · máy còn ").append(javax.microedition.shell.ResourceMeter.mb(r.availKb));
		if (iso) {
			for (javax.microedition.shell.ResourceMeter.Proc p : r.procs) {
				sb.append("\n").append(p.name).append(": ").append(javax.microedition.shell.ResourceMeter.mb(p.pssKb))
						.append(" · ").append(p.cpuPercent).append("%");
			}
		} else {
			sb.append("\nCác tab dùng chung một tiến trình nên đây là số của cả nhóm.");
		}
		boolean warn = r.warn();
		if (warn) {
			sb.append("\nMáy sắp thiếu bộ nhớ: đóng bớt tab để hệ thống không tắt game.");
		}
		m.setText(sb);
		m.setTextColor(ctx.getResources().getColor(warn ? R.color.tk_rose : R.color.tk_dim));
		m.setVisibility(View.VISIBLE);
	}

	private void toolHint(String title, String msg) {
		new AlertDialog.Builder(requireActivity()).setTitle(title).setMessage(msg)
				.setPositiveButton(android.R.string.ok, null).show();
	}

	private void setSessionFilter(int f) {
		sessionFilter = f;
		lastSig = null;
		refreshTasks();
	}

	private void styleSeg(TextView v, boolean on) {
		v.setBackgroundResource(on ? R.drawable.tk_dock_on : android.R.color.transparent);
		v.setTextColor(getResources().getColor(on ? R.color.tk_accent : R.color.tk_dim));
	}

	private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
	private final Runnable tasksTick = new Runnable() {
		@Override
		public void run() {
			refreshTasks();
			uiHandler.postDelayed(this, 2000);
		}
	};

	@Override
	public void onResume() {
		super.onResume();
		uiHandler.removeCallbacks(tasksTick);
		uiHandler.post(tasksTick);
		javax.microedition.shell.Breadcrumbs.note(requireContext(), "Menu hiện lên");
		showExitReasons();
	}

	private boolean exitReasonsShown;

	/** Nếu tiến trình game hay app vừa bị tắt bất thường, cho biết hệ thống nói lý do gì. */
	private void showExitReasons() {
		if (exitReasonsShown || getContext() == null) {
			return;
		}
		exitReasonsShown = true;
		final String msg = javax.microedition.shell.ExitReasons.pending(requireContext().getApplicationContext());
		if (msg == null) {
			return;
		}
		new AlertDialog.Builder(requireActivity())
				.setTitle("Lần trước có tiến trình bị tắt")
				.setMessage(msg + "\nNếu lỗi lặp lại, hãy sao chép nội dung này và báo trên trang GitHub của Che779.")
				.setPositiveButton(android.R.string.ok, null)
				.setNeutralButton("Sao chép", (d, w) -> {
					android.content.ClipboardManager cm = (android.content.ClipboardManager)
							requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
					if (cm != null) {
						cm.setPrimaryClip(android.content.ClipData.newPlainText("exit", msg));
					}
				})
				.show();
	}

	@Override
	public void onPause() {
		uiHandler.removeCallbacks(tasksTick);
		super.onPause();
	}

	private List<javax.microedition.shell.RunningTasks.Task> lastTasks = new java.util.ArrayList<>();

		private void refreshTasks() {
		if (binding == null || getContext() == null) {
			return;
		}
		final Context ctx = requireContext();
		lastTasks = javax.microedition.shell.RunningTasks.read(ctx.getApplicationContext());
		int n = lastTasks.size();
		updateMeter(ctx, n);
		int online = 0;
		java.util.Map<String, Integer> counts = new java.util.HashMap<>();
		for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			if (t.online) {
				online++;
			}
			String key = normPath(t.appPath);
			Integer old = counts.get(key);
			counts.put(key, old == null ? 1 : old + 1);
		}
		adapter.setSessionCounts(counts);
		binding.homeSubtitle.setText(adapter.getCount() + " game" + (n > 0 ? " · " + n + " phiên đang chạy" : ""));
		binding.sessionsSummary.setText("Mọi tab, mọi nơi cùng một danh sách");
		binding.segAll.setText("Tất cả " + n);
		binding.segOnline.setText("Online " + online);
		binding.segOffline.setText("Offline " + (n - online));
		styleSeg(binding.segAll, sessionFilter == SEG_ALL);
		styleSeg(binding.segOnline, sessionFilter == SEG_ONLINE);
		styleSeg(binding.segOffline, sessionFilter == SEG_OFFLINE);
		binding.sessionsEmpty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
		binding.btnCloseAll.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
		binding.shelfWrap.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
		refreshCrash();
		StringBuilder sig = new StringBuilder();
		sig.append(sessionFilter).append('#');
		for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			sig.append(t.slot).append(':').append(t.id).append('|').append(t.name).append('|').append(t.state).append('|').append(t.locked)
					.append('|').append(t.online).append('|').append(t.elapsedMs() / 60000).append(';');
		}
		String now = sig.toString();
		if (now.equals(lastSig)) {
			return;
		}
		lastSig = now;
		binding.shelfBox.removeAllViews();
		binding.sessionsBox.removeAllViews();
		int tabNo = 0;
		for (final javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			tabNo++;
			binding.shelfBox.addView(SessionRows.shelfCard(ctx, t, () -> openTask(t)));
			if (sessionFilter == SEG_ONLINE && !t.online || sessionFilter == SEG_OFFLINE && t.online) {
				continue;
			}
			binding.sessionsBox.addView(SessionRows.sessionRow(ctx, t, tabNo, new SessionRows.SessionActions() {
				@Override
				public void open() {
					openTask(t);
				}

				@Override
				public void pauseOrResume() {
					pauseOrResumeTask(t);
				}

				@Override
				public void close() {
					closeTask(t);
				}

				@Override
				public void toggleLock() {
					lockTask(t);
				}
			}));
		}
	}

	private void pauseOrResumeTask(javax.microedition.shell.RunningTasks.Task t) {
		com.che779.core.CommandType type = t.state == com.che779.core.SessionState.SLEEPING
				? com.che779.core.CommandType.RESUME : com.che779.core.CommandType.PAUSE;
		javax.microedition.shell.RunningTasks.requestCommand(requireContext().getApplicationContext(), type, t.slot, t.id);
		uiHandler.postDelayed(this::refreshTasks, 1500);
	}

	private void lockTask(javax.microedition.shell.RunningTasks.Task t) {
		com.che779.core.CommandType type = t.locked ? com.che779.core.CommandType.UNLOCK : com.che779.core.CommandType.LOCK;
		javax.microedition.shell.RunningTasks.requestCommand(requireContext().getApplicationContext(), type, t.slot, t.id);
		uiHandler.postDelayed(this::refreshTasks, 1000);
	}

	/** Hiện thẻ sự cố nếu game vừa dừng đột ngột và hiện không còn phiên nào của game đó. */
	private void refreshCrash() {
		if (binding == null || getContext() == null) {
			return;
		}
		javax.microedition.shell.CrashNote.Note n = javax.microedition.shell.CrashNote.read(requireContext().getApplicationContext());
		boolean show = n != null;
		if (show) {
			String want = normPath(n.appPath);
			for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
				if (normPath(t.appPath).equals(want) && t.state != com.che779.core.SessionState.CLOSED) {
					show = false;
					break;
				}
			}
		}
		binding.crashCard.setVisibility(show ? View.VISIBLE : View.GONE);
		if (show) {
			binding.crashTitle.setText((n.name.isEmpty() ? "Game" : n.name) + " vừa dừng đột ngột");
			binding.crashDetail.setText(n.message);
		}
	}

	private void openTask(javax.microedition.shell.RunningTasks.Task t) {
		javax.microedition.shell.RunningTasks.openTab(requireContext().getApplicationContext(), t.slot, t.id);
	}

	private void closeTask(javax.microedition.shell.RunningTasks.Task t) {
		if (t.locked) {
			Toast.makeText(requireContext(), "Tab đã khoá, mở khoá trong game trước khi đóng", Toast.LENGTH_SHORT).show();
			return;
		}
		javax.microedition.shell.RunningTasks.requestClose(requireContext().getApplicationContext(), t.slot, t.id);
		uiHandler.postDelayed(this::refreshTasks, 3000);
	}

	private void closeAllSessions() {
		final java.util.ArrayList<javax.microedition.shell.RunningTasks.Task> todo = new java.util.ArrayList<>();
		int locked = 0;
		for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			if (t.locked) {
				locked++;
			} else {
				todo.add(t);
			}
		}
		if (todo.isEmpty()) {
			Toast.makeText(requireContext(), "Các phiên đều đang khoá", Toast.LENGTH_SHORT).show();
			return;
		}
		String msg = "Đóng " + todo.size() + " phiên" + (locked > 0 ? ", giữ lại " + locked + " phiên đang khoá" : "") + "?";
		new AlertDialog.Builder(requireActivity())
				.setTitle("Đóng hết")
				.setMessage(msg)
				.setPositiveButton(android.R.string.ok, (d, w) -> {
					Context app = requireContext().getApplicationContext();
					for (javax.microedition.shell.RunningTasks.Task t : todo) {
						javax.microedition.shell.RunningTasks.requestClose(app, t.slot, t.id);
					}
					uiHandler.postDelayed(this::refreshTasks, 3000);
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	/** Đưa màn hình game đang chạy lên trước (không mở thêm game). */
	private void returnToGame() {
		try {
			android.app.ActivityManager am = (android.app.ActivityManager)
					requireContext().getSystemService(Context.ACTIVITY_SERVICE);
			for (android.app.ActivityManager.AppTask t : am.getAppTasks()) {
				android.app.ActivityManager.RecentTaskInfo info = t.getTaskInfo();
				if (info.baseIntent != null && info.baseIntent.getComponent() != null
						&& info.baseIntent.getComponent().getClassName().contains("MicroActivity")) {
					t.moveToFront();
					return;
				}
			}
			Toast.makeText(requireContext(), "Chưa có game nào đang chạy", Toast.LENGTH_SHORT).show();
		} catch (Exception e) {
			Toast.makeText(requireContext(), "Không mở lại được, hãy mở game từ danh sách", Toast.LENGTH_SHORT).show();
		}
	}

	private void showAddSheet() {
		new HomeSheet(requireContext(), "Thêm game", "Chọn file game từ máy.")
				.item(R.drawable.tki_plus, "Chọn file .jar / .jad", R.color.tk_text, this::pickGameFile)
				.item(R.drawable.tki_download, "Nhập game từ file ZIP", R.color.tk_text, () -> zipLauncher.launch(new String[]{
						"application/zip", "application/x-zip-compressed", "application/octet-stream"}))
				.show();
	}

	private void pickGameFile() {
		String path = preferences.getString(PREF_LAST_PATH, null);
		if (path == null) {
			File dir = Environment.getExternalStorageDirectory();
			if (dir.canRead()) {
				path = dir.getAbsolutePath();
			}
		}
		try {
			openFileLauncher.launch(path);
		} catch (ActivityNotFoundException e) {
			Toast.makeText(getContext(), R.string.error_no_picker, Toast.LENGTH_SHORT).show();
			e.printStackTrace();
		}
	}

	private java.util.Set<String> pinnedSet() {
		return new java.util.HashSet<>(preferences.getStringSet("che779_pinned", new java.util.HashSet<>()));
	}

	private void togglePin(AppItem item) {
		java.util.Set<String> set = pinnedSet();
		if (!set.remove(item.getPathExt())) {
			set.add(item.getPathExt());
		}
		preferences.edit().putStringSet("che779_pinned", set).apply();
		onDbUpdated(lastItems);
	}

	private void showGameSheet(final AppItem item, final int index) {
		boolean pinned = pinnedSet().contains(item.getPathExt());
		int running = 0;
		javax.microedition.shell.RunningTasks.Task firstTask = null;
		String want = normPath(item.getPathExt());
		for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			if (normPath(t.appPath).equals(want) && t.state != com.che779.core.SessionState.CLOSED) {
				running++;
				if (firstTask == null) {
					firstTask = t;
				}
			}
		}
		final javax.microedition.shell.RunningTasks.Task resume = firstTask;
		StringBuilder sub = new StringBuilder();
		if (item.getVersion() != null && !item.getVersion().isEmpty()) {
			sub.append('v').append(item.getVersion());
		}
		if (running > 0) {
			sub.append(sub.length() > 0 ? " · " : "").append(running).append(" phiên đang chạy");
		}
		if (sub.length() == 0 && item.getAuthor() != null) {
			sub.append(item.getAuthor());
		}
		HomeSheet sheet = new HomeSheet(requireContext(), null, null);
		sheet.gameHeader(item.getTitle(), sub.toString());
		sheet.tile(R.drawable.tki_play, "Chơi", true, false, () -> {
			if (resume != null) {
				openTask(resume);
			} else {
				Config.startApp(requireActivity(), item.getTitle(), item.getPathExt(), false);
			}
		});
		sheet.tile(R.drawable.tki_plus, "Tab mới", false, false,
				() -> Config.startApp(requireActivity(), item.getTitle(), item.getPathExt(), false));
		sheet.tile(R.drawable.tki_sun, "Cấu hình", false, false,
				() -> Config.startApp(requireActivity(), item.getTitle(), item.getPathExt(), true));
		sheet.tile(R.drawable.tki_layers, "Cô lập", false, false,
				() -> Config.startApp(requireActivity(), item.getTitle(), item.getPathExt(), false, null, true));
		sheet.tile(R.drawable.tki_save, "Lưu dữ liệu", false, false, () -> showSnapshotsSheet(item));
		sheet.tile(R.drawable.tki_star, pinned ? "Bỏ ghim" : "Ghim", false, false, () -> togglePin(item));
		sheet.tile(R.drawable.tki_pen, "Đổi tên", false, false, () -> alertRename(index));
		if (ShortcutManagerCompat.isRequestPinShortcutSupported(requireContext())) {
			sheet.tile(R.drawable.tki_download, "Lối tắt", false, false, () -> requestAddShortcut(item));
		}
		if (new File(item.getPathExt() + Config.MIDLET_RES_FILE).exists()) {
			sheet.tile(R.drawable.tki_refresh, "Cài lại", false, false,
					() -> InstallerDialog.newInstance(item.getId()).show(getParentFragmentManager(), "installer"));
		}
		sheet.tile(R.drawable.tki_info, "Thông tin", false, false, () -> new AlertDialog.Builder(requireActivity())
				.setTitle(item.getTitle())
				.setMessage("Tác giả: " + item.getAuthor() + "\nPhiên bản: " + item.getVersion()
						+ "\nThư mục: " + item.getPathExt())
				.setPositiveButton(android.R.string.ok, null)
				.show());
		sheet.tile(R.drawable.tki_trash, "Gỡ", false, true, () -> alertDelete(item));
		sheet.tile(R.drawable.tki_share, "Proxy", false, false,
				() -> startActivity(new Intent(requireActivity(), javax.microedition.shell.ProxyManagerActivity.class)));
		sheet.show();
	}

	private static String normPath(String p) {
		return AppsListAdapter.normalize(p);
	}

	private boolean isRunning(AppItem item) {
		String want = normPath(item.getPathExt());
		for (javax.microedition.shell.RunningTasks.Task t : lastTasks) {
			if (normPath(t.appPath).equals(want) && t.state != com.che779.core.SessionState.CLOSED) {
				return true;
			}
		}
		return false;
	}

	private void toastFromWorker(final String msg) {
		final Activity a = getActivity();
		if (a != null) {
			a.runOnUiThread(() -> Toast.makeText(a, msg, Toast.LENGTH_LONG).show());
		}
	}

	private void showSnapshotsSheet(final AppItem item) {
		refreshTasks();
		final File data = new File(Config.getDataDir(), item.getPath());
		final File root = javax.microedition.shell.SnapshotHelper.rootFor(data);
		HomeSheet sheet = new HomeSheet(requireContext(), "Bản chụp dữ liệu", item.getTitle());
		sheet.item(R.drawable.tki_plus, "Chụp ngay", R.color.tk_accent, () -> new Thread(() -> {
			try {
				File f = com.che779.core.DataSnapshots.create(data, root, false, "thu-cong", System.currentTimeMillis());
				toastFromWorker(f == null ? "Game chưa có dữ liệu để chụp" : "Đã chụp dữ liệu");
			} catch (IOException e) {
				toastFromWorker("Không chụp được: " + e.getMessage());
			}
		}, "Che779-Snapshot").start());
		java.util.List<com.che779.core.DataSnapshots.Snapshot> list = com.che779.core.DataSnapshots.list(root);
		if (list.isEmpty()) {
			sheet.note("Chưa có bản chụp nào. Bản tự động được tạo trước khi sửa bộ nhớ và khi đóng tab có dữ liệu mới.");
		}
		java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault());
		for (final com.che779.core.DataSnapshots.Snapshot sn : list) {
			String detail = (sn.auto ? "Tự động" : "Thủ công") + " · " + sn.label.replace('-', ' ');
			sheet.itemWithButton(fmt.format(new java.util.Date(sn.time)), detail, "Khôi phục",
					() -> confirmRestore(item, data, root, sn));
		}
		sheet.note("Khôi phục luôn chụp lại dữ liệu hiện tại trước, nên có thể quay lại.");
		sheet.show();
	}

	private void confirmRestore(AppItem item, final File data, final File root, final com.che779.core.DataSnapshots.Snapshot sn) {
		if (isRunning(item)) {
			Toast.makeText(requireContext(), "Game đang chạy, hãy đóng phiên trước khi khôi phục", Toast.LENGTH_LONG).show();
			return;
		}
		String when = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
				.format(new java.util.Date(sn.time));
		new AlertDialog.Builder(requireActivity())
				.setTitle("Khôi phục dữ liệu")
				.setMessage("Đưa dữ liệu của " + item.getTitle() + " về bản " + when + "? Dữ liệu hiện tại được chụp lại trước.")
				.setPositiveButton(android.R.string.ok, (d, w) -> new Thread(() -> {
					try {
						com.che779.core.DataSnapshots.restore(data, root, sn.file, System.currentTimeMillis());
						toastFromWorker("Đã khôi phục dữ liệu");
					} catch (IOException e) {
						toastFromWorker("Không khôi phục được, dữ liệu cũ vẫn giữ nguyên: " + e.getMessage());
					}
				}, "Che779-Restore").start())
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void updateSortChip() {
		if (binding == null) {
			return;
		}
		int v = appRepository.getSort();
		String[] names = getResources().getStringArray(R.array.pref_app_sort_entries);
		int idx = v & 0x7FFFFFFF;
		binding.gridSortLabel.setText(idx < names.length ? names[idx].toUpperCase() : "");
		binding.btnSort.setContentDescription("Sắp xếp: " + (idx < names.length ? names[idx] : "") + (v >= 0 ? ", giảm dần" : ", tăng dần"));
	}

	private void alertDbError(Throwable throwable) {
		Activity activity = getActivity();
		if (activity == null) {
			Log.e(TAG, "Db error detected", throwable);
			return;
		}
		if (throwable instanceof SQLiteDiskIOException) {
			Toast.makeText(activity, R.string.error_disk_io, Toast.LENGTH_SHORT).show();
		} else {
			String msg = activity.getString(R.string.error) + ": " + throwable.getMessage();
			Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
		}
	}

	private void onPickFileResult(Uri uri) {
		if (uri == null) {
			return;
		}
		preferences.edit()
				.putString(Constants.PREF_LAST_PATH, FilteredFilePickerFragment.getLastPath())
				.apply();
		InstallerDialog.newInstance(uri).show(getParentFragmentManager(), "installer");
	}

	private void alertRename(final int id) {
		AppItem item = adapter.getItem(id);
		FragmentActivity activity = requireActivity();
		EditText editText = new EditText(activity);
		editText.setText(item.getTitle());
		float density = getResources().getDisplayMetrics().density;
		LinearLayout linearLayout = new LinearLayout(activity);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.WRAP_CONTENT);
		int margin = (int) (density * 20);
		params.setMargins(margin, 0, margin, 0);
		linearLayout.addView(editText, params);
		int paddingVertical = (int) (density * 16);
		int paddingHorizontal = (int) (density * 8);
		editText.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);
		AlertDialog.Builder builder = new AlertDialog.Builder(activity)
				.setTitle(R.string.action_context_rename)
				.setView(linearLayout)
				.setPositiveButton(android.R.string.ok, (dialogInterface, i) -> {
					String title = editText.getText().toString().trim();
					if (title.equals("")) {
						Toast.makeText(getActivity(), R.string.error, Toast.LENGTH_SHORT).show();
					} else {
						item.setTitle(title);
						appRepository.update(item);
					}
				})
				.setNegativeButton(android.R.string.cancel, null);
		builder.show();
	}

	private void alertDelete(AppItem item) {
		AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity())
				.setTitle(android.R.string.dialog_alert_title)
				.setMessage(R.string.message_delete)
				.setPositiveButton(android.R.string.ok, (dialogInterface, i) -> {
					AppUtils.deleteApp(item);
					appRepository.delete(item);
				})
				.setNegativeButton(android.R.string.cancel, null);
		builder.show();
	}

	private void requestAddShortcut(AppItem appItem) {
		FragmentActivity activity = requireActivity();
		Bitmap bitmap = AppUtils.getIconBitmap(appItem);
		IconCompat icon;
		if (bitmap == null) {
			icon = IconCompat.createWithResource(activity, R.mipmap.ic_launcher);
		} else {
			int width = bitmap.getWidth();
			int height = bitmap.getHeight();
			ActivityManager am = (ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE);
			int iconSize = am.getLauncherLargeIconSize();
			Rect src;
			if (width > height) {
				int left = (width - height) / 2;
				src = new Rect(left, 0, left + height, height);
			} else if (width < height) {
				int top = (height - width) / 2;
				src = new Rect(0, top, width, top + width);
			} else {
				src = null;
			}
			Bitmap scaled = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888);
			Canvas canvas = new Canvas(scaled);
			canvas.drawBitmap(bitmap, src, new RectF(0, 0, iconSize, iconSize), null);
			icon = IconCompat.createWithBitmap(scaled);
		}
		String title = appItem.getTitle();
		Intent launchIntent = new Intent(Intent.ACTION_DEFAULT, Uri.parse(appItem.getPathExt()),
				activity, ConfigActivity.class);
		launchIntent.putExtra(KEY_MIDLET_NAME, title);
		ShortcutInfoCompat shortcut = new ShortcutInfoCompat.Builder(activity, title)
				.setIntent(launchIntent)
				.setShortLabel(title)
				.setIcon(icon)
				.build();
		ShortcutManagerCompat.requestPinShortcut(activity, shortcut, null);
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		FragmentActivity activity = requireActivity();
		int itemId = item.getItemId();
		if (itemId == R.id.action_about) {
			AboutDialogFragment aboutDialogFragment = new AboutDialogFragment();
			aboutDialogFragment.show(getChildFragmentManager(), "about");
		} else if (itemId == R.id.action_profiles) {
			Intent intentProfiles = new Intent(activity, ProfilesActivity.class);
			startActivity(intentProfiles);
		} else if (item.getItemId() == R.id.action_settings) {
			startActivity(new Intent(activity, SettingsActivity.class));
			return true;
		} else if (itemId == R.id.action_help) {
			HelpDialogFragment helpDialogFragment = new HelpDialogFragment();
			helpDialogFragment.show(getChildFragmentManager(), "help");
		} else if (itemId == R.id.action_save_log) {
			try {
				LogUtils.writeLog();
				Toast.makeText(activity, R.string.log_saved, Toast.LENGTH_SHORT).show();
			} catch (IOException e) {
				e.printStackTrace();
				Toast.makeText(activity, R.string.error, Toast.LENGTH_SHORT).show();
			}
		} else if (itemId == R.id.action_import_zip) {
			zipLauncher.launch(new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
		} else if (itemId == R.id.action_exit_app) {
			// games keep running in the background until the user quits from here
			javax.microedition.shell.BubbleService.quitGames(activity.getApplicationContext());
			activity.finish();
		} else if (itemId == R.id.action_sort) {
			showSortDialog();
		}
		return false;
	}

	private void showSortDialog() {
		int variant = appRepository.getSort();
		SortAdapter adapter = new SortAdapter(requireActivity(), variant);
		AlertDialog.Builder builder = new AlertDialog.Builder(requireActivity())
				.setTitle(R.string.pref_app_sort_title)
				.setAdapter(adapter, (d, v) -> {
					adapter.setVariant(v);
					setSort(v);
					d.dismiss();
				});
		builder.show();
	}

	private void setSort(int sortVariant) {
		if (appRepository.getSort() == sortVariant) {
			sortVariant |= 0x80000000;
		}
		preferences.edit().putInt(PREF_APP_SORT, sortVariant).apply();
	}

	private List<AppItem> lastItems = new java.util.ArrayList<>();

	private void onDbUpdated(List<AppItem> items) {
		lastItems = items;
		java.util.Set<String> pins = pinnedSet();
		List<AppItem> ordered = new java.util.ArrayList<>();
		for (AppItem it : items) {
			if (pins.contains(it.getPathExt())) {
				ordered.add(it);
			}
		}
		for (AppItem it : items) {
			if (!pins.contains(it.getPathExt())) {
				ordered.add(it);
			}
		}
		adapter.setPinned(pins);
		adapter.setItems(ordered);
		updateSortChip();
		refreshTasks();
		if (appUri != null) {
			InstallerDialog.newInstance(appUri).show(getParentFragmentManager(), "installer");
			appUri = null;
		}
	}

	private static class SortAdapter extends ArrayAdapter<String> {
		private int variant;
		private final Drawable drawableArrowDown;
		private final Drawable drawableArrowUp;

		public SortAdapter(FragmentActivity activity, int variant) {
			super(activity,
					android.R.layout.simple_list_item_1,
					activity.getResources().getStringArray(R.array.pref_app_sort_entries));
			this.variant = variant;
			drawableArrowDown = AppCompatResources.getDrawable(activity, R.drawable.ic_arrow_down);
			drawableArrowUp = AppCompatResources.getDrawable(activity, R.drawable.ic_arrow_up);
		}

		@NonNull
		@Override
		public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
			TextView tv = (TextView) super.getView(position, convertView, parent);
			if ((variant & 0x7FFFFFFF) == position) {
				TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(tv, null, null,
						variant >= 0 ? drawableArrowDown : drawableArrowUp, null);
			} else {
				tv.setCompoundDrawables(null, null, null, null);
			}
			return tv;
		}

		public void setVariant(int variant) {
			if (variant == this.variant) {
				variant |= 0x80000000;
			}
			this.variant = variant;
			notifyDataSetChanged();
		}
	}

	@Override
	public void onDestroyView() {
		super.onDestroyView();
		binding = null;
	}

	@Override
	public void onDestroy() {
		if (searchViewDisposable != null) {
			searchViewDisposable.dispose();
		}
		super.onDestroy();
	}
}
