package com.rin.lazer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.AudioEffect;

/** Принимает от плееров номера аудио-сессий и запускается после перезагрузки. */
public class SessionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a == null) {
            return;
        }
        EqEngine e = EqEngine.get(c);
        if (AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(a)) {
            int s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1);
            if (s > 0) {
                e.openSession(s);
                if (e.enabled && !e.active) {
                    startSvc(c);
                }
            }
        } else if (AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(a)) {
            int s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1);
            if (s > 0) {
                e.closeSession(s);
            }
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(a)) {
            if (e.enabled && e.autostart) {
                startSvc(c);
            }
        }
    }

    private static void startSvc(Context c) {
        try {
            c.startForegroundService(new Intent(c, EqService.class));
        } catch (Throwable ignored) {
        }
    }
}
