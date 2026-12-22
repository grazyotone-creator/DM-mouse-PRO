package com.exemplo.mapeador;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    LinearLayout root;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(60, 80, 60, 60);
        text("DM mouse PRO", 32, 0xFFFF9800);
        text("Teclado e mouse para Free Fire", 15, Color.LTGRAY);
        button("1. Ativar acessibilidade", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button("2. Abrir Free Fire", () -> open("com.dts.freefireth"));
        button("2. Abrir Free Fire MAX", () -> open("com.dts.freefiremax"));
        text("No jogo, toque em MAPEAR.\nF1 trava e destrava o mouse.\nWASD anda.", 15, Color.LTGRAY);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(0xFF10121A);
        s.addView(root);
        setContentView(s);
    }

    void text(String t, int size, int color) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(size); v.setTextColor(color);
        v.setGravity(Gravity.CENTER); v.setPadding(0, 16, 0, 16);
        root.addView(v);
    }

    void button(String t, Runnable r) {
        Button v = new Button(this);
        v.setText(t); v.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFE65100); g.setCornerRadius(40);
        v.setBackground(g);
        v.setOnClickListener(x -> r.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = 28;
        root.addView(v, p);
    }

    void open(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) startActivity(i);
        else Toast.makeText(this, "Jogo não instalado", Toast.LENGTH_SHORT).show();
    }
}
