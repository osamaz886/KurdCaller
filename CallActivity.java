package com.osamaz.contacts;

import android.app.Activity;
import android.graphics.Color;
import android.os.*;
import android.telecom.*;
import android.view.*;
import android.widget.*;

public class CallActivity extends Activity {
    private TextView who, state;
    private Button mute, speaker, answer, end;
    private PowerManager.WakeLock near;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFF1C3D5A);
        root.setPadding(40, 40, 40, 40);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        who = text(root, 30);
        state = text(root, 16);
        String[] keys = {"123", "456", "789", "*0#"};
        for (String line : keys) {
            LinearLayout row = row(root);
            for (char k : line.toCharArray()) button(row, String.valueOf(k), 0x22FFFFFF).setOnClickListener(v -> tone(k));
        }
        LinearLayout tools = row(root);
        mute = button(tools, "بێدەنگ", 0x22FFFFFF);
        speaker = button(tools, "بڵندگۆ", 0x22FFFFFF);
        LinearLayout actions = row(root);
        answer = button(actions, "وەڵام", 0xFF1FA855);
        end = button(actions, "داخستن", 0xFFDC3228);

        mute.setOnClickListener(v -> {
            CallAudioState a = audio();
            if (a != null) CallService.me.setMuted(!a.isMuted());
        });
        speaker.setOnClickListener(v -> {
            CallAudioState a = audio();
            if (a != null) CallService.me.setAudioRoute(a.getRoute() == CallAudioState.ROUTE_SPEAKER
                    ? CallAudioState.ROUTE_WIRED_OR_EARPIECE : CallAudioState.ROUTE_SPEAKER);
        });
        answer.setOnClickListener(v -> { Call c = CallService.current(); if (c != null) c.answer(VideoProfile.STATE_AUDIO_ONLY); });
        end.setOnClickListener(v -> {
            Call c = CallService.current();
            if (c == null) finish();
            else if (c.getState() == Call.STATE_RINGING) c.reject(false, null);
            else c.disconnect();
        });
        setContentView(root);
        near = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "peywend:near");
    }

    @Override protected void onResume() {
        super.onResume();
        CallService.onChange = () -> runOnUiThread(this::refresh);
        if (!near.isHeld()) near.acquire(3600000);
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        if (near.isHeld()) near.release();
    }

    private void refresh() {
        Call c = CallService.current();
        if (c == null) { finish(); return; }
        Call.Details d = c.getDetails();
        who.setText(d.getHandle() == null ? "ژمارەی نادیار" : d.getHandle().getSchemeSpecificPart());
        int s = c.getState();
        state.setText(s == Call.STATE_RINGING ? "تەلەفۆن دێت" : s == Call.STATE_ACTIVE ? "لە قسەکردندا" : s == Call.STATE_HOLDING ? "ڕاگیراوە" : "چاوەڕوان بە...");
        answer.setVisibility(s == Call.STATE_RINGING ? View.VISIBLE : View.GONE);
        CallAudioState a = audio();
        mute.setAlpha(a != null && a.isMuted() ? 1f : 0.6f);
        speaker.setAlpha(a != null && a.getRoute() == CallAudioState.ROUTE_SPEAKER ? 1f : 0.6f);
    }

    private CallAudioState audio() { return CallService.me == null ? null : CallService.me.getCallAudioState(); }

    private void tone(char k) {
        Call c = CallService.current();
        if (c == null) return;
        c.playDtmfTone(k);
        new Handler(Looper.getMainLooper()).postDelayed(c::stopDtmfTone, 150);
    }

    private TextView text(LinearLayout p, int size) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, 30);
        p.addView(t);
        return t;
    }

    private LinearLayout row(LinearLayout p) {
        LinearLayout r = new LinearLayout(this);
        p.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private Button button(LinearLayout p, String label, int color) {
        Button x = new Button(this);
        x.setText(label);
        x.setAllCaps(false);
        x.setTextSize(20);
        x.setTextColor(Color.WHITE);
        x.setBackgroundColor(color);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, (int) (64 * getResources().getDisplayMetrics().density), 1);
        l.setMargins(10, 10, 10, 10);
        p.addView(x, l);
        return x;
    }
}
