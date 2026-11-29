package com.hwanggoo.alimfolder;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 알림창 폴더 묶음의 "모두 지우기" 버튼 처리 (앱을 열지 않음). */
public class ClearReceiver extends BroadcastReceiver {

    static PendingIntent intent(Context c, String folder) {
        Intent i = new Intent(c, ClearReceiver.class).putExtra(AdListenerService.EXTRA_FOLDER, folder);
        return PendingIntent.getBroadcast(c, ("clear:" + folder).hashCode(), i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String folder = intent.getStringExtra(AdListenerService.EXTRA_FOLDER);
        if (folder == null) return;
        for (String id : Store.clearFolder(c, folder)) AdListenerService.forget(id);
        AdListenerService.refreshFolder(c);
    }
}
