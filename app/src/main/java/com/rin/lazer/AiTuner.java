package com.rin.lazer;

import android.media.audiofx.Visualizer;
import android.os.Handler;
import android.os.Looper;

/**
 * ИИ-подбор: слушает ~4 секунды спектр того, что играет, определяет тип музыки
 * по спектральному профилю и добавляет коррекцию к подходящему шаблону.
 */
final class AiTuner {

    interface Callback {
        void onProgress(int pct);

        void onDone(String style);

        void onError(String msg);
    }

    private static final String[] ARCH_NAME = {
            "электроника / хип-хоп", "рок / метал", "акустика / вокал", "классика / джаз", "поп / танцевальная"};
    private static final int[] ARCH_PRESET = {Presets.ELECTRO, Presets.ROCK, Presets.ACOUSTIC, Presets.CLASSIC, Presets.POP};
    private static final float[][] ARCH = {
            {14, 12, 9, 3, -2, -4, -6, -8, -10, -14},
            {4, 5, 6, 5, 2, 0, -1, -4, -6, -10},
            {-6, -3, 1, 4, 4, 1, -2, -5, -8, -12},
            {0, 1, 2, 3, 2, 0, -2, -5, -9, -16},
            {8, 8, 6, 3, 0, -2, -4, -6, -9, -13},
    };

    private static final int DURATION_MS = 4500;

    static void run(final EqEngine eng, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        final Visualizer vis;
        try {
            vis = new Visualizer(0);
        } catch (Throwable t) {
            cb.onError("Устройство не даёт «послушать» звук. Подберите шаблон вручную.");
            return;
        }
        final Object lock = new Object();
        final double[] pow = new double[10];
        final int[] frames = new int[10];
        final int[] valid = {0};
        try {
            vis.setEnabled(false);
            int[] r = Visualizer.getCaptureSizeRange();
            vis.setCaptureSize(r[1]);
            // на время анализа отключаем свою обработку, чтобы слушать исходный звук
            eng.setBypass(true);
            vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) {
                }

                @Override
                public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {
                    int n = fft.length;
                    float sr = samplingRate / 1000f;
                    double[] sum = new double[10];
                    int[] cnt = new int[10];
                    double total = 0;
                    for (int k = 1; k < n / 2; k++) {
                        float re = fft[2 * k];
                        float im = fft[2 * k + 1];
                        double p = re * re + im * im;
                        total += p;
                        double f = k * sr / n;
                        if (f < 22) {
                            continue;
                        }
                        int i = (int) Math.round(Math.log(f / 31.25) / Math.log(2));
                        if (i < 0 || i > 9) {
                            continue;
                        }
                        sum[i] += p;
                        cnt[i]++;
                    }
                    if (total < 50) {
                        return; // тишина
                    }
                    synchronized (lock) {
                        valid[0]++;
                        for (int i = 0; i < 10; i++) {
                            if (cnt[i] > 0) {
                                pow[i] += sum[i] / cnt[i];
                                frames[i]++;
                            }
                        }
                    }
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            vis.setEnabled(true);
        } catch (Throwable t) {
            eng.setBypass(false);
            try {
                vis.release();
            } catch (Throwable ignored) {
            }
            cb.onError("Не удалось запустить анализ звука. Проверьте разрешение на микрофон.");
            return;
        }

        final long start = System.currentTimeMillis();
        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                long el = System.currentTimeMillis() - start;
                if (el < DURATION_MS) {
                    cb.onProgress((int) (el * 100 / DURATION_MS));
                    main.postDelayed(this, 300);
                    return;
                }
                try {
                    vis.setEnabled(false);
                    vis.release();
                } catch (Throwable ignored) {
                }
                eng.setBypass(false);
                finish(eng, cb, pow, frames, valid[0]);
            }
        };
        main.postDelayed(tick, 300);
    }

    private static void finish(EqEngine eng, Callback cb, double[] pow, int[] frames, int valid) {
        if (valid < 8) {
            cb.onError("Музыка не слышна. Включите трек в плеере и повторите.");
            return;
        }
        double[] db = new double[10];
        boolean[] have = new boolean[10];
        int haveCount = 0;
        for (int i = 0; i < 10; i++) {
            if (frames[i] > 0) {
                db[i] = 10 * Math.log10(pow[i] / frames[i] + 1e-9);
                have[i] = true;
                haveCount++;
            }
        }
        if (haveCount < 5) {
            cb.onError("Не хватило данных для анализа. Повторите при громкой музыке.");
            return;
        }
        // заполняем пропущенные низкие полосы ближайшим известным значением
        for (int i = 0; i < 10; i++) {
            if (!have[i]) {
                int j = i;
                while (j < 10 && !have[j]) {
                    j++;
                }
                if (j == 10) {
                    j = i;
                    while (j >= 0 && !have[j]) {
                        j--;
                    }
                }
                db[i] = db[j];
            }
        }
        double mean = 0;
        for (double v : db) {
            mean += v;
        }
        mean /= 10;
        float[] rel = new float[10];
        for (int i = 0; i < 10; i++) {
            rel[i] = (float) (db[i] - mean);
        }
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int a = 0; a < ARCH.length; a++) {
            double d = 0;
            for (int i = 0; i < 10; i++) {
                double x = rel[i] - ARCH[a][i];
                d += x * x;
            }
            if (d < bestD) {
                bestD = d;
                best = a;
            }
        }
        Presets.Preset base = Presets.ALL[ARCH_PRESET[best]];
        float[] corr = new float[10];
        for (int i = 0; i < 10; i++) {
            corr[i] = Math.max(-4f, Math.min(4f, 0.4f * (ARCH[best][i] - rel[i])));
        }
        float[] smooth = new float[10];
        for (int i = 0; i < 10; i++) {
            float a = corr[Math.max(0, i - 1)];
            float b = corr[i];
            float c = corr[Math.min(9, i + 1)];
            smooth[i] = (a + 2 * b + c) / 4f;
        }
        for (int i = 0; i < 10; i++) {
            float v = 0.8f * base.g[i] + smooth[i];
            eng.gains[i] = Math.max(-12f, Math.min(12f, Math.round(v * 2f) / 2f));
        }
        eng.bass = base.bass;
        eng.virt = base.virt;
        eng.loud = base.loud;
        eng.preset = -1;
        eng.save();
        eng.applyAll();
        cb.onDone(ARCH_NAME[best]);
    }

    private AiTuner() {
    }
}
