package ru.playsoftware.j2meloader.settings;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import ru.playsoftware.j2meloader.applist.AdvancedSettingsActivity;

/**
 * Lối vào cũ của thiết lập (hệ thống, bản V2 và bản midlet vẫn gọi tên này): chuyển thẳng sang
 * màn "Cài đặt chi tiết" của Che779 và không hiện giao diện nào của màn cũ.
 */
public class SettingsActivity extends Activity {
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		startActivity(new Intent(this, AdvancedSettingsActivity.class));
		finish();
	}
}
