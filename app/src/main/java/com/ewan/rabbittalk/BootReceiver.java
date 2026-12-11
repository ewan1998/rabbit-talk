package com.ewan.rabbittalk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.content.ContextCompat;

/** 폰을 다시 켜거나 앱을 업데이트한 뒤에도 알림 서비스가 자동으로 켜지도록 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        if (!App.prefs(c).getBoolean("notify", true)) return;
        if (App.prefs(c).getString("name", null) == null) return; // 아직 처음 설정 전
        try {
            ContextCompat.startForegroundService(c, new Intent(c, ChatService.class));
        } catch (Exception ignored) {
        }
    }
}
