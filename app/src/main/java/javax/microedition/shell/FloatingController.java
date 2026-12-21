/*
 *  Che779 Emulator - bong bóng hợp nhất: bong bóng điều khiển <-> cửa sổ game nổi.
 *  Giấy phép Apache License 2.0 (cùng giấy phép J2ME Loader).
 */
package javax.microedition.shell;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import ru.playsoftware.j2meloader.R;

/**
 * Chạy trong tiến trình :midlet. Hiện khi màn hình game ở nền để
 * game vẫn chạy và có thể xem, điều khiển trong cửa sổ nhỏ.
 */
final class FloatingController {
	interface Callbacks {
		/** Đưa màn hình game đầy đủ trở lại. */
		void onDock();

		void onSyncDialog();

		void onProxy();

		void onRestart();

		void onPickTab();

		/** Nút "*" (chuyển tab của các game đã gộp). */
		void onStar();

		/** Tab trước (-1) / tab sau (+1). */
		void onCycle(int delta);

		/** Bật/tắt đồng bộ phím (mọi tab cùng game); trả về trạng thái mới. */
		boolean onToggleSync();

		boolean isSync();

		/** Phím từ bàn phím của cửa sổ nổi. */
		void onKeys(int[] codes, boolean down);

		/** Hide level changed (0 OFF, 1 SOFT, 2 STEALTH, 3 NINJA). */
		void onHideLevel(int level);

		/** Bong bóng được chạm khi ứng dụng còn trên màn hình: chuyển game vào cửa sổ nổi. */
		void onMinimize();

		/** Rộng / cao của màn hình game (0.75 khi chưa biết). */
		float aspect();

		boolean fillFloat();

		/** Đóng game của cửa sổ này (tôn trọng khoá tab). */
		default void onCloseSession() {
		}
	}

	private static FloatingController instance;
	private static final java.util.Map<Integer, FloatingController> EXTRA = new java.util.HashMap<>();
	private static final java.util.Map<Integer, Callbacks> EXTRA_CB = new java.util.HashMap<>();
	/** Chế độ nhiều cửa sổ: mỗi game một cửa sổ nổi riêng. */
	private static boolean multi;

	static FloatingController get(Context context) {
		if (instance == null) {
			instance = new FloatingController(context.getApplicationContext(), 0);
		}
		return instance;
	}

	/** Cửa sổ nổi phụ số {@code key} (từ 1); không có bong bóng riêng. */
	static FloatingController window(Context context, int key) {
		FloatingController f = EXTRA.get(key);
		if (f == null) {
			f = new FloatingController(context.getApplicationContext(), key);
			EXTRA.put(key, f);
		}
		return f;
	}

	static void setMulti(boolean on) {
		multi = on;
	}

	/** Đặt các cửa sổ phụ sẽ hiện cùng cửa sổ chính; rỗng là tắt. Cửa sổ thừa bị ẩn. */
	static void setExtras(java.util.Map<Integer, Callbacks> cbs) {
		for (java.util.Map.Entry<Integer, FloatingController> e : new java.util.ArrayList<>(EXTRA.entrySet())) {
			if (!cbs.containsKey(e.getKey())) {
				e.getValue().hide();
			}
		}
		EXTRA_CB.clear();
		EXTRA_CB.putAll(cbs);
		if (instance != null && instance.window != null) {
			instance.showExtras();
		}
	}

	/** Bong bóng kèm chấm tròn ghi số phiên đang chạy ở góc phải dưới. */
	private static final class BadgeDrawable extends android.graphics.drawable.Drawable {
		private final android.graphics.drawable.Drawable base;
		private final int count;
		private final float density;
		private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
		private final android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
		private final android.graphics.Paint txt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

		BadgeDrawable(android.graphics.drawable.Drawable base, int count, float density) {
			this.base = base;
			this.count = count;
			this.density = density;
			fill.setColor(0xFF243630);
			ring.setColor(0xFF9CC5B5);
			ring.setStyle(android.graphics.Paint.Style.STROKE);
			ring.setStrokeWidth(2 * density);
			txt.setColor(0xFF9CC5B5);
			txt.setTextAlign(android.graphics.Paint.Align.CENTER);
			txt.setFakeBoldText(true);
		}

		@Override
		protected void onBoundsChange(android.graphics.Rect b) {
			base.setBounds(b);
		}

		@Override
		public void draw(android.graphics.Canvas c) {
			base.draw(c);
			if (count <= 0) {
				return;
			}
			android.graphics.Rect b = getBounds();
			float r = Math.max(9 * density, b.width() * 0.2f);
			float cx = b.right - r;
			float cy = b.bottom - r;
			c.drawCircle(cx, cy, r, fill);
			c.drawCircle(cx, cy, r, ring);
			txt.setTextSize(r * 1.15f);
			c.drawText(String.valueOf(count), cx, cy + r * 0.4f, txt);
		}

		@Override
		public void setAlpha(int a) {
			base.setAlpha(a);
		}

		@Override
		public void setColorFilter(android.graphics.ColorFilter f) {
			base.setColorFilter(f);
		}

		@Override
		public int getOpacity() {
			return android.graphics.PixelFormat.TRANSLUCENT;
		}
	}

	private void showExtras() {
		if (key != 0) {
			return;
		}
		for (java.util.Map.Entry<Integer, Callbacks> e : EXTRA_CB.entrySet()) {
			FloatingController f = window(ctx, e.getKey());
			f.callbacks = e.getValue();
			if (!f.showing) {
				f.showing = true;
				f.expanded = true;
				f.showWindow();
			}
		}
	}

	private void hideExtras() {
		if (key != 0) {
			return;
		}
		for (FloatingController f : new java.util.ArrayList<>(EXTRA.values())) {
			f.hide();
		}
	}

	static boolean canDraw(Context c) {
		return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(c);
	}

	private static final String K_BX = "bubble_x", K_BY = "bubble_y";
	private final int key;
	private final String K_W, K_H, K_X, K_Y;

	private final Context ctx;
	private final WindowManager wm;
	private final SharedPreferences sp;
	private final float density;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final FrameLayout host;
	private Callbacks callbacks;
	private ImageView bubble;
	private WindowManager.LayoutParams bubbleLp;
	private FrameLayout window;
	private WindowManager.LayoutParams windowLp;
	private TextView label;
	private boolean showing;
	private boolean expanded;
	/** Bong bóng hiện khi game đang trên màn hình (chỉ có menu và cửa sổ nổi). */
	private boolean inApp;
	private boolean longFired;
	/** Ẩn bong bóng khi giao diện chính của ứng dụng đang ở phía trước. */
	private final Runnable frontPoll = new Runnable() {
		@Override
		public void run() {
			if (bubble == null) {
				return;
			}
			boolean front = UiFront.isFront(ctx);
			int want = front ? View.GONE : View.VISIBLE;
			if (bubble.getVisibility() != want) {
				bubble.setVisibility(want);
			}
			handler.postDelayed(this, 1000);
		}
	};

	private FloatingController(Context c, int key) {
		this.key = key;
		String sfx = key == 0 ? "" : "_" + key;
		K_W = "float_w" + sfx;
		K_H = "float_h" + sfx;
		K_X = "float_x" + sfx;
		K_Y = "float_y" + sfx;
		ctx = c;
		wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
		sp = PreferenceManager.getDefaultSharedPreferences(c);
		density = c.getResources().getDisplayMetrics().density;
		host = new FrameLayout(c);
		host.setBackgroundColor(Color.BLACK);
	}

	ViewGroup host() {
		return host;
	}

	boolean isShowing() {
		return showing;
	}

	private int dp(int v) {
		return (int) (v * density + 0.5f);
	}

	private int overlayType() {
		return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
				? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
				: WindowManager.LayoutParams.TYPE_PHONE;
	}

	private WindowManager.LayoutParams params(int w, int h, int x, int y) {
		WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h, overlayType(),
				WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
				PixelFormat.TRANSLUCENT);
		lp.gravity = Gravity.TOP | Gravity.START;
		lp.x = x;
		lp.y = y;
		return lp;
	}

	/** Hiện bong bóng (hoặc cửa sổ, nếu trước đó đang mở). */
	void show(Callbacks cb) {
		callbacks = cb;
		if (showing && inApp) {
			hide();
		}
		if (showing) {
			return;
		}
		inApp = false;
		showing = true;
		if (expanded) {
			showWindow();
		} else {
			showBubble();
		}
		applyHide();
	}

	/** Chỉ hiện bong bóng khi game đang trên màn hình; chạm vào sẽ chuyển game sang cửa sổ nổi. */
	void showInApp(Callbacks cb) {
		callbacks = cb;
		if (showing) {
			return;
		}
		inApp = true;
		showing = true;
		expanded = false;
		showBubble();
		applyHide();
	}

	boolean isInApp() {
		return showing && inApp;
	}

	void hide() {
		if (!showing) {
			return;
		}
		showing = false;
		inApp = false;
		hideMenu();
		removeBubble();
		removeWindow();
		hideExtras();
	}

	void setCallbacks(Callbacks cb) {
		callbacks = cb;
	}

	void setLabel(String text) {
		if (label != null) {
			label.setText(text);
		}
	}

	// ---------------------------------------------------------------- bubble

	@SuppressLint("ClickableViewAccessibility")
	private void showBubble() {
		if (key != 0) {
			hide();
			return;
		}
		expanded = false;
		hideExtras();
		removeWindow();
		if (bubble != null) {
			return;
		}
		bubble = new ImageView(ctx);
		bubble.setImageDrawable(new BadgeDrawable(ctx.getResources().getDrawable(R.drawable.che779_bubble),
				TaskCore.STORE.snapshot().size(), density));
		bubble.setScaleType(ImageView.ScaleType.FIT_CENTER);
		int size = baseSize();
		bubbleLp = params(size, size, sp.getInt(K_BX, dp(8)), sp.getInt(K_BY, dp(200)));
		final int slop = dp(8);
		final Runnable longPress = () -> {
			longFired = true;
			showMenu();
		};
		bubble.setOnTouchListener(new View.OnTouchListener() {
			float downX, downY;
			int startX, startY;
			boolean moved;

			@Override
			public boolean onTouch(View v, MotionEvent e) {
				switch (e.getActionMasked()) {
					case MotionEvent.ACTION_DOWN:
						downX = e.getRawX();
						downY = e.getRawY();
						startX = bubbleLp.x;
						startY = bubbleLp.y;
						moved = false;
						longFired = false;
						handler.postDelayed(longPress, 700);
						return true;
					case MotionEvent.ACTION_MOVE:
						float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
						if (!moved && Math.abs(dx) + Math.abs(dy) > slop) {
							moved = true;
							handler.removeCallbacks(longPress);
						}
						if (moved) {
							bubbleLp.x = startX + (int) dx;
							bubbleLp.y = startY + (int) dy;
							wm.updateViewLayout(bubble, bubbleLp);
							showDropTarget();
							dropHot = overDropTarget();
							dropView.setAlpha(dropHot ? 1f : 0.6f);
						}
						return true;
					case MotionEvent.ACTION_UP:
						handler.removeCallbacks(longPress);
						if (longFired) {
							// nhấn giữ chỉ mở menu, không được tính thêm là một lần chạm
							longFired = false;
							return true;
						}
						if (moved) {
							boolean drop = overDropTarget();
							removeDropTarget();
							if (drop) {
								// thả vào nút X: đóng bong bóng
								sp.edit().putBoolean("pref_bubble_enabled", false).apply();
								hide();
								return true;
							}
							sp.edit().putInt(K_BX, bubbleLp.x).putInt(K_BY, bubbleLp.y).apply();
						} else if (inApp) {
							// ứng dụng đang trên màn hình: chạm một lần để chuyển game vào cửa sổ nổi
							if (callbacks != null) {
								callbacks.onMinimize();
							}
						} else if (pendingTap != null) {
							// chạm đúp: đưa ứng dụng đầy đủ trở lại
							handler.removeCallbacks(pendingTap);
							pendingTap = null;
							if (callbacks != null) {
								callbacks.onDock();
							}
						} else {
							pendingTap = () -> {
								pendingTap = null;
								showWindow();
							};
							handler.postDelayed(pendingTap, 280);
						}
						return true;
					case MotionEvent.ACTION_CANCEL:
						handler.removeCallbacks(longPress);
						removeDropTarget();
						return true;
				}
				return false;
			}
		});
		try {
			wm.addView(bubble, bubbleLp);
			handler.removeCallbacks(frontPoll);
			handler.post(frontPoll);
			bubble.animate().scaleX(1.07f).scaleY(1.07f).setDuration(1400)
					.withEndAction(new Runnable() {
						boolean up;

						@Override
						public void run() {
							if (bubble == null) {
								return;
							}
							up = !up;
							float v = up ? 1f : 1.07f;
							bubble.animate().scaleX(v).scaleY(v).setDuration(1400).withEndAction(this);
						}
					});
			applyHide();
		} catch (Exception e) {
			e.printStackTrace();
			bubble = null;
			showing = false;
			expanded = false;
		}
	}

	private Runnable pendingTap;
	private TextView dropView;
	private boolean dropHot;

	private void showDropTarget() {
		if (dropView != null) {
			return;
		}
		dropView = new TextView(ctx);
		dropView.setText("\u2715");
		dropView.setTextColor(Color.WHITE);
		dropView.setTextSize(24);
		dropView.setGravity(Gravity.CENTER);
		android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
		bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
		bg.setColor(0xCCB07878);
		dropView.setBackground(bg);
		DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
		int size = dp(64);
		WindowManager.LayoutParams lp = params(size, size, (dm.widthPixels - size) / 2,
				dm.heightPixels - size - dp(48));
		try {
			wm.addView(dropView, lp);
		} catch (Exception e) {
			dropView = null;
		}
	}

	private boolean overDropTarget() {
		if (dropView == null || bubble == null) {
			return false;
		}
		DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
		int cx = bubbleLp.x + bubbleLp.width / 2, cy = bubbleLp.y + bubbleLp.height / 2;
		int tx = dm.widthPixels / 2, ty = dm.heightPixels - dp(48) - dp(32);
		int r = dp(40); // vùng thả nhỏ hơn để vuốt gần đáy không vô tình tắt bong bóng
		return (cx - tx) * (cx - tx) + (cy - ty) * (cy - ty) < r * r;
	}

	private void removeDropTarget() {
		if (dropView != null) {
			try {
				wm.removeView(dropView);
			} catch (Exception ignored) {
			}
			dropView = null;
		}
	}

	static final String[] HIDE_NAMES = {"OFF", "SOFT", "STEALTH", "NINJA"};

	private int baseSize() {
		return dp(Math.max(32, Math.min(96, sp.getInt("pref_bubble_size", 56))));
	}

	private float baseAlpha() {
		return Math.max(0.2f, Math.min(1f, sp.getInt("pref_bubble_alpha", 85) / 100f));
	}

	int hideLevel() {
		try {
			return Integer.parseInt(sp.getString("pref_hide_level", "0"));
		} catch (Exception e) {
			return 0;
		}
	}

	/** SOFT: ẩn khỏi danh sách gần đây. STEALTH: bong bóng nhỏ và mờ. NINJA: bong bóng gần như vô hình. */
	void applyHide() {
		int level = hideLevel();
		if (callbacks != null) {
			callbacks.onHideLevel(level);
		}
		if (bubble == null) {
			return;
		}
		int bs = baseSize();
		int size = level == 2 ? bs * 3 / 4 : level == 3 ? bs * 4 / 7 : bs;
		bubble.setAlpha(level == 2 ? 0.4f : level == 3 ? 0.08f : baseAlpha());
		bubbleLp.width = size;
		bubbleLp.height = size;
		try {
			wm.updateViewLayout(bubble, bubbleLp);
		} catch (Exception ignored) {
		}
	}

	private View menu;

	private void hideMenu() {
		if (menu != null) {
			try {
				wm.removeView(menu);
			} catch (Exception ignored) {
			}
			menu = null;
		}
	}

	private void menuItem(LinearLayout col, String text, Runnable action) {
		TextView t = new TextView(ctx);
		t.setText(text);
		t.setTextColor(0xFFD8DDE2);
		t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
		t.setPadding(dp(16), dp(10), dp(16), dp(10));
		t.setOnClickListener(v -> {
			hideMenu();
			action.run();
		});
		col.addView(t);
	}

	@SuppressLint("ClickableViewAccessibility")
	private void showMenu() {
		hideMenu();
		if (bubble == null) {
			return;
		}
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
		cardBg.setColor(0xF51B1F23);
		cardBg.setCornerRadius(dp(18));
		cardBg.setStroke(dp(1), 0xFF2D343B);
		col.setBackground(cardBg);
		col.setPadding(0, dp(6), 0, dp(6));
		java.util.List<com.che779.core.SessionInfo> infos = TaskCore.STORE.snapshot();
		TextView hint = new TextView(ctx);
		hint.setText(infos.size() + " PHIÊN ĐANG CHẠY");
		hint.setTextColor(0xFF8B949C);
		hint.setLetterSpacing(0.08f);
		hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
		hint.setPadding(dp(16), dp(8), dp(16), dp(4));
		col.addView(hint);
		for (final com.che779.core.SessionInfo si : infos) {
			String st = si.state.label;
			long mins = Math.max(0, android.os.SystemClock.elapsedRealtime() - si.startedAt) / 60000;
			menuItem(col, si.name + "\n" + st + (si.online ? " · Online" : "") + " · " + mins + " phút", () ->
					RunningTasks.openTab(ctx, IsoSlots.current(), si.id));
		}
		menuItem(col, "\u2302  Về trang chủ", () -> RunningTasks.goHome(ctx));
		menuItem(col, "Mở lại app", () -> {
			if (callbacks != null) {
				callbacks.onDock();
			}
		});
		menuItem(col, "\u2715  Đóng tất cả (trừ tab đã khoá)", () -> {
			for (com.che779.core.SessionInfo si : TaskCore.STORE.snapshot()) {
				if (!si.locked) {
					RunningTasks.requestClose(ctx, IsoSlots.current(), si.id);
				}
			}
		});
		String[] treoNames = {"Treo: Vẽ bình thường", "Treo: Vẽ 20 FPS", "Treo: Không vẽ"};
		for (int i = 0; i < 3; i++) {
			final int mode = i;
			menuItem(col, (Session.treo == i ? "✓ " : "    ") + treoNames[i], () -> Session.setTreo(mode));
		}
		menuItem(col, "Mức ẩn: " + HIDE_NAMES[hideLevel()] + " (chạm để đổi)", () -> {
			sp.edit().putInt("hide_level", (hideLevel() + 1) % 4).putString("pref_hide_level", String.valueOf((hideLevel() + 1) % 4)).apply();
			applyHide();
		});
		col.setOnTouchListener((v, e) -> {
			if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
				hideMenu();
			}
			return false;
		});
		WindowManager.LayoutParams lp = params(ViewGroup.LayoutParams.WRAP_CONTENT,
				ViewGroup.LayoutParams.WRAP_CONTENT, bubbleLp.x + bubbleLp.width, bubbleLp.y);
		lp.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
		menu = col;
		try {
			wm.addView(menu, lp);
		} catch (Exception e) {
			e.printStackTrace();
			menu = null;
		}
	}

	private void removeBubble() {
		handler.removeCallbacks(frontPoll);
		if (bubble != null) {
			try {
				wm.removeView(bubble);
			} catch (Exception ignored) {
			}
			bubble = null;
		}
	}

	// ---------------------------------------------------------------- window

	interface DragBegin {
		void down(float rawX, float rawY);
	}

	/** Độ rộng một nút trên thanh; co lại theo cửa sổ để còn một đoạn thanh trống dùng để kéo. */
	private int btnW = 34 * 3;

	/** Thanh bắt đầu kéo cửa sổ khi ngón tay di chuyển trên bất kỳ nút nào của nó. */
	private final class DragBar extends LinearLayout {
		private final DragBegin begin;
		private float dx, dy;
		private boolean dragging;

		DragBar(Context c, DragBegin begin) {
			super(c);
			this.begin = begin;
		}

		@Override
		public boolean onInterceptTouchEvent(MotionEvent e) {
			int a = e.getActionMasked();
			if (a == MotionEvent.ACTION_DOWN) {
				dx = e.getRawX();
				dy = e.getRawY();
				dragging = false;
				begin.down(dx, dy);
			} else if (a == MotionEvent.ACTION_MOVE && !dragging
					&& Math.abs(e.getRawX() - dx) + Math.abs(e.getRawY() - dy) > dp(10)) {
				dragging = true;
			}
			return dragging;
		}
	}

	private ImageView iconButton(int res, View.OnClickListener l) {
		ImageView v = Icons.view(ctx, res, Color.WHITE, 6, l);
		v.setLayoutParams(new LinearLayout.LayoutParams(btnW, dp(32)));
		return v;
	}

	private TextView button(String text, View.OnClickListener l) {
		TextView t = new TextView(ctx);
		t.setText(text);
		t.setGravity(Gravity.CENTER);
		t.setTextColor(Color.WHITE);
		t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
		t.setPadding(dp(8), 0, dp(8), 0);
		t.setOnClickListener(l);
		t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
		return t;
	}

	@SuppressLint("ClickableViewAccessibility")
	private void showWindow() {
		expanded = true;
		removeBubble();
		if (window != null) {
			return;
		}
		DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
		int base = Math.min(dm.widthPixels, dm.heightPixels);
		int w = sp.getInt(K_W, multi ? base * 11 / 20 : base * 3 / 4);
		int h = sp.getInt(K_H, w * 4 / 3);
		if (callbacks != null && callbacks.fillFloat()) {
			h = (int) (w / Math.max(0.2f, callbacks.aspect())) + dp(32);
		}
		windowLp = params(w, h, sp.getInt(K_X, dp(16) + key * dp(36)), sp.getInt(K_Y, dp(80) + key * dp(48)));
		window = new FrameLayout(ctx);
		android.graphics.drawable.GradientDrawable wbg = new android.graphics.drawable.GradientDrawable();
		wbg.setColor(0xFF14171A);
		wbg.setCornerRadius(dp(14));
		wbg.setStroke(dp(1), 0xFF9CC5B5);
		window.setBackground(wbg);
		window.setClipToOutline(true);
		window.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);

		LinearLayout column = new LinearLayout(ctx);
		column.setOrientation(LinearLayout.VERTICAL);
		btnW = Math.max(dp(22), Math.min(dp(34), (int) (w * 0.78f) / 8));
		final float[] st = new float[4];
		LinearLayout bar = new DragBar(ctx, (x, y) -> {
			st[0] = x;
			st[1] = y;
			st[2] = windowLp.x;
			st[3] = windowLp.y;
		});
		bar.setOrientation(LinearLayout.HORIZONTAL);
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setBackgroundColor(0xFF22272C);
		bar.addView(iconButton(R.drawable.tki_back, v -> {
			if (callbacks != null) {
				callbacks.onDock();
			}
		}));
		label = new TextView(ctx);
		label.setTextColor(0xFFD8DDE2);
		label.setGravity(Gravity.CENTER);
		label.setSingleLine(true);
		label.setEllipsize(android.text.TextUtils.TruncateAt.END);
		label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
		label.setOnClickListener(v -> {
			if (callbacks != null) {
				callbacks.onPickTab();
			}
		});
		label.setLayoutParams(new LinearLayout.LayoutParams(0, dp(32), 1f));
		bar.addView(label);
		bar.addView(iconButton(R.drawable.tki_keyboard, v -> toggleKeypad()));
		bar.addView(iconButton(R.drawable.tki_download, v -> showBubble()));
		bar.addView(iconButton(R.drawable.tki_close, v -> {
			if (callbacks != null) {
				callbacks.onCloseSession();
			}
		}));
		final ImageView more = iconButton(R.drawable.tki_more, null);
		more.setOnClickListener(v -> showMore(more));
		bar.addView(more);
		column.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)));
		if (host.getParent() instanceof ViewGroup) {
			((ViewGroup) host.getParent()).removeView(host);
		}
		column.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		keypadHolder = column;
		window.addView(column, new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

		TextView grip = new TextView(ctx);
		grip.setText("◢");
		grip.setTextColor(0xCCFFFFFF);
		grip.setGravity(Gravity.CENTER);
		window.addView(grip, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM | Gravity.END));

		bar.setOnTouchListener((v, e) -> {
			int act = e.getActionMasked();
			if (act == MotionEvent.ACTION_DOWN) {
				st[0] = e.getRawX();
				st[1] = e.getRawY();
				st[2] = windowLp.x;
				st[3] = windowLp.y;
			} else if (act == MotionEvent.ACTION_MOVE) {
				windowLp.x = (int) (st[2] + e.getRawX() - st[0]);
				windowLp.y = (int) (st[3] + e.getRawY() - st[1]);
				wm.updateViewLayout(window, windowLp);
			} else if (act == MotionEvent.ACTION_UP) {
				DisplayMetrics m = ctx.getResources().getDisplayMetrics();
				if (windowLp.y > m.heightPixels - dp(120)) {
					showBubble();
					return true;
				}
				sp.edit().putInt(K_X, windowLp.x).putInt(K_Y, windowLp.y).apply();
			}
			return true;
		});
		if (!dragHinted) {
			dragHinted = true;
			android.widget.Toast.makeText(ctx, "Kéo cửa sổ xuống đáy để thu thành bong bóng",
					android.widget.Toast.LENGTH_LONG).show();
		}
		grip.setOnTouchListener(new View.OnTouchListener() {
			float downX, downY;
			int startW, startH;

			@Override
			public boolean onTouch(View v, MotionEvent e) {
				if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
					downX = e.getRawX();
					downY = e.getRawY();
					startW = windowLp.width;
					startH = windowLp.height;
				} else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
					DisplayMetrics m = ctx.getResources().getDisplayMetrics();
					windowLp.width = Math.max(dp(140), Math.min(m.widthPixels, startW + (int) (e.getRawX() - downX)));
					windowLp.height = Math.max(dp(140), Math.min(m.heightPixels, startH + (int) (e.getRawY() - downY)));
					if (callbacks != null && callbacks.fillFloat()) {
						windowLp.height = Math.min(m.heightPixels,
								(int) (windowLp.width / Math.max(0.2f, callbacks.aspect())) + dp(32));
					}
					wm.updateViewLayout(window, windowLp);
				} else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
					sp.edit().putInt(K_W, windowLp.width).putInt(K_H, windowLp.height).apply();
				}
				return true;
			}
		});
		try {
			wm.addView(window, windowLp);
			showExtras();
		} catch (Exception e) {
			e.printStackTrace();
			window = null;
			// Cửa sổ chưa được gắn vào. Giữ các nút điều khiển nổi còn dùng được
			// thay vì để game không còn cửa sổ lẫn bong bóng.
			showing = true;
			expanded = false;
			showBubble();
		}
	}

	private void showMore(View anchor) {
		android.widget.PopupMenu pm = new android.widget.PopupMenu(ctx, anchor);
		android.view.Menu m = pm.getMenu();
		if (!multi) {
			m.add(0, 1, 0, "Tab trước");
			m.add(0, 2, 1, "Tab sau");
		}
		m.add(0, 3, 2, "Phím *");
		m.add(0, 4, 3, "Proxy cho tab");
		m.add(0, 5, 4, "Đồng bộ phím");
		m.add(0, 6, 5, "Khởi động lại");
		pm.setOnMenuItemClickListener(it -> {
			if (callbacks == null) {
				return true;
			}
			switch (it.getItemId()) {
				case 1:
					callbacks.onCycle(-1);
					break;
				case 2:
					callbacks.onCycle(1);
					break;
				case 3:
					callbacks.onKeys(new int[]{javax.microedition.lcdui.Canvas.KEY_STAR}, true);
					callbacks.onKeys(new int[]{javax.microedition.lcdui.Canvas.KEY_STAR}, false);
					break;
				case 4:
					callbacks.onProxy();
					break;
				case 5:
					callbacks.onSyncDialog();
					break;
				default:
					callbacks.onRestart();
					break;
			}
			return true;
		});
		try {
			pm.show();
		} catch (Exception ignored) {
		}
	}

	private static boolean dragHinted;
	private LinearLayout keypadHolder;
	private View keypadView;

	private void toggleKeypad() {
		if (keypadHolder == null) {
			return;
		}
		if (keypadView != null) {
			keypadHolder.removeView(keypadView);
			keypadView = null;
			return;
		}
		keypadView = KeypadFactory.create(ctx, KeypadFactory.type(ctx), 34, 15, new KeypadView.Sink() {
			@Override
			public void key(int[] codes, boolean down) {
				if (callbacks != null) {
					callbacks.onKeys(codes, down);
				}
			}

			@Override
			public void close() {
				toggleKeypad();
			}
		}, () -> {
			if (keypadHolder != null && keypadView != null) {
				keypadHolder.removeView(keypadView);
				keypadView = null;
				toggleKeypad();
			}
		});
		keypadHolder.addView(keypadView, new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
	}

	private void cycle(int d) {
		if (callbacks != null) {
			callbacks.onCycle(d);
		}
	}

	private void removeWindow() {
		if (window != null) {
			try {
				wm.removeView(window);
			} catch (Exception ignored) {
			}
			// giữ vùng chứa nội dung để lần hiện sau dùng lại
			if (host.getParent() instanceof ViewGroup) {
				((ViewGroup) host.getParent()).removeView(host);
			}
			window = null;
			label = null;
			keypadHolder = null;
			keypadView = null;
		}
	}
}
