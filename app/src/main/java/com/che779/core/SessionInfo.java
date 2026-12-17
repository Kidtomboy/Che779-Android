/*
 *  Che779 Android - lõi điều phối phiên.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package com.che779.core;

/** Ảnh chụp bất biến của một phiên; giao diện chỉ đọc cái này. */
public final class SessionInfo {
	public final int id;
	public final String name;
	public final String appPath;
	public final long startedAt;
	public final SessionState state;
	public final boolean locked;
	/** Game đã mở kết nối mạng (online). */
	public final boolean online;

	public SessionInfo(int id, String name, String appPath, long startedAt, SessionState state, boolean locked, boolean online) {
		this.id = id;
		this.name = name == null ? "" : name;
		this.appPath = appPath == null ? "" : appPath;
		this.startedAt = startedAt;
		this.state = state;
		this.locked = locked;
		this.online = online;
	}

	public long elapsedMs(long now) {
		return Math.max(0, now - startedAt);
	}

	@Override
	public String toString() {
		return "#" + id + " " + name + " [" + state + (locked ? ",khóa" : "") + (online ? ",online" : "") + "]";
	}
}
