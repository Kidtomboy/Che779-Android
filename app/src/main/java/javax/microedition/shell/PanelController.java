package javax.microedition.shell;

import android.widget.Toast;

import androidx.preference.PreferenceManager;

import ru.playsoftware.j2meloader.R;

/**
 * Bảng nhanh, danh sách tab và hộp tốc độ của màn hình game.
 * Chỉ dựng giao diện và gọi lại MicroActivity, không giữ trạng thái riêng.
 */
final class PanelController {
	private final MicroActivity a;

	PanelController(MicroActivity a) {
		this.a = a;
	}

	/** Bảng nhanh: phiên, công cụ nhanh, khoá tab, cửa sổ nổi, rời game. */
	void quickPanel() {
		if (DialogGate.busy()) {
			return;
		}
		final android.content.SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(a);
		new QuickPanel(a.dctx(), new QuickPanel.Host() {
			@Override
			public java.util.List<Session> sessions() {
				return new java.util.ArrayList<>(a.tabs);
			}

			@Override
			public Session active() {
				return Session.active();
			}

			@Override
			public void select(Session s) {
				if (a.gridMode) {
					a.grid.focusGrid(s);
				} else {
					a.activate(s);
				}
				a.grid.updateFloatLabel();
			}

			@Override
			public void openSessionsPage() {
				RunningTasks.goHome(a);
			}

			@Override
			public String speedText() {
				return sp.getInt("game_speed_pct", 100) + "%";
			}

			@Override
			public String powerText() {
				int pm = a.power.mode();
				return pm >= 0 && pm < MicroActivity.POWER_NAMES.length ? MicroActivity.POWER_NAMES[pm].split(" \\(")[0] : "";
			}

			@Override
			public String syncText() {
				return Session.syncKeys ? "Bật" : "Tắt";
			}

			@Override
			public boolean keypadOpen(int type) {
				return a.keypadCtl.isOpen(type);
			}

			@Override
			public boolean gridMode() {
				return a.gridMode;
			}

			@Override
			public boolean soundOn() {
				return !javax.microedition.media.GameAudio.muted();
			}

			@Override
			public void toggleSound() {
				javax.microedition.media.GameAudio.setMuted(!javax.microedition.media.GameAudio.muted());
			}

			@Override
			public boolean online() {
				Session a = Session.active();
				return a != null && a.isOnline();
			}

			@Override
			public void speed() {
				speedDialog();
			}

			@Override
			public void screenshot() {
				a.options.takeScreenshot();
			}

			@Override
			public void power() {
				a.power.showDialog();
			}

			@Override
			public void fps() {
				a.options.showLimitFpsDialog();
			}

			@Override
			public void keypad(int type) {
				a.keypadCtl.open(type);
			}

			@Override
			public void sync() {
				a.showSyncDialog();
			}

			@Override
			public void macro() {
				a.showMacroDialog();
			}

			@Override
			public void memory() {
				MemoryEditorDialog.show(a);
			}

			@Override
			public void proxy() {
				a.net.showProxyDialog();
			}

			@Override
			public void toggleGrid() {
				if (a.gridMode) {
					a.grid.exitGrid();
				} else {
					a.grid.promptGrid();
				}
			}

			@Override
			public void newTab() {
				a.cloneFirstTab();
			}

			@Override
			public void restart() {
				a.showRestartDialog();
			}

			@Override
			public void more() {
				a.openOptionsMenu();
			}

			@Override
			public void floatWindow() {
				a.goFloating();
			}

			@Override
			public void toggleLock() {
				a.toggleLock();
			}

			@Override
			public void leave() {
				a.showExitConfirmation();
			}
		}, a.floating).show();
	}

	void tasks() {
		if (DialogGate.busy()) {
			return;
		}
		final java.util.List<Session> list = new java.util.ArrayList<>(a.tabs);
		if (list.isEmpty()) {
			return;
		}
		Session act = Session.active();
		String[] names = new String[list.size()];
		for (int i = 0; i < names.length; i++) {
			Session t = list.get(i);
			String n = t.appName == null ? "" : t.appName;
			if (t.label != null && !t.label.isEmpty()) {
				n = t.label + " · " + n;
			}
			names[i] = (t == act ? "● " : "○ ") + "Tab " + a.slotOf(t) + " — " + n + "  ·  "
					+ RunningTasks.formatElapsed(Math.max(0, android.os.SystemClock.elapsedRealtime() - t.startedAt))
					+ (t.isLocked() ? "  🔒" : "");
		}
		a.showDlg(new DialogGate.Builder(a.dctx())
				.setTitle(a.getString(R.string.action_tasks) + " (" + names.length + ")")
				.setItems(names, (d, which) -> {
					if (a.gridMode) {
						a.grid.focusGrid(list.get(which));
					} else {
						a.activate(list.get(which));
					}
					a.grid.updateFloatLabel();
				})
				.setNeutralButton("Đóng tab đang chọn", (d, w) -> {
					Session cur = Session.active();
					a.userClose(Session.active());
				})
				.setNegativeButton("Đóng tất cả", (d, w) -> {
					com.che779.core.CommandBus.BulkResult br = TaskCore.BUS.closeAll();
					if (br.skippedLocked > 0) {
						Toast.makeText(a, "Giữ lại " + br.skippedLocked + " tab đang khóa", Toast.LENGTH_SHORT).show();
					}
				}));
	}

	void speedDialog() {
		if (DialogGate.busy()) {
			return;
		}
		final android.content.SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(a);
		Session act = Session.active();
		if (act != null && !SpeedSupport.supported(act.appPath)) {
			new DialogGate.Builder(a.dctx())
					.setTitle("Game này chưa hỗ trợ đổi tốc độ")
					.setMessage("Game được cài từ bản cũ nên mã chưa nối vào đồng hồ ảo, đổi tốc độ sẽ không có tác dụng. "
							+ "Vào Thư viện, nhấn giữ game, chọn \"Cài lại\" (dữ liệu game được giữ) rồi thử lại.")
					.setPositiveButton(android.R.string.ok, null)
					.show();
			return;
		}
		new SpeedSheet(a.dctx()).show(sp.getInt("game_speed_pct", 100), act != null && act.isOnline(), a.floating, pct -> {
			MidletClock.setSpeedPercent(pct);
			sp.edit().putInt("game_speed_pct", pct).apply();
		});
	}

}
