/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Nguồn sự thật duy nhất về danh sách phiên. Giao diện, thông báo và bong bóng đều đọc từ đây.
 * Mọi thay đổi trạng thái đi qua {@link #transition} và bị chặn nếu sai sơ đồ vòng đời.
 */
public final class SessionStore {
	/** Số lần mở lại tối đa sau lỗi. */
	public static final int MAX_REOPEN = 5;

	public interface Listener {
		/** Gọi sau mỗi thay đổi, ngoài khoá; danh sách đã sắp theo thời gian mở. */
		void onChanged(List<SessionInfo> snapshot);
	}

	private static final class Entry {
		final int id;
		final String appPath;
		final long startedAt;
		String name;
		SessionState state = SessionState.OPENING;
		boolean locked;
		boolean online;
		int reopened;

		Entry(int id, String name, String appPath, long startedAt) {
			this.id = id;
			this.name = name == null ? "" : name;
			this.appPath = appPath;
			this.startedAt = startedAt;
		}

		SessionInfo info() {
			return new SessionInfo(id, name, appPath, startedAt, state, locked, online);
		}
	}

	private final Object lock = new Object();
	private final Map<Integer, Entry> entries = new HashMap<>();
	private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
	private long version;

	public void addListener(Listener l) {
		if (l != null) {
			listeners.addIfAbsent(l);
		}
	}

	public void removeListener(Listener l) {
		listeners.remove(l);
	}

	/** Thêm phiên mới ở trạng thái Đang mở. Trả về null nếu id đã tồn tại. */
	public SessionInfo add(int id, String name, String appPath, long startedAt) {
		SessionInfo r;
		synchronized (lock) {
			if (entries.containsKey(id)) {
				return null;
			}
			Entry e = new Entry(id, name, appPath, startedAt);
			entries.put(id, e);
			r = e.info();
		}
		changed();
		return r;
	}

	/**
	 * Chuyển trạng thái. Trả về false (không đổi gì) nếu phiên không tồn tại, chuyển sai sơ đồ,
	 * hoặc mở lại quá {@link #MAX_REOPEN} lần.
	 */
	public boolean transition(int id, SessionState to) {
		synchronized (lock) {
			Entry e = entries.get(id);
			if (e == null || !e.state.canGoTo(to)) {
				return false;
			}
			if (to == SessionState.OPENING) {
				if (e.reopened >= MAX_REOPEN) {
					return false;
				}
				e.reopened++;
			} else if (to == SessionState.RUNNING && e.state == SessionState.OPENING) {
				e.reopened = 0;
			}
			e.state = to;
		}
		changed();
		return true;
	}

	/** Gỡ hẳn khỏi danh sách (sau khi đã Đã đóng, hoặc dọn phiên mồ côi). */
	public boolean remove(int id) {
		synchronized (lock) {
			if (entries.remove(id) == null) {
				return false;
			}
		}
		changed();
		return true;
	}

	public boolean setLocked(int id, boolean v) {
		synchronized (lock) {
			Entry e = entries.get(id);
			if (e == null || e.locked == v) {
				return false;
			}
			e.locked = v;
		}
		changed();
		return true;
	}

	public boolean setOnline(int id, boolean v) {
		synchronized (lock) {
			Entry e = entries.get(id);
			if (e == null || e.online == v) {
				return false;
			}
			e.online = v;
		}
		changed();
		return true;
	}

	public boolean setName(int id, String name) {
		String n = name == null ? "" : name;
		synchronized (lock) {
			Entry e = entries.get(id);
			if (e == null || e.name.equals(n)) {
				return false;
			}
			e.name = n;
		}
		changed();
		return true;
	}

	public SessionInfo get(int id) {
		synchronized (lock) {
			Entry e = entries.get(id);
			return e == null ? null : e.info();
		}
	}

	public int count() {
		synchronized (lock) {
			return entries.size();
		}
	}

	/** Số phiên còn sống (không tính Đang đóng, Đã đóng, Lỗi). */
	public int liveCount() {
		int n = 0;
		for (SessionInfo i : snapshot()) {
			if (i.state.isLive()) {
				n++;
			}
		}
		return n;
	}

	public long version() {
		synchronized (lock) {
			return version;
		}
	}

	public List<SessionInfo> snapshot() {
		List<SessionInfo> out;
		synchronized (lock) {
			out = new ArrayList<>(entries.size());
			for (Entry e : entries.values()) {
				out.add(e.info());
			}
		}
		Collections.sort(out, new Comparator<SessionInfo>() {
			@Override
			public int compare(SessionInfo a, SessionInfo b) {
				int c = Long.compare(a.startedAt, b.startedAt);
				return c != 0 ? c : Integer.compare(a.id, b.id);
			}
		});
		return Collections.unmodifiableList(out);
	}

	/** Xoá sạch (dùng khi tiến trình game kết thúc). */
	public void clear() {
		synchronized (lock) {
			if (entries.isEmpty()) {
				return;
			}
			entries.clear();
		}
		changed();
	}

	private void changed() {
		List<SessionInfo> snap;
		synchronized (lock) {
			version++;
		}
		if (listeners.isEmpty()) {
			return;
		}
		snap = snapshot();
		for (Listener l : listeners) {
			try {
				l.onChanged(snap);
			} catch (RuntimeException ignored) {
			}
		}
	}
}
