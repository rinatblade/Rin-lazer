package com.rin.lazer;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ядро: хранит настройки и подключает аудио-эффекты к системному потоку и к сессиям плееров. */
final class EqEngine {

    static final int[] FREQ = {31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    static final String[] LABEL = {"31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"};

    static final String[] ENV_NAME = {"Авто", "Наушники", "Динамик", "Колонка", "Ночь"};
    private static final float[][] ENV = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {2, 2, 1, 0, 0, 0, -1, -2, -1, 0},
            {-2, -1, 3, 4, 2, 0, 0, 1, 1, 0},
            {-1, 0, 1, 1, 0, 0, 1, 2, 2, 1},
            {2, 2, 1, 0, 0, 0, 0, -1, -2, -3},
    };

    private static EqEngine inst;

    static synchronized EqEngine get(Context c) {
        if (inst == null) {
            inst = new EqEngine(c.getApplicationContext());
        }
        return inst;
    }

    private static final class Fx {
        Equalizer eq;
        BassBoost bb;
        Virtualizer vz;
        LoudnessEnhancer le;

        void release() {
            try {
                if (eq != null) {
                    eq.setEnabled(false);
                    eq.release();
                }
            } catch (Throwable ignored) {
            }
            try {
                if (bb != null) {
                    bb.setEnabled(false);
                    bb.release();
                }
            } catch (Throwable ignored) {
            }
            try {
                if (vz != null) {
                    vz.setEnabled(false);
                    vz.release();
                }
            } catch (Throwable ignored) {
            }
            try {
                if (le != null) {
                    le.setEnabled(false);
                    le.release();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    final Context app;
    private final SharedPreferences sp;
    final Handler main = new Handler(Looper.getMainLooper());

    final float[] gains = new float[10];
    int bass, virt, env, preset, theme, font;
    float loud;
    boolean enabled, autostart, anim;
    volatile boolean active, bypass;
    Runnable listener;

    private final Map<Integer, Fx> fx = new HashMap<>();
    private final Set<Integer> sessions = new HashSet<>();

    private EqEngine(Context c) {
        app = c;
        sp = c.getSharedPreferences("rin_lazer", Context.MODE_PRIVATE);
        for (int i = 0; i < 10; i++) {
            gains[i] = sp.getFloat("g" + i, 0f);
        }
        bass = sp.getInt("bass", 0);
        virt = sp.getInt("virt", 0);
        loud = sp.getFloat("loud", 0f);
        env = sp.getInt("env", 0);
        preset = sp.getInt("preset", 0);
        theme = Math.min(sp.getInt("theme", 10), Palette.ALL.length - 1);
        font = Math.min(sp.getInt("font", 0), Fonts.ALL.length - 1);
        enabled = sp.getBoolean("enabled", false);
        autostart = sp.getBoolean("autostart", false);
        anim = sp.getBoolean("anim", true);
    }

    synchronized void save() {
        SharedPreferences.Editor e = sp.edit();
        for (int i = 0; i < 10; i++) {
            e.putFloat("g" + i, gains[i]);
        }
        e.putInt("bass", bass).putInt("virt", virt).putFloat("loud", loud).putInt("env", env)
                .putInt("preset", preset).putInt("theme", theme).putInt("font", font)
                .putBoolean("enabled", enabled).putBoolean("autostart", autostart)
                .putBoolean("anim", anim);
        e.apply();
    }

    String presetName() {
        return preset >= 0 && preset < Presets.ALL.length ? Presets.ALL[preset].name : "Свой";
    }

    /** Итоговая кривая: настройки пользователя + поправка под тип устройства. */
    float[] effective() {
        float[] e = new float[10];
        for (int i = 0; i < 10; i++) {
            e[i] = Math.max(-15f, Math.min(15f, gains[i] + ENV[env][i]));
        }
        return e;
    }

    synchronized void applyPreset(int i) {
        Presets.Preset p = Presets.ALL[i];
        System.arraycopy(p.g, 0, gains, 0, 10);
        bass = p.bass;
        virt = p.virt;
        loud = p.loud;
        preset = i;
        save();
        applyAll();
    }

    // ---------- сессии ----------

    synchronized void start() {
        active = true;
        if (!fx.containsKey(0)) {
            Fx f = createFx(0);
            if (f != null) {
                fx.put(0, f);
            }
        }
        for (int id : sessions) {
            if (!fx.containsKey(id)) {
                Fx f = createFx(id);
                if (f != null) {
                    fx.put(id, f);
                }
            }
        }
        applyAll();
        notifyState();
    }

    synchronized void stop() {
        active = false;
        for (Fx f : fx.values()) {
            f.release();
        }
        fx.clear();
    }

    synchronized void openSession(int id) {
        if (id <= 0) {
            return;
        }
        sessions.add(id);
        if (active && !fx.containsKey(id)) {
            Fx f = createFx(id);
            if (f != null) {
                fx.put(id, f);
                applyFx(f);
            }
        }
        notifyState();
    }

    synchronized void closeSession(int id) {
        sessions.remove(id);
        Fx f = fx.remove(id);
        if (f != null) {
            f.release();
        }
        notifyState();
    }

    synchronized int playerSessions() {
        int n = 0;
        for (int id : fx.keySet()) {
            if (id != 0) {
                n++;
            }
        }
        return n;
    }

    synchronized boolean systemStreamAttached() {
        return fx.containsKey(0);
    }

    synchronized void setBypass(boolean b) {
        bypass = b;
        applyAll();
    }

    void notifyState() {
        final Runnable r = listener;
        if (r != null) {
            main.post(r);
        }
    }

    // ---------- эффекты ----------

    private Fx createFx(int id) {
        Fx f = new Fx();
        try {
            f.eq = new Equalizer(100, id);
        } catch (Throwable ignored) {
        }
        try {
            f.bb = new BassBoost(100, id);
        } catch (Throwable ignored) {
        }
        try {
            f.vz = new Virtualizer(100, id);
        } catch (Throwable ignored) {
        }
        try {
            f.le = new LoudnessEnhancer(id);
        } catch (Throwable ignored) {
        }
        if (f.eq == null && f.bb == null && f.vz == null && f.le == null) {
            return null;
        }
        return f;
    }

    synchronized void applyAll() {
        if (!active) {
            return;
        }
        for (Fx f : fx.values()) {
            applyFx(f);
        }
        EqService.refresh(app);
    }

    private void applyFx(Fx f) {
        float[] g = bypass ? new float[10] : effective();
        float peak = 0f;
        for (float v : g) {
            peak = Math.max(peak, v);
        }
        if (f.eq != null) {
            try {
                Equalizer eq = f.eq;
                short[] range = eq.getBandLevelRange();
                short bands = eq.getNumberOfBands();
                for (short b = 0; b < bands; b++) {
                    int[] fr = eq.getBandFreqRange(b);
                    float lo = Math.max(20f, fr[0] / 1000f);
                    float hi = fr[1] / 1000f;
                    if (hi <= lo) {
                        float c = eq.getCenterFreq(b) / 1000f;
                        lo = c / 1.4f;
                        hi = c * 1.4f;
                    }
                    float db = bandAverage(g, lo, hi);
                    int mb = Math.round(db * 100f);
                    mb = Math.max(range[0], Math.min(range[1], mb));
                    eq.setBandLevel(b, (short) mb);
                }
                eq.setEnabled(!bypass);
            } catch (Throwable ignored) {
            }
        }
        if (f.bb != null) {
            try {
                f.bb.setEnabled(!bypass && bass > 0);
                if (f.bb.getStrengthSupported()) {
                    f.bb.setStrength((short) (bass * 10));
                }
            } catch (Throwable ignored) {
            }
        }
        if (f.vz != null) {
            try {
                f.vz.setEnabled(!bypass && virt > 0);
                if (f.vz.getStrengthSupported()) {
                    f.vz.setStrength((short) (virt * 10));
                }
            } catch (Throwable ignored) {
            }
        }
        if (f.le != null) {
            try {
                // небольшой запас по громкости, чтобы подъём полос не давал клиппинг
                float headroom = peak * 0.4f;
                int mb = Math.round((loud - headroom) * 100f);
                f.le.setTargetGain(mb);
                f.le.setEnabled(!bypass);
            } catch (Throwable ignored) {
                try {
                    f.le.setTargetGain(Math.max(0, Math.round(loud * 100f)));
                } catch (Throwable ignored2) {
                }
            }
        }
    }

    /** Среднее значение кривой в диапазоне частот (по логарифмической шкале). */
    static float bandAverage(float[] g, float lo, float hi) {
        float sum = 0f;
        int n = 9;
        double a = Math.log(lo);
        double b = Math.log(hi);
        for (int i = 0; i < n; i++) {
            double f = Math.exp(a + (b - a) * i / (n - 1));
            sum += interp(g, (float) f);
        }
        return sum / n;
    }

    static float interp(float[] g, float f) {
        if (f <= FREQ[0]) {
            return g[0];
        }
        if (f >= FREQ[9]) {
            return g[9];
        }
        for (int i = 0; i < 9; i++) {
            if (f <= FREQ[i + 1]) {
                double t = (Math.log(f) - Math.log(FREQ[i])) / (Math.log(FREQ[i + 1]) - Math.log(FREQ[i]));
                return (float) (g[i] + (g[i + 1] - g[i]) * t);
            }
        }
        return g[9];
    }

    List<Integer> debugSessions() {
        return new ArrayList<>(sessions);
    }
}
