package ru.playsoftware.j2meloader.applist;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import ru.playsoftware.j2meloader.R;
import ru.woesss.j2me.installer.InstallerDialog;

/** Nhập game từ tệp ZIP: giải nén .jar/.jad/.kjx vào bộ nhớ đệm rồi đưa cho hộp cài đặt. */
final class ZipGameImporter {
	private final Fragment f;

	ZipGameImporter(Fragment f) {
		this.f = f;
	}

	/** Reads a ZIP of games on a worker thread: only .jar/.jad/.kjx entries are taken, by file name only. */
	void onPicked(Uri uri) {
		if (uri == null) {
			return;
		}
		final Context ctx = f.requireContext().getApplicationContext();
		final Activity activity = f.requireActivity();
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
				if (!f.isAdded()) {
					return;
				}
				if (err != null) {
					Toast.makeText(activity, f.getString(R.string.error) + ": " + err, Toast.LENGTH_LONG).show();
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
			Toast.makeText(f.requireActivity(), "Không thấy game (.jar, .jad, .kjx) trong file ZIP", Toast.LENGTH_LONG).show();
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
		new AlertDialog.Builder(f.requireActivity())
				.setTitle("Chọn game trong ZIP")
				.setItems(names, (d, which) -> installZipGame(games.get(which)))
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void installZipGame(java.io.File file) {
		InstallerDialog.newInstance(Uri.fromFile(file)).show(f.getParentFragmentManager(), "installer");
	}
}
