/*
 *  Che779 Android - đo RAM và CPU của các tiến trình game, và tình trạng bộ nhớ của máy.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.app.ActivityManager;
import android.content.Context;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResourceMeter {
	/** Một tiến trình game (hoặc nhóm tab dùng chung một tiến trình). */
	public static final class Proc {
		public String name;
		public int pid;
		public long pssKb;
		public int cpuPercent;
	}

	public static final class Reading {
		public final java.util.ArrayList<Proc> procs = new java.util.ArrayList<>();
		public long availKb;
		public long totalKb;
		public boolean low;

		public long gameKb() {
			long s = 0;
			for (Proc p : procs) {
				s += p.pssKb;
			}
			return s;
		}

		public int gameCpu() {
			int s = 0;
			for (Proc p : procs) {
				s += p.cpuPercent;
			}
			return s;
		}

		/** Máy còn dưới 12% bộ nhớ hoặc hệ thống báo thấp: nên đóng bớt tab. */
		public boolean warn() {
			return low || totalKb > 0 && availKb * 100 / totalKb < 12;
		}
	}

	private static final Map<Integer, long[]> LAST = new HashMap<>(); // pid -> {cpuTicks, uptimeMs}

	private ResourceMeter() {
	}

	/** Lấy số liệu hiện tại. Gọi từ luồng giao diện của tiến trình chính, vài giây một lần là đủ. */
	public static synchronized Reading read(Context c) {
		Reading r = new Reading();
		try {
			ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
			if (am == null) {
				return r;
			}
			ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
			am.getMemoryInfo(mi);
			r.availKb = mi.availMem / 1024;
			r.totalKb = mi.totalMem / 1024;
			r.low = mi.lowMemory;
			List<ActivityManager.RunningAppProcessInfo> ps = am.getRunningAppProcesses();
			if (ps == null) {
				return r;
			}
			String pkg = c.getPackageName();
			java.util.ArrayList<Integer> pids = new java.util.ArrayList<>();
			java.util.ArrayList<String> names = new java.util.ArrayList<>();
			for (ActivityManager.RunningAppProcessInfo p : ps) {
				if (p.processName != null && p.processName.startsWith(pkg + ":midlet")) {
					pids.add(p.pid);
					names.add(p.processName.substring(pkg.length()));
				}
			}
			if (pids.isEmpty()) {
				return r;
			}
			int[] arr = new int[pids.size()];
			for (int i = 0; i < arr.length; i++) {
				arr[i] = pids.get(i);
			}
			android.os.Debug.MemoryInfo[] mem = am.getProcessMemoryInfo(arr);
			for (int i = 0; i < arr.length; i++) {
				Proc p = new Proc();
				p.pid = arr[i];
				p.name = names.get(i);
				p.pssKb = mem != null && i < mem.length ? mem[i].getTotalPss() : 0;
				p.cpuPercent = cpu(arr[i]);
				r.procs.add(p);
			}
		} catch (Throwable ignored) {
		}
		return r;
	}

	/** Phần trăm một nhân CPU tiến trình dùng kể từ lần đo trước (0 ở lần đầu hoặc khi không đọc được). */
	private static int cpu(int pid) {
		try (BufferedReader br = new BufferedReader(new FileReader("/proc/" + pid + "/stat"))) {
			String line = br.readLine();
			if (line == null) {
				return 0;
			}
			int close = line.lastIndexOf(')');
			String[] f = line.substring(close + 2).split(" ");
			long ticks = Long.parseLong(f[11]) + Long.parseLong(f[12]); // utime + stime
			long now = android.os.SystemClock.elapsedRealtime();
			long[] prev = LAST.get(pid);
			LAST.put(pid, new long[]{ticks, now});
			if (prev == null || now <= prev[1]) {
				return 0;
			}
			double hz = 100.0; // CLK_TCK thông thường trên Android
			double cpuMs = (ticks - prev[0]) * 1000.0 / hz;
			return (int) Math.max(0, Math.min(800, Math.round(cpuMs * 100.0 / (now - prev[1]))));
		} catch (Throwable e) {
			return 0;
		}
	}

	public static String mb(long kb) {
		return kb >= 1048576 ? String.format(java.util.Locale.US, "%.1f GB", kb / 1048576.0)
				: (kb / 1024) + " MB";
	}
}
