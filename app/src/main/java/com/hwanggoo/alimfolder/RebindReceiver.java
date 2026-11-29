package com.hwanggoo.alimfolder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 앱 업데이트·재부팅 뒤 알림 감시를 다시 연결한다. */
public class RebindReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (MainActivity.listenerEnabled(c)) AdListenerService.hardRebind(c);
    }
}
