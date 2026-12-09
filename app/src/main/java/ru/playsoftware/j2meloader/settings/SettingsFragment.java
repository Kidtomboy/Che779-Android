/*
 * Copyright 2017-2018 Nikita Shakarun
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

package ru.playsoftware.j2meloader.settings;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;

import com.nononsenseapps.filepicker.Utils;

import java.io.File;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import ru.playsoftware.j2meloader.R;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.config.ProfilesActivity;
import ru.playsoftware.j2meloader.util.FileUtils;
import ru.playsoftware.j2meloader.util.PickDirResultContract;

import static ru.playsoftware.j2meloader.util.Constants.PREF_ADD_CUTOUT_AREA;
import static ru.playsoftware.j2meloader.util.Constants.PREF_EMULATOR_DIR;

public class SettingsFragment extends PreferenceFragmentCompat {
	private Preference prefFolder;
	private final ActivityResultLauncher<String> openDirLauncher = registerForActivityResult(
			new PickDirResultContract(),
			this::onPickDirResult);

	private final ActivityResultLauncher<String[]> pickBackgroundLauncher = registerForActivityResult(
			new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
			this::onPickBackgroundResult);

	private final ActivityResultLauncher<String[]> pickKeypadBgLauncher = registerForActivityResult(
			new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
			uri -> {
				if (uri != null) {
					boolean ok = javax.microedition.shell.KeypadStyle.saveBackground(requireContext(), uri);
					android.widget.Toast.makeText(requireContext(),
							ok ? R.string.kp_bg_saved : R.string.kp_bg_failed, android.widget.Toast.LENGTH_SHORT).show();
				}
			});

	private void onPickBackgroundResult(Uri uri) {
		if (uri == null) {
			return;
		}
		try {
			requireContext().getContentResolver().takePersistableUriPermission(
					uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
		} catch (Exception ignored) {
		}
		getPreferenceManager().getSharedPreferences().edit()
				.putString(ru.playsoftware.j2meloader.util.Constants.PREF_CUSTOM_BACKGROUND, uri.toString())
				.apply();
	}

	@Override
	public void onCreatePreferences(Bundle bundle, String s) {
		addPreferencesFromResource(R.xml.preferences);
		findPreference("pref_preset").setOnPreferenceChangeListener((preference, newValue) -> {
			applyPreset(String.valueOf(newValue));
			return true;
		});
		findPreference("pref_custom_background").setOnPreferenceClickListener(preference -> {
			pickBackgroundLauncher.launch(new String[]{"image/*"});
			return true;
		});
		findPreference("pref_kp_bg_pick").setOnPreferenceClickListener(preference -> {
			pickKeypadBgLauncher.launch(new String[]{"image/*"});
			return true;
		});
		findPreference("pref_kp_bg_clear").setOnPreferenceClickListener(preference -> {
			javax.microedition.shell.KeypadStyle.clearBackground(requireContext());
			return true;
		});
		findPreference("pref_proxy_manager").setOnPreferenceClickListener(preference -> {
			startActivity(new android.content.Intent(requireContext(), javax.microedition.shell.ProxyManagerActivity.class));
			return true;
		});
		findPreference("pref_guide").setOnPreferenceClickListener(preference -> {
			startActivity(new android.content.Intent(requireContext(), ru.playsoftware.j2meloader.GuideActivity.class));
			return true;
		});
		findPreference("pref_check_update").setOnPreferenceClickListener(preference -> {
			ru.playsoftware.j2meloader.update.UpdateManager.check(requireActivity(), true);
			return true;
		});
		findPreference("pref_check_update").setSummary(getString(R.string.pref_check_update_summary,
				ru.playsoftware.j2meloader.update.UpdateManager.currentVersion(requireActivity())));
		findPreference("pref_help").setOnPreferenceClickListener(preference -> {
			new ru.playsoftware.j2meloader.info.HelpDialogFragment().show(getChildFragmentManager(), "help");
			return true;
		});
		findPreference("pref_about").setOnPreferenceClickListener(preference -> {
			new ru.playsoftware.j2meloader.info.AboutDialogFragment().show(getChildFragmentManager(), "about");
			return true;
		});
		findPreference("pref_save_log").setOnPreferenceClickListener(preference -> {
			try {
				ru.playsoftware.j2meloader.util.LogUtils.writeLog();
				android.widget.Toast.makeText(requireContext(), R.string.log_saved, android.widget.Toast.LENGTH_SHORT).show();
			} catch (java.io.IOException e) {
				e.printStackTrace();
				android.widget.Toast.makeText(requireContext(), R.string.error, android.widget.Toast.LENGTH_SHORT).show();
			}
			return true;
		});
		findPreference("pref_exit_all").setOnPreferenceClickListener(preference -> {
			javax.microedition.shell.BubbleService.quitGames(requireContext().getApplicationContext());
			requireActivity().finishAffinity();
			return true;
		});
		findPreference("pref_clear_background").setOnPreferenceClickListener(preference -> {
			getPreferenceManager().getSharedPreferences().edit()
					.remove(ru.playsoftware.j2meloader.util.Constants.PREF_CUSTOM_BACKGROUND)
					.apply();
			return true;
		});
		findPreference("pref_bubble_enabled").setOnPreferenceChangeListener((preference, newValue) -> {
			if (Boolean.TRUE.equals(newValue) && android.os.Build.VERSION.SDK_INT >= 23
					&& !android.provider.Settings.canDrawOverlays(requireContext())) {
				startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
						android.net.Uri.parse("package:" + requireContext().getPackageName())));
			}
			return true;
		});
		findPreference("pref_default_settings").setIntent(new Intent(requireActivity(), ProfilesActivity.class));
		prefFolder = findPreference(PREF_EMULATOR_DIR);
		prefFolder.setSummary(Config.getEmulatorDir());
		prefFolder.setOnPreferenceClickListener(preference -> {
			if (FileUtils.isExternalStorageLegacy()) {
				openDirLauncher.launch(null);
			} else {
				openPicker();
			}
			return true;
		});
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
			findPreference(PREF_ADD_CUTOUT_AREA).setVisible(true);
		}
	}

	private void applyPreset(String v) {
		android.content.SharedPreferences sp = getPreferenceManager().getSharedPreferences();
		android.content.SharedPreferences.Editor e = sp.edit();
		switch (v) {
			case "saver":
				e.putString("pref_power_mode", "2").putBoolean("pref_mem_auto", true)
						.putString("pref_auto_sleep_sec", "30").putString("pref_notif_interval", "30");
				break;
			case "balanced":
				e.putString("pref_power_mode", "1").putBoolean("pref_mem_auto", true)
						.putString("pref_auto_sleep_sec", "120").putString("pref_notif_interval", "5");
				break;
			case "perf":
				e.putString("pref_power_mode", "0").putBoolean("pref_mem_auto", false)
						.putString("pref_auto_sleep_sec", "0").putString("pref_notif_interval", "1");
				break;
			default:
				return;
		}
		e.apply();
		for (String k : new String[]{"pref_power_mode", "pref_mem_auto", "pref_auto_sleep_sec", "pref_notif_interval"}) {
			Preference pr = findPreference(k);
			if (pr instanceof androidx.preference.ListPreference) {
				((androidx.preference.ListPreference) pr).setValue(sp.getString(k, ""));
			} else if (pr instanceof androidx.preference.SwitchPreferenceCompat) {
				((androidx.preference.SwitchPreferenceCompat) pr).setChecked(sp.getBoolean(k, false));
			}
		}
		android.widget.Toast.makeText(requireContext(), "Đã áp dụng chế độ máy", android.widget.Toast.LENGTH_SHORT).show();
	}

	@Override
	public void onViewCreated(android.view.View view, Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		view.setBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.background));
		getListView().setClipToPadding(false);
		int pad = (int) (12 * getResources().getDisplayMetrics().density);
		getListView().setPadding(pad, pad, pad, pad * 3);
	}

	@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
	private void openPicker() {
		try {
			startActivity(getFileManagerIntentOnDocumentProvider(Intent.ACTION_VIEW));
			return;
		} catch (ActivityNotFoundException ignored) {}

		try {
			startActivity(getFileManagerIntentOnDocumentProvider("android.provider.action.BROWSE"));
			return;
		} catch (ActivityNotFoundException ignored) {}

		try {
			// Just try to open the file manager, try the package name used on "normal" phones
			startActivity(getFileManagerIntent("com.google.android.documentsui"));
			return;
		} catch (ActivityNotFoundException ignored) {}

		try {
			// Next, try the AOSP package name
			startActivity(getFileManagerIntent("com.android.documentsui"));
		} catch (ActivityNotFoundException ignored) {}
	}

	private Intent getFileManagerIntent(String packageName) {
		// Fragile, but some phones don't expose the system file manager in any better way
		Intent intent = new Intent(Intent.ACTION_MAIN);
		intent.setClassName(packageName, "com.android.documentsui.files.FilesActivity");
		intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		return intent;
	}

	@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
	private Intent getFileManagerIntentOnDocumentProvider(String action) {
		String authority = requireContext().getPackageName() + ".documentProvider";
		String root = new File(Config.getEmulatorDir()).getAbsolutePath();
		Intent intent = new Intent(action);
		intent.addCategory(Intent.CATEGORY_DEFAULT);
		intent.setData(DocumentsContract.buildRootUri(authority, root));
		intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
				| Intent.FLAG_GRANT_PREFIX_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
		return intent;
	}

	private void onPickDirResult(Uri uri) {
		if (uri == null) {
			return;
		}
		File file = Utils.getFileForUri(uri);
		String path = file.getAbsolutePath();
		if (!FileUtils.initWorkDir(file)) {
			new AlertDialog.Builder(requireActivity())
					.setTitle(R.string.error)
					.setCancelable(false)
					.setMessage(getString(R.string.create_apps_dir_failed, path))
					.setNegativeButton(android.R.string.cancel, null)
					.setPositiveButton(R.string.choose, (d, w) -> openDirLauncher.launch(null))
					.show();
			return;
		}
		getPreferenceManager().getSharedPreferences().edit()
				.putString(PREF_EMULATOR_DIR, path)
				.apply();
		prefFolder.setSummary(path);
	}

	@Override
	public void onPause() {
		super.onPause();
		javax.microedition.shell.Che779Backup.saveAsync(requireContext());
	}
}
