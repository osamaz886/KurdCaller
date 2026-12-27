package com.osamaz.contacts;

import android.app.Activity;
import android.graphics.Color;
import android.os.*;
import android.telecom.*;
import android.view.*;
import android.widget.*;

public class CallActivity extends Activity {
    private TextView face, who, num, state, date;
    private int last = -1;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable hide = () -> moveTaskToBack(true);
    private Button mute, speaker, answer, end;
    private boolean asking;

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
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(30, 30, 30, 10);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF19B5A5, 0xFF1747B8});
        bg.setCornerRadius(60);
        card.setBackground(bg);
        root.addView(card, new LinearLayout.LayoutParams(-1, -2));
        face = text(card, 36);
        who = text(card, 26);
        num = text(card, 20);
        state = text(card, 16);
        date = text(card, 13);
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
    }

    @Override protected void onResume() {
        super.onResume();
        CallService.onChange = () -> runOnUiThread(this::refresh);
        last = -1;
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        timer.removeCallbacks(hide);
    }

    private void refresh() {
        Call c = CallService.current();
        if (c == null) { finish(); return; }
        String name = CallService.me.name(c);
        face.setText("👤");
        who.setText(name);
        num.setText(CallService.number(c));
        state.setText(CallService.stateText(c));
        date.setText(CallService.dates.get(c));
        int s = c.getState();
        if (s != last) { last = s; restartTimer(); }
        if (s == Call.STATE_SELECT_PHONE_ACCOUNT) chooseSim(c);
        answer.setVisibility(s == Call.STATE_RINGING ? View.VISIBLE : View.GONE);
        CallAudioState a = audio();
        mute.setAlpha(a != null && a.isMuted() ? 1f : 0.6f);
        speaker.setAlpha(a != null && a.getRoute() == CallAudioState.ROUTE_SPEAKER ? 1f : 0.6f);
    }

    // ئەگەر سیمی بنەڕەتی دیاری نەکرابێت
    private void chooseSim(Call c) {
        if (asking || Build.VERSION.SDK_INT < 23) return;
        Bundle extras = c.getDetails().getIntentExtras();
        java.util.ArrayList<PhoneAccountHandle> sims = extras == null ? null : extras.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS);
        if (sims == null || sims.isEmpty()) return;
        asking = true;
        String[] names = new String[sims.size()];
        for (int i = 0; i < names.length; i++) names[i] = "سیم " + (i + 1);
        new android.app.AlertDialog.Builder(this)
                .setTitle("بە کام سیم؟")
                .setItems(names, (d, i) -> { asking = false; c.phoneAccountSelected(sims.get(i), false); })
                .setOnCancelListener(d -> { asking = false; c.disconnect(); })
                .show();
    }

    private void restartTimer() {
        timer.removeCallbacks(hide);
        if (last != Call.STATE_RINGING && last != Call.STATE_SELECT_PHONE_ACCOUNT) timer.postDelayed(hide, 10000);
    }

    @Override public void onUserInteraction() { if (last != -1) restartTimer(); }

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
        t.setPadding(0, 0, 0, 12);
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
