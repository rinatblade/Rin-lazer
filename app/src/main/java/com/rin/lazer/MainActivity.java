package com.rin.lazer;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_NOTIF = 1;
    private static final int REQ_MIC = 2;

    private EqEngine eng;
    private Palette.Theme th;
    private Typeface reg, bold;
    private float dens;

    private FrameLayout pageHolder;
    private TextView[] navTabs;
    private int tab = 0;

    // страница «Звук»
    private PowerButton power;
    private TextView status, presetName, bgBtn, bassVal, virtVal, loudVal, aiResult, aiBtn;
    private CurveView curve;
    private final BandSlider[] sliders = new BandSlider[10];
    private SeekBar bassBar, virtBar, loudBar;
    private TextView[] envChips;
    private boolean aiBusy;

    // страница «Шаблоны»
    private LinearLayout[] presetCards;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        eng = EqEngine.get(this);
        loadLook();
        setContentView(buildRoot());
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        if (eng.enabled && !eng.active) {
            startBackground();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        eng.listener = new Runnable() {
            @Override
            public void run() {
                refreshStatus();
            }
        };
        refreshStatus();
    }

    @Override
    protected void onPause() {
        eng.listener = null;
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
    }

    // ---------- общее ----------

    private void loadLook() {
        th = Palette.ALL[eng.theme];
        reg = Fonts.regular(this, eng.font);
        bold = Fonts.bold(this, eng.font);
    }

    private int dp(float v) {
        return Math.round(v * dens);
    }

    private TextView tv(String s, float sp, int color, boolean isBold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(isBold ? bold : reg);
        return t;
    }

    private GradientDrawable box(int fillColor, int strokeColor, float radiusDp, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fillColor);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        }
        return g;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setBackground(box(0x1AFFFFFF, Palette.alpha(th.accent, 50), 18, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private ScrollView scroll(LinearLayout inner) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        inner.setPadding(dp(16), dp(16), dp(16), dp(16));
        sv.addView(inner, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private View buildRoot() {
        getWindow().setStatusBarColor(th.top);
        getWindow().setNavigationBarColor(th.bottom);

        FrameLayout root = new FrameLayout(this);
        BackgroundView bg = new BackgroundView(this);
        bg.setTheme(th, eng.anim);
        root.addView(bg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout col = column();
        pageHolder = new FrameLayout(this);
        col.addView(pageHolder, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) pageHolder.getLayoutParams()).weight = 1f;
        col.addView(buildNav(), lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        showTab(tab, false);
        return root;
    }

    private View buildNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(10), dp(8), dp(10), dp(8));
        nav.setBackgroundColor(Palette.alpha(th.bottom, 235));
        String[] names = {"Звук", "Шаблоны", "Вид"};
        navTabs = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = tv(names[i], 15, Palette.SUB, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(11), 0, dp(11));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (tab != idx) {
                        showTab(idx, true);
                    }
                }
            });
            LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.weight = 1f;
            p.leftMargin = dp(3);
            p.rightMargin = dp(3);
            nav.addView(t, p);
            navTabs[i] = t;
        }
        return nav;
    }

    private void showTab(int t, boolean animate) {
        tab = t;
        for (int i = 0; i < 3; i++) {
            boolean sel = i == t;
            navTabs[i].setTextColor(sel ? th.accent : Palette.SUB);
            navTabs[i].setBackground(sel ? box(Palette.alpha(th.accent, 40), Palette.alpha(th.accent, 120), 14, 1) : null);
        }
        View page = t == 0 ? pageSound() : t == 1 ? pagePresets() : pageLook();
        pageHolder.removeAllViews();
        pageHolder.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (animate) {
            page.setAlpha(0f);
            page.setTranslationY(dp(14));
            page.animate().alpha(1f).translationY(0f).setDuration(240).start();
        }
        refreshStatus();
    }

    private TextView title(String main, String sub) {
        TextView t = tv(main, 26, th.accent, true);
        return t;
    }

    // ---------- страница «Звук» ----------

    private View pageSound() {
        LinearLayout page = column();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.addView(tv("Rin-lazer", 28, th.accent, true));
        head.addView(tv("системный эквалайзер", 13, Palette.SUB, false));
        LinearLayout.LayoutParams hp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(12);
        page.addView(head, hp);

        // питание
        LinearLayout c1 = card();
        c1.setGravity(Gravity.CENTER_HORIZONTAL);
        power = new PowerButton(this);
        power.setStyle(th.accent, eng.anim);
        power.setOn(eng.enabled);
        power.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleBackground();
            }
        });
        c1.addView(power, lp(dp(150), dp(150)));
        status = tv("", 15, Palette.TEXT, true);
        status.setGravity(Gravity.CENTER);
        c1.addView(status, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        presetName = tv("", 13, Palette.SUB, false);
        presetName.setGravity(Gravity.CENTER);
        c1.addView(presetName, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bgBtn = tv("", 14, Palette.TEXT, true);
        bgBtn.setGravity(Gravity.CENTER);
        bgBtn.setPadding(dp(18), dp(11), dp(18), dp(11));
        bgBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleBackground();
            }
        });
        LinearLayout.LayoutParams bp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(12);
        c1.addView(bgBtn, bp);
        page.addView(c1);

        // график и полосы
        LinearLayout c2 = card();
        c2.addView(tv("Эквалайзер · 10 полос", 15, Palette.TEXT, true));
        curve = new CurveView(this, false);
        curve.setStyle(th.accent, reg);
        curve.setGains(eng.effective(), false);
        LinearLayout.LayoutParams cp = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
        cp.topMargin = dp(8);
        c2.addView(curve, cp);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 10; i++) {
            BandSlider s = new BandSlider(this, i);
            s.setStyle(th.accent, reg);
            s.setValue(eng.gains[i]);
            s.setListener(new BandSlider.Listener() {
                @Override
                public void onChange(int index, float value) {
                    eng.gains[index] = value;
                    eng.preset = -1;
                    eng.save();
                    eng.applyAll();
                    curve.setGains(eng.effective(), false);
                    refreshStatus();
                }
            });
            sliders[i] = s;
            LinearLayout.LayoutParams sp = lp(0, dp(200));
            sp.weight = 1f;
            row.addView(s, sp);
        }
        LinearLayout.LayoutParams rp = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(200));
        rp.topMargin = dp(6);
        c2.addView(row, rp);
        page.addView(c2);

        // бас, объём, громкость
        LinearLayout c3 = card();
        c3.addView(tv("Усиление", 15, Palette.TEXT, true));
        bassVal = tv("", 13, Palette.SUB, false);
        bassBar = addSeek(c3, "Бас", bassVal, 100, eng.bass, 0);
        virtVal = tv("", 13, Palette.SUB, false);
        virtBar = addSeek(c3, "Объёмный звук", virtVal, 100, eng.virt, 1);
        loudVal = tv("", 13, Palette.SUB, false);
        loudBar = addSeek(c3, "Громкость", loudVal, 60, Math.round(eng.loud * 10f), 2);
        page.addView(c3);

        // устройство
        LinearLayout c4 = card();
        c4.addView(tv("Подстройка под устройство", 15, Palette.TEXT, true));
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        envChips = new TextView[EqEngine.ENV_NAME.length];
        for (int i = 0; i < envChips.length; i++) {
            final int idx = i;
            TextView ch = tv(EqEngine.ENV_NAME[i], 12, Palette.TEXT, true);
            ch.setGravity(Gravity.CENTER);
            ch.setPadding(0, dp(9), 0, dp(9));
            ch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    eng.env = idx;
                    eng.save();
                    eng.applyAll();
                    curve.setGains(eng.effective(), true);
                    refreshChips();
                }
            });
            LinearLayout.LayoutParams chp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            chp.weight = 1f;
            chp.leftMargin = dp(2);
            chp.rightMargin = dp(2);
            chips.addView(ch, chp);
            envChips[i] = ch;
        }
        LinearLayout.LayoutParams cl = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = dp(10);
        c4.addView(chips, cl);
        page.addView(c4);
        refreshChips();

        // ИИ
        LinearLayout c5 = card();
        c5.addView(tv("ИИ-настройка звука", 15, Palette.TEXT, true));
        TextView desc = tv("Включите музыку в любом плеере и нажмите кнопку. Приложение послушает "
                + "несколько секунд, определит стиль по спектру и подстроит эквалайзер.", 13, Palette.SUB, false);
        LinearLayout.LayoutParams dp1 = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp1.topMargin = dp(6);
        c5.addView(desc, dp1);
        aiBtn = tv("Подобрать по музыке", 15, th.bottom, true);
        aiBtn.setGravity(Gravity.CENTER);
        aiBtn.setPadding(dp(18), dp(13), dp(18), dp(13));
        aiBtn.setBackground(box(th.accent, 0, 14, 0));
        aiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onAiClick();
            }
        });
        LinearLayout.LayoutParams ab = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ab.topMargin = dp(12);
        c5.addView(aiBtn, ab);
        aiResult = tv("", 13, Palette.TEXT, false);
        LinearLayout.LayoutParams ar = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ar.topMargin = dp(8);
        c5.addView(aiResult, ar);
        page.addView(c5);

        updateSeekLabels();
        return scroll(page);
    }

    private SeekBar addSeek(LinearLayout parent, String name, TextView valueView, int max, int progress, final int kind) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView n = tv(name, 14, Palette.TEXT, false);
        head.addView(n, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) n.getLayoutParams()).weight = 1f;
        head.addView(valueView);
        LinearLayout.LayoutParams hp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(10);
        parent.addView(head, hp);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(progress);
        sb.setProgressTintList(ColorStateList.valueOf(th.accent));
        sb.setThumbTintList(ColorStateList.valueOf(th.accent));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(0x44FFFFFF));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                if (kind == 0) {
                    eng.bass = p;
                } else if (kind == 1) {
                    eng.virt = p;
                } else {
                    eng.loud = p / 10f;
                }
                eng.preset = -1;
                eng.save();
                eng.applyAll();
                updateSeekLabels();
                refreshStatus();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        parent.addView(sb, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sb;
    }

    private void updateSeekLabels() {
        if (bassVal == null) {
            return;
        }
        bassVal.setText(eng.bass + " %");
        virtVal.setText(eng.virt + " %");
        loudVal.setText("+" + String.format(java.util.Locale.US, "%.1f", eng.loud) + " дБ");
    }

    private void refreshChips() {
        if (envChips == null) {
            return;
        }
        for (int i = 0; i < envChips.length; i++) {
            boolean sel = i == eng.env;
            envChips[i].setTextColor(sel ? th.bottom : Palette.TEXT);
            envChips[i].setBackground(sel ? box(th.accent, 0, 12, 0)
                    : box(0x14FFFFFF, Palette.alpha(th.accent, 60), 12, 1));
        }
    }

    /** Обновляет всё, что зависит от состояния движка. */
    private void refreshStatus() {
        if (status == null || tab != 0) {
            return;
        }
        power.setOn(eng.enabled);
        if (eng.enabled) {
            String sys = eng.systemStreamAttached() ? "системный поток: подключён" : "системный поток: недоступен";
            status.setText("Работает в фоне");
            presetName.setText("Шаблон: " + eng.presetName() + "\n" + sys + " · плееров: " + eng.playerSessions());
            bgBtn.setText("Выключить из фона");
            bgBtn.setTextColor(0xFFFF6B6B);
            bgBtn.setBackground(box(0x22FF4D4D, 0x99FF4D4D, 14, 1));
        } else {
            status.setText("Выключено");
            presetName.setText("Звук без обработки · шаблон: " + eng.presetName());
            bgBtn.setText("Включить в фоне");
            bgBtn.setTextColor(th.accent);
            bgBtn.setBackground(box(Palette.alpha(th.accent, 40), Palette.alpha(th.accent, 140), 14, 1));
        }
        for (int i = 0; i < 10; i++) {
            if (sliders[i] != null) {
                sliders[i].setValue(eng.gains[i]);
            }
        }
        curve.setGains(eng.effective(), false);
        bassBar.setProgress(eng.bass);
        virtBar.setProgress(eng.virt);
        loudBar.setProgress(Math.round(eng.loud * 10f));
        updateSeekLabels();
        refreshChips();
    }

    private void toggleBackground() {
        if (eng.enabled) {
            stopBackground();
        } else {
            eng.enabled = true;
            eng.save();
            startBackground();
            Toast.makeText(this, "Эквалайзер включён в фоне", Toast.LENGTH_SHORT).show();
        }
        refreshStatus();
        eng.main.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshStatus();
            }
        }, 700);
    }

    private void startBackground() {
        try {
            startForegroundService(new Intent(this, EqService.class));
        } catch (Throwable t) {
            Toast.makeText(this, "Не удалось запустить фоновый режим", Toast.LENGTH_LONG).show();
        }
    }

    private void stopBackground() {
        eng.enabled = false;
        eng.save();
        stopService(new Intent(this, EqService.class));
        Toast.makeText(this, "Выключено — звук без обработки", Toast.LENGTH_SHORT).show();
    }

    // ---------- ИИ ----------

    private void onAiClick() {
        if (aiBusy) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            aiResult.setText("Для анализа нужно разрешение на аудио (звук с экрана, микрофон не записывается).");
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        runAi();
    }

    private void runAi() {
        aiBusy = true;
        aiBtn.setAlpha(0.5f);
        aiResult.setText("Слушаю музыку… 0%");
        AiTuner.run(eng, new AiTuner.Callback() {
            @Override
            public void onProgress(int pct) {
                aiResult.setText("Слушаю музыку… " + pct + "%");
            }

            @Override
            public void onDone(String style) {
                aiBusy = false;
                aiBtn.setAlpha(1f);
                if (!eng.enabled) {
                    eng.enabled = true;
                    eng.save();
                    startBackground();
                }
                aiResult.setText("Определён стиль: " + style + ". Настройка применена.");
                refreshStatus();
                if (curve != null) {
                    curve.setGains(eng.effective(), true);
                }
            }

            @Override
            public void onError(String msg) {
                aiBusy = false;
                aiBtn.setAlpha(1f);
                aiResult.setText(msg);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_MIC) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
                runAi();
            } else if (aiResult != null) {
                aiResult.setText("Без разрешения ИИ-подбор не работает. Шаблоны можно выбрать вручную.");
            }
        }
    }

    // ---------- страница «Шаблоны» ----------

    private View pagePresets() {
        LinearLayout page = column();
        page.addView(tv("Шаблоны", 28, th.accent, true));
        TextView sub = tv("30 профессиональных настроек под стиль музыки", 13, Palette.SUB, false);
        LinearLayout.LayoutParams sp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = dp(12);
        page.addView(sub, sp);

        presetCards = new LinearLayout[Presets.ALL.length];
        for (int i = 0; i < Presets.ALL.length; i++) {
            final int idx = i;
            Presets.Preset p = Presets.ALL[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(10), dp(10), dp(10));
            LinearLayout texts = column();
            texts.addView(tv(p.name, 16, Palette.TEXT, true));
            TextView d = tv(p.desc, 12, Palette.SUB, false);
            texts.addView(d);
            LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.weight = 1f;
            card.addView(texts, tp);
            CurveView mini = new CurveView(this, true);
            mini.setStyle(th.accent, reg);
            mini.setGains(p.g, false);
            card.addView(mini, lp(dp(110), dp(46)));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    eng.applyPreset(idx);
                    styleCards();
                    Toast.makeText(MainActivity.this, "Применено: " + Presets.ALL[idx].name,
                            Toast.LENGTH_SHORT).show();
                }
            });
            LinearLayout.LayoutParams cp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.bottomMargin = dp(8);
            page.addView(card, cp);
            presetCards[i] = card;
        }
        styleCards();
        return scroll(page);
    }

    private void styleCards() {
        if (presetCards == null) {
            return;
        }
        for (int i = 0; i < presetCards.length; i++) {
            boolean sel = i == eng.preset;
            presetCards[i].setBackground(sel
                    ? box(Palette.alpha(th.accent, 45), th.accent, 16, 2)
                    : box(0x14FFFFFF, Palette.alpha(th.accent, 40), 16, 1));
        }
    }

    // ---------- страница «Вид» ----------

    private View pageLook() {
        LinearLayout page = column();
        page.addView(tv("Вид", 28, th.accent, true));
        LinearLayout.LayoutParams gap = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
        page.addView(new View(this), gap);

        // темы
        LinearLayout ct = card();
        ct.addView(tv("Тёмные темы", 15, Palette.TEXT, true));
        int cols = 3;
        LinearLayout rowL = null;
        for (int i = 0; i < Palette.ALL.length; i++) {
            if (i % cols == 0) {
                rowL = new LinearLayout(this);
                rowL.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(10);
                ct.addView(rowL, rp);
            }
            final int idx = i;
            Palette.Theme t = Palette.ALL[i];
            LinearLayout sw = column();
            sw.setGravity(Gravity.CENTER);
            boolean sel = i == eng.theme;
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{t.top, t.accent2});
            g.setCornerRadius(dp(14));
            g.setStroke(dp(sel ? 3 : 1), sel ? t.accent : 0x33FFFFFF);
            sw.setBackground(g);
            sw.setPadding(dp(4), dp(14), dp(4), dp(10));
            View dot = new View(this);
            dot.setBackground(box(t.accent, 0, 20, 0));
            sw.addView(dot, lp(dp(22), dp(22)));
            TextView nm = tv(t.name, 12, Palette.TEXT, sel);
            nm.setGravity(Gravity.CENTER);
            nm.setSingleLine(true);
            LinearLayout.LayoutParams np = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = dp(8);
            sw.addView(nm, np);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    eng.theme = idx;
                    eng.save();
                    rebuildAll();
                }
            });
            LinearLayout.LayoutParams swp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            swp.weight = 1f;
            swp.leftMargin = dp(4);
            swp.rightMargin = dp(4);
            rowL.addView(sw, swp);
        }
        page.addView(ct);

        // шрифты
        LinearLayout cf = card();
        cf.addView(tv("Шрифт", 15, Palette.TEXT, true));
        for (int i = 0; i < Fonts.ALL.length; i++) {
            final int idx = i;
            boolean sel = i == eng.font;
            LinearLayout r = column();
            r.setPadding(dp(12), dp(9), dp(12), dp(9));
            r.setBackground(sel ? box(Palette.alpha(th.accent, 45), th.accent, 12, 2)
                    : box(0x10FFFFFF, 0x22FFFFFF, 12, 1));
            TextView name = new TextView(this);
            name.setText(Fonts.ALL[i].name + " — " + Fonts.ALL[i].desc);
            name.setTextSize(15);
            name.setTextColor(sel ? th.accent : Palette.TEXT);
            name.setTypeface(Fonts.bold(this, i));
            r.addView(name);
            TextView sample = new TextView(this);
            sample.setText("Съешь ещё этих мягких французских булок");
            sample.setTextSize(13);
            sample.setTextColor(Palette.SUB);
            sample.setTypeface(Fonts.regular(this, i));
            r.addView(sample);
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    eng.font = idx;
                    eng.save();
                    rebuildAll();
                }
            });
            LinearLayout.LayoutParams rp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(8);
            cf.addView(r, rp);
        }
        page.addView(cf);

        // параметры
        LinearLayout cs = card();
        cs.addView(tv("Параметры", 15, Palette.TEXT, true));
        addToggle(cs, "Анимация фона и кнопки", eng.anim, new Runnable() {
            @Override
            public void run() {
                eng.anim = !eng.anim;
                eng.save();
                rebuildAll();
            }
        });
        addToggle(cs, "Запускать после перезагрузки телефона", eng.autostart, new Runnable() {
            @Override
            public void run() {
                eng.autostart = !eng.autostart;
                eng.save();
                rebuildAll();
            }
        });
        page.addView(cs);

        TextView about = tv("Rin-lazer 1.0 · Если плеер не реагирует, откройте в нём настройки звука "
                + "и выберите Rin-lazer как эквалайзер.", 12, Palette.SUB, false);
        about.setPadding(dp(4), dp(4), dp(4), dp(8));
        page.addView(about);
        return scroll(page);
    }

    private void addToggle(LinearLayout parent, String label, boolean on, final Runnable action) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = tv(label, 14, Palette.TEXT, false);
        LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.weight = 1f;
        r.addView(t, tp);
        TextView pill = tv(on ? "ВКЛ" : "ВЫКЛ", 12, on ? th.bottom : Palette.SUB, true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(14), dp(7), dp(14), dp(7));
        pill.setBackground(on ? box(th.accent, 0, 14, 0) : box(0x14FFFFFF, 0x44FFFFFF, 14, 1));
        r.addView(pill);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        LinearLayout.LayoutParams rp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(12);
        parent.addView(r, rp);
    }

    private void rebuildAll() {
        loadLook();
        View r = buildRoot();
        setContentView(r);
        r.setAlpha(0f);
        r.animate().alpha(1f).setDuration(260).start();
    }
}
