/*
 *  Che779 Android - chế độ máy: một lựa chọn đổi cùng lúc nhiều thiết lập pin và bộ nhớ.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package ru.playsoftware.j2meloader.settings;

import android.content.SharedPreferences;

public final class MachineMode {
	public static final String KEY = "pref_preset";
	public static final String[] VALUES = {"saver", "balanced", "perf", "custom"};
	public static final String[] LABELS = {"Tiết kiệm", "Cân bằng", "Hiệu năng", "Tự chọn"};

	private MachineMode() {
	}

	/** Ghi các thiết lập của chế độ. "custom" không đổi gì ngoài việc ghi nhớ lựa chọn. Trả về false nếu giá trị lạ. */
	public static boolean apply(SharedPreferences sp, String v) {
		SharedPreferences.Editor e = sp.edit();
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
			case "custom":
				break;
			default:
				return false;
		}
		e.putString(KEY, v).apply();
		return true;
	}

	public static String current(SharedPreferences sp) {
		return sp.getString(KEY, "custom");
	}
}
