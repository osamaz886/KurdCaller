package com.osamaz.contacts;

import android.app.*;
import android.content.Intent;
import android.os.Build;
import android.telecom.*;
import java.util.ArrayList;

public class CallService extends InCallService {
    static CallService me;
    static final ArrayList<Call> calls = new ArrayList<>();
    static Runnable onChange;

    static Call current() { return calls.isEmpty() ? null : calls.get(calls.size() - 1); }
    static void changed() { if (onChange != null) onChange.run(); }

    private final Call.Callback cb = new Call.Callback() {
        @Override public void onStateChanged(Call c, int s) { changed(); }
        @Override public void onDetailsChanged(Call c, Call.Details d) { changed(); }
    };

    @Override public void onCallAdded(Call c) {
        me = this;
        calls.add(c);
        c.registerCallback(cb);
        Intent i = new Intent(this, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        notifyCall(i);
        startActivity(i);
        changed();
    }

    @Override public void onCallRemoved(Call c) {
        c.unregisterCallback(cb);
        calls.remove(c);
        if (calls.isEmpty()) getSystemService(NotificationManager.class).cancel(1);
        changed();
    }

    @Override public void onCallAudioStateChanged(CallAudioState s) { changed(); }

    private void notifyCall(Intent i) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("call", "Calls", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent p = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        m.notify(1, new Notification.Builder(this, "call")
                .setSmallIcon(android.R.drawable.sym_action_call).setContentTitle("پەیوەند")
                .setContentText("پەیوەندی بەردەوامە").setOngoing(true).setOnlyAlertOnce(true)
                .setContentIntent(p).setFullScreenIntent(p, true).build());
    }
}
