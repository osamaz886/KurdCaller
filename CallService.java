package com.osamaz.contacts;

import android.app.*;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.ContactsContract.PhoneLookup;
import java.util.*;
import android.os.Build;
import android.telecom.*;

public class CallService extends InCallService {
    static CallService me;
    static final ArrayList<Call> calls = new ArrayList<>();
    static Runnable onChange;
    static final HashMap<Call, String> dates = new HashMap<>();
    static final HashSet<Call> incoming = new HashSet<>();
    private PowerManager.WakeLock near;

    static String number(Call c) {
        Uri u = c.getDetails().getHandle();
        return u == null ? "ژمارەی نادیار" : u.getSchemeSpecificPart();
    }

    String name(Call c) {
        try (Cursor q = getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number(c))),
                new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) return q.getString(0);
        } catch (Exception e) { /* بێ مۆڵەت یان بێ ژمارە */ }
        return "ژمارەی نەناسراو";
    }

    static String stateText(Call c) {
        int s = c.getState();
        String way = incoming.contains(c) ? "↙ هاتوو" : "↗ ڕۆیشتوو";
        String now = s == Call.STATE_RINGING ? "تەلەفۆن دێت" : s == Call.STATE_ACTIVE ? "● لە قسەکردندا"
                : s == Call.STATE_HOLDING ? "‖ ڕاگیراوە" : s == Call.STATE_DISCONNECTED ? "✕ پچڕا" : "چاوەڕوان بە...";
        return way + "  •  " + now;
    }

    private static String today() {
        String[] days = {"یەکشەممە", "دووشەممە", "سێشەممە", "چوارشەممە", "پێنجشەممە", "هەینی", "شەممە"};
        String[] months = {"کانوونی دووەم", "شوبات", "ئازار", "نیسان", "ئایار", "حوزەیران", "تەممووز", "ئاب", "ئەیلوول", "تشرینی یەکەم", "تشرینی دووەم", "کانوونی یەکەم"};
        Calendar t = Calendar.getInstance();
        return days[t.get(Calendar.DAY_OF_WEEK) - 1] + " " + t.get(Calendar.DAY_OF_MONTH) + "ی " + months[t.get(Calendar.MONTH)] + " " + t.get(Calendar.YEAR)
                + "  •  " + String.format(Locale.US, "%02d:%02d", t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE));
    }

    static Call current() { return calls.isEmpty() ? null : calls.get(calls.size() - 1); }
    static void changed() { if (onChange != null) onChange.run(); }

    private final Call.Callback cb = new Call.Callback() {
        @Override public void onStateChanged(Call c, int s) { notifyCall(c); changed(); }
        @Override public void onDetailsChanged(Call c, Call.Details d) { notifyCall(c); changed(); }
    };

    @Override public void onCallAdded(Call c) {
        me = this;
        calls.add(c);
        dates.put(c, today());
        if (c.getState() == Call.STATE_RINGING) incoming.add(c);
        if (near == null) near = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "peywend:near");
        if (!near.isHeld()) near.acquire(3600000);
        c.registerCallback(cb);
        Intent i = new Intent(this, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        notifyCall(c);
        startActivity(i);
        changed();
    }

    @Override public void onCallRemoved(Call c) {
        c.unregisterCallback(cb);
        calls.remove(c);
        NotificationManager m = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            m.createNotificationChannel(new NotificationChannel("log", "Call log", NotificationManager.IMPORTANCE_LOW));
            m.notify((int) System.currentTimeMillis(), new Notification.Builder(this, "log")
                    .setSmallIcon(android.R.drawable.sym_action_call).setContentTitle(name(c) + "  •  " + number(c))
                    .setStyle(new Notification.BigTextStyle().bigText((incoming.contains(c) ? "↙ هاتوو" : "↗ ڕۆیشتوو") + "  •  ✕ پچڕا\n" + dates.get(c))).build());
        }
        dates.remove(c);
        incoming.remove(c);
        if (calls.isEmpty()) {
            m.cancel(1);
            if (near != null && near.isHeld()) near.release();
        } else notifyCall(current());
        changed();
    }

    @Override public void onCallAudioStateChanged(CallAudioState s) { changed(); }

    private void notifyCall(Call c) {
        if (Build.VERSION.SDK_INT < 26 || !calls.contains(c)) return;
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("call", "Calls", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent p = PendingIntent.getActivity(this, 0, new Intent(this, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder n = new Notification.Builder(this, "call")
                .setSmallIcon(android.R.drawable.sym_action_call).setContentTitle(name(c) + "  •  " + number(c))
                .setStyle(new Notification.BigTextStyle().bigText(stateText(c) + "\n" + dates.get(c)))
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(p);
        if (c.getState() == Call.STATE_RINGING) n.setFullScreenIntent(p, true);
        m.notify(1, n.build());
    }
}
