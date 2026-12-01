package com.rin.lazer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;

/** Фоновая служба: держит эквалайзер включённым, пока работает музыка. */
public class EqService extends Service {

    static final String CH = "rin_lazer_bg";
    static final int ID = 11;
    static final String ACTION_STOP = "com.rin.lazer.STOP";
    private static EqService instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        createChannel(this);
        try {
            Notification n = build(this);
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(ID, n);
            }
        } catch (Throwable t) {
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        EqEngine e = EqEngine.get(this);
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            e.enabled = false;
            e.save();
            stopForeground(true);
            stopSelf();
            e.notifyState();
            return START_NOT_STICKY;
        }
        if (!e.enabled) {
            stopSelf();
            return START_NOT_STICKY;
        }
        e.start();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        instance = null;
        EqEngine e = EqEngine.get(this);
        e.stop();
        e.notifyState();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    static void refresh(Context c) {
        EqService s = instance;
        if (s == null) {
            return;
        }
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(ID, build(s));
        } catch (Throwable ignored) {
        }
    }

    private static void createChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CH, "Эквалайзер в фоне", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private static Notification build(Context ctx) {
        EqEngine e = EqEngine.get(ctx);
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(ctx, EqService.class).setAction(ACTION_STOP);
        PendingIntent sp = PendingIntent.getService(ctx, 1, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action stopAction = new Notification.Action.Builder(
                Icon.createWithResource(ctx, R.drawable.ic_stat_eq), "Выключить", sp).build();
        return new Notification.Builder(ctx, CH)
                .setSmallIcon(R.drawable.ic_stat_eq)
                .setContentTitle("Rin-lazer работает в фоне")
                .setContentText("Шаблон: " + e.presetName())
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(stopAction)
                .build();
    }
}
