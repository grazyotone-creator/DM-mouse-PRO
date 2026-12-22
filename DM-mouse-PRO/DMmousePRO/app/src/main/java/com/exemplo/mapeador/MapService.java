package com.exemplo.mapeador;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Point;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import java.util.*;

public class MapService extends AccessibilityService {
    static final float SENS = 1.0f; // sensibilidade da câmera

    static class Finger {
        float x, y, tx, ty;
        boolean release;
        GestureDescription.StrokeDescription stroke;
        Finger(float x, float y) { this.x = tx = x; this.y = ty = y; }
    }

    final Map<String, Finger> fingers = new LinkedHashMap<>();
    final Set<Integer> wasd = new HashSet<>();
    final Handler handler = new Handler(Looper.getMainLooper());
    WindowManager wm;
    SharedPreferences prefs;
    Button button;
    View editor, capture;
    boolean busy, inGame;
    float px = -1, py = -1;
    int idle;

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("map2", MODE_PRIVATE);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        String p = String.valueOf(e.getPackageName());
        if (p.equals(getPackageName()) && !String.valueOf(e.getClassName()).endsWith("MainActivity")) return;
        if (p.equals("com.android.systemui") || p.contains("inputmethod")) return;
        inGame = p.equals("com.dts.freefireth") || p.equals("com.dts.freefiremax");
        if (inGame) showButton();
        else { unlock(); closeEditor(); if (button != null) { wm.removeView(button); button = null; } }
    }

    @Override public void onInterrupt() { releaseAll(); }

    WindowManager.LayoutParams params(int size, int flags) {
        return new WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, -3);
    }

    void showButton() {
        if (button != null) return;
        button = new Button(this);
        button.setText("MAPEAR");
        button.setFocusable(false);
        button.setOnClickListener(v -> { if (editor == null) openEditor(); else closeEditor(); });
        WindowManager.LayoutParams p = params(-2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        p.gravity = Gravity.TOP | Gravity.START;
        wm.addView(button, p);
    }

    void openEditor() {
        unlock();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x99000000);
        TextView info = new TextView(this);
        info.setTextColor(-1);
        info.setGravity(Gravity.CENTER);
        info.setText("Toque num botão do jogo e aperte a tecla ou clique com o mouse.\nPara andar e mirar: toque no local e use os botões abaixo.");
        root.addView(info, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(this);
        add(bar, "É O JOYSTICK", () -> save("JOY"));
        add(bar, "É A CÂMERA", () -> save("CAM"));
        add(bar, "LIMPAR", () -> prefs.edit().clear().apply());
        add(bar, "FECHAR", this::closeEditor);
        root.addView(bar, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        info.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
            if (e.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE) {
                save((e.getButtonState() & MotionEvent.BUTTON_SECONDARY) != 0 ? "M2" : "M1");
            } else {
                px = e.getRawX(); py = e.getRawY();
                info.setText("Ponto marcado. Aperte a tecla ou clique com o mouse.");
            }
            return true;
        });
        editor = root;
        wm.addView(editor, params(-1, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN));
    }

    void add(LinearLayout bar, String t, Runnable r) {
        Button b = new Button(this);
        b.setText(t);
        b.setOnClickListener(v -> r.run());
        bar.addView(b);
    }

    void save(String key) {
        if (px < 0) { toast("Primeiro toque na posição com o dedo"); return; }
        prefs.edit().putString(key, px + "," + py).apply();
        px = py = -1;
        toast(key + " salvo");
    }

    void closeEditor() {
        if (editor != null) wm.removeView(editor);
        editor = null;
        px = py = -1;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---- mouse travado ----
    void lock() {
        closeEditor();
        capture = new View(this) {
            @Override public void onWindowFocusChanged(boolean focus) {
                super.onWindowFocusChanged(focus);
                if (focus) { requestFocus(); requestPointerCapture(); }
            }
            @Override public boolean onCapturedPointerEvent(MotionEvent e) {
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_BUTTON_PRESS || action == MotionEvent.ACTION_BUTTON_RELEASE) {
                    String k = e.getActionButton() == MotionEvent.BUTTON_SECONDARY ? "M2" : "M1";
                    if (action == MotionEvent.ACTION_BUTTON_PRESS) press(k); else release(k);
                } else if (action == MotionEvent.ACTION_MOVE) look(e.getX() * SENS, e.getY() * SENS);
                return true;
            }
        };
        capture.setFocusable(true);
        capture.setFocusableInTouchMode(true);
        wm.addView(capture, params(1, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL));
        toast("Mouse travado (F1 destrava)");
    }

    void unlock() {
        if (capture == null) return;
        capture.releasePointerCapture();
        wm.removeView(capture);
        capture = null;
        releaseAll();
    }

    // ---- teclas ----
    @Override protected boolean onKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = down && e.getRepeatCount() == 0;
        if (!inGame) return false;
        if (code == KeyEvent.KEYCODE_F1) {
            if (first) { if (capture == null) lock(); else { unlock(); toast("Mouse destravado"); } }
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_HOME
            || code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        String name = KeyEvent.keyCodeToString(code);
        if (editor != null) { if (first) save(name); return true; }
        if (code == KeyEvent.KEYCODE_W || code == KeyEvent.KEYCODE_A
            || code == KeyEvent.KEYCODE_S || code == KeyEvent.KEYCODE_D) {
            if (down) wasd.add(code); else wasd.remove(code);
            walk();
            return true;
        }
        if (!prefs.contains(name)) return false;
        if (first) press(name); else if (!down) release(name);
        return true;
    }

    float[] point(String key) {
        String v = prefs.getString(key, null);
        if (v == null) return null;
        String[] a = v.split(",");
        return new float[]{Float.parseFloat(a[0]), Float.parseFloat(a[1])};
    }

    int height() {
        Point p = new Point();
        wm.getDefaultDisplay().getRealSize(p);
        return Math.min(p.x, p.y);
    }

    void press(String key) {
        float[] p = point(key);
        if (p == null) return;
        fingers.put(key, new Finger(p[0], p[1]));
        pump();
    }

    void release(String key) {
        Finger f = fingers.get(key);
        if (f != null) f.release = true;
        pump();
    }

    void walk() {
        float[] c = point("JOY");
        if (c == null) return;
        int dx = (wasd.contains(KeyEvent.KEYCODE_D) ? 1 : 0) - (wasd.contains(KeyEvent.KEYCODE_A) ? 1 : 0);
        int dy = (wasd.contains(KeyEvent.KEYCODE_S) ? 1 : 0) - (wasd.contains(KeyEvent.KEYCODE_W) ? 1 : 0);
        if (dx == 0 && dy == 0) { release("JOY"); return; }
        Finger f = fingers.get("JOY");
        if (f == null || f.release) fingers.put("JOY", f = new Finger(c[0], c[1]));
        float r = height() * 0.15f / (float) Math.hypot(dx, dy);
        f.tx = Math.max(0, c[0] + dx * r);
        f.ty = Math.max(0, c[1] + dy * r);
        pump();
    }

    void look(float dx, float dy) {
        float[] c = point("CAM");
        if (c == null) return;
        Finger f = fingers.get("CAM");
        if (f == null) fingers.put("CAM", f = new Finger(c[0], c[1]));
        if (f.release) return; // esperando levantar o dedo
        f.tx = Math.max(0, f.tx + dx);
        f.ty = Math.max(0, f.ty + dy);
        if (Math.hypot(f.tx - c[0], f.ty - c[1]) > height() * 0.3f) f.release = true;
        idle = 0;
        pump();
    }

    void releaseAll() {
        wasd.clear();
        for (Finger f : fingers.values()) f.release = true;
        pump();
    }

    // Um único gesto por vez, com todos os dedos, continuado em pedaços curtos.
    void pump() {
        if (busy || fingers.isEmpty()) return;
        Finger cam = fingers.get("CAM");
        if (cam != null && ++idle > 6) cam.release = true;
        GestureDescription.Builder b = new GestureDescription.Builder();
        Iterator<Finger> it = fingers.values().iterator();
        while (it.hasNext()) {
            Finger f = it.next();
            Path path = new Path();
            path.moveTo(f.x, f.y);
            path.lineTo(f.tx, f.ty);
            f.stroke = f.stroke == null
                ? new GestureDescription.StrokeDescription(path, 0, 20, !f.release)
                : f.stroke.continueStroke(path, 0, 20, !f.release);
            b.addStroke(f.stroke);
            f.x = f.tx; f.y = f.ty;
            if (f.release) it.remove();
        }
        busy = true;
        boolean ok = dispatchGesture(b.build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { busy = false; pump(); }
            @Override public void onCancelled(GestureDescription g) {
                busy = false;
                for (Finger f : fingers.values()) f.stroke = null;
                handler.postDelayed(MapService.this::pump, 30);
            }
        }, null);
        if (!ok) { busy = false; fingers.clear(); }
    }
}
