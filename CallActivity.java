package com.osamaz.contacts;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.telecom.*;
import android.view.*;
import android.widget.*;

public class CallActivity extends Activity {
    private TextView face, who, num, state, date;
    private int last = -1;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable hide = () -> moveTaskToBack(true);
    private final Runnable tick = new Runnable() {
        @Override public void run() { showState(); timer.postDelayed(this, 1000); }
    };
    private ImageView photo;
    private ImageButton mute, speaker, hold, keys, answer, end;
    private View avatar, pad, answerBox;
    private TextView endLabel;
    private boolean asking;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        getWindow().setStatusBarColor(0xFF0B1F4D);
        getWindow().setNavigationBarColor(0xFF071226);

        LinearLayout root = column();
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF0B1F4D, 0xFF123B8F, 0xFF071226}));
        root.setPadding(dp(24), dp(20), dp(24), dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(circle(0x14FFFFFF));
        FrameLayout mid = new FrameLayout(this);
        mid.setBackground(circle(0x1FFFFFFF));
        ring.addView(mid, new FrameLayout.LayoutParams(dp(136), dp(136), Gravity.CENTER));
        face = new TextView(this);
        face.setTextSize(46);
        face.setTextColor(Color.WHITE);
        face.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF38B6FF, 0xFF12A5A0});
        g.setShape(GradientDrawable.OVAL);
        face.setBackground(g);
        mid.addView(face, new FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER));
        photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setBackground(circle(0x00000000));
        photo.setClipToOutline(true);
        mid.addView(photo, new FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER));
        avatar = ring;
        root.addView(ring, new LinearLayout.LayoutParams(dp(164), dp(164)));

        who = text(root, 30, Color.WHITE);
        who.setTypeface(Typeface.DEFAULT_BOLD);
        num = text(root, 18, 0xCCFFFFFF);
        num.setTextDirection(View.TEXT_DIRECTION_LTR);
        state = text(root, 15, Color.WHITE);
        GradientDrawable chip = new GradientDrawable();
        chip.setColor(0x22FFFFFF);
        chip.setCornerRadius(dp(30));
        state.setBackground(chip);
        state.setPadding(dp(16), dp(6), dp(16), dp(6));
        date = text(root, 12, 0x80FFFFFF);

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));

        LinearLayout grid = column();
        for (String line : new String[]{"123", "456", "789", "*0#"}) {
            LinearLayout row = row(grid);
            for (char k : line.toCharArray()) {
                Button x = new Button(this);
                x.setText(String.valueOf(k));
                x.setTextSize(26);
                x.setTextColor(Color.WHITE);
                x.setStateListAnimator(null);
                x.setBackground(press(0x1AFFFFFF));
                x.setOnClickListener(v -> tone(k));
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(64), dp(64));
                l.setMargins(dp(14), dp(4), dp(14), dp(4));
                row.addView(x, l);
            }
        }
        pad = grid;
        pad.setVisibility(View.GONE);
        root.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tools = row(root);
        mute = tool(tools, R.drawable.ic_mic_off, "بێدەنگ");
        keys = tool(tools, R.drawable.ic_keys, "ژمارەکان");
        speaker = tool(tools, R.drawable.ic_speaker, "بڵندگۆ");
        hold = tool(tools, R.drawable.ic_pause, "ڕاگرتن");

        LinearLayout actions = row(root);
        actions.setPadding(0, dp(24), 0, 0);
        LinearLayout endBox = column();
        end = round(endBox, R.drawable.ic_call, 76);
        end.setBackground(press(0xFFE5383B));
        end.setRotation(135);
        endLabel = text(endBox, 13, 0xCCFFFFFF);
        actions.addView(endBox, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout ans = column();
        answer = round(ans, R.drawable.ic_call, 76);
        answer.setBackground(press(0xFF17B76A));
        text(ans, 13, 0xCCFFFFFF).setText("وەڵام");
        actions.addView(ans, new LinearLayout.LayoutParams(0, -2, 1));
        answerBox = ans;

        mute.setOnClickListener(v -> {
            CallAudioState s = audio();
            if (s != null) CallService.me.setMuted(!s.isMuted());
        });
        speaker.setOnClickListener(v -> {
            CallAudioState s = audio();
            if (s != null) CallService.me.setAudioRoute(s.getRoute() == CallAudioState.ROUTE_SPEAKER
                    ? CallAudioState.ROUTE_WIRED_OR_EARPIECE : CallAudioState.ROUTE_SPEAKER);
        });
        keys.setOnClickListener(v -> {
            boolean show = pad.getVisibility() != View.VISIBLE;
            pad.setVisibility(show ? View.VISIBLE : View.GONE);
            avatar.setVisibility(show ? View.GONE : View.VISIBLE);
            active(keys, show);
        });
        hold.setOnClickListener(v -> {
            Call c = CallService.current();
            if (c == null) return;
            if (c.getState() == Call.STATE_HOLDING) c.unhold();
            else if (c.getState() == Call.STATE_ACTIVE) c.hold();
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
        timer.removeCallbacks(tick);
        timer.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        timer.removeCallbacks(hide);
        timer.removeCallbacks(tick);
    }

    private void refresh() {
        Call c = CallService.current();
        if (c == null) { finish(); return; }
        String name = CallService.me.name(c);
        face.setText(name.codePoints().anyMatch(Character::isLetter) && !name.equals("ژمارەی نەناسراو")
                ? new String(Character.toChars(name.codePointAt(0))) : "?");
        who.setText(name);
        showPhoto(CallService.number(c));
        num.setText(CallService.number(c));
        showState();
        date.setText(CallService.dates.get(c));
        int s = c.getState();
        if (s != last) { last = s; restartTimer(); }
        if (s == Call.STATE_SELECT_PHONE_ACCOUNT) chooseSim(c);
        boolean ringing = s == Call.STATE_RINGING;
        answerBox.setVisibility(ringing ? View.VISIBLE : View.GONE);
        endLabel.setText(ringing ? "ڕەتکردنەوە" : "داخستن");
        CallAudioState au = audio();
        active(mute, au != null && au.isMuted());
        active(speaker, au != null && au.getRoute() == CallAudioState.ROUTE_SPEAKER);
        active(hold, s == Call.STATE_HOLDING);
    }

    private void showPhoto(String number) {
        android.net.Uri found = null;
        try (android.database.Cursor q = getContentResolver().query(android.net.Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(number)),
                new String[]{"photo_uri"}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) found = android.net.Uri.parse(q.getString(0));
        } catch (Exception e) { /* بێ مۆڵەت */ }
        photo.setImageURI(found);
        photo.setVisibility(found == null ? View.GONE : View.VISIBLE);
    }

    private void showState() {
        Call c = CallService.current();
        if (c == null) return;
        String t = CallService.stateText(c);
        long since = c.getDetails().getConnectTimeMillis();
        if (c.getState() == Call.STATE_ACTIVE && since > 0)
            t += "  " + android.text.format.DateUtils.formatElapsedTime((System.currentTimeMillis() - since) / 1000);
        state.setText(t);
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

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private RippleDrawable press(int color) {
        return new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), circle(color), null);
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        return c;
    }

    private TextView text(LinearLayout p, int size, int color) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.topMargin = dp(8);
        p.addView(t, l);
        return t;
    }

    private LinearLayout row(LinearLayout p) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        p.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private ImageButton round(LinearLayout p, int icon, int size) {
        ImageButton x = new ImageButton(this);
        x.setImageResource(icon);
        x.setScaleType(ImageView.ScaleType.CENTER);
        p.addView(x, new LinearLayout.LayoutParams(dp(size), dp(size)));
        return x;
    }

    private ImageButton tool(LinearLayout p, int icon, String label) {
        LinearLayout box = column();
        ImageButton x = round(box, icon, 62);
        x.setContentDescription(label);
        x.setBackground(press(0x1FFFFFFF));
        text(box, 12, 0xB3FFFFFF).setText(label);
        p.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        return x;
    }

    private void active(ImageButton x, boolean on) {
        x.setBackground(press(on ? Color.WHITE : 0x1FFFFFFF));
        x.setColorFilter(on ? 0xFF0B1F4D : Color.WHITE);
    }
}
