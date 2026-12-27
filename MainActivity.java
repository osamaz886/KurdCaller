package com.osamaz.contacts;

import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.telecom.TelecomManager;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;
import org.json.JSONObject;

public class MainActivity extends BridgeActivity {
    private String pending = "";

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        getBridge().getWebView().addJavascriptInterface(this, "Native");
        pending = number(getIntent());
        getWindow().setStatusBarColor(0xFF0B1F4D);
        askPermissions();
    }

    private void askPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        java.util.ArrayList<String> need = new java.util.ArrayList<>();
        java.util.ArrayList<String> all = new java.util.ArrayList<>(java.util.Arrays.asList(
                "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS", "android.permission.CALL_PHONE", "android.permission.READ_CALL_LOG"));
        if (Build.VERSION.SDK_INT >= 33) all.add("android.permission.POST_NOTIFICATIONS");
        for (String p : all) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        if (need.isEmpty()) askRole();
        else requestPermissions(need.toArray(new String[0]), 5);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 6) getBridge().getWebView().evaluateJavascript("renderInbox()", null);
        if (code == 5 || code == 9) getBridge().getWebView().evaluateJavascript("renderLog()", null);
        if (code != 5) return;
        if (hasContacts()) getBridge().getWebView().evaluateJavascript("importPhone(false)", null);
        askRole();
    }

    // وێنە بچووکەکانی کۆنتاکتەکان: [[ژمارە, وێنە], ...]
    @JavascriptInterface
    public String photos() {
        org.json.JSONArray all = new org.json.JSONArray();
        if (!hasContacts()) return all.toString();
        try (android.database.Cursor c = getContentResolver().query(
                android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{"data1", "photo_thumb_uri"}, "photo_thumb_uri IS NOT NULL", null, null)) {
            while (c != null && all.length() < 500 && c.moveToNext()) {
                try (java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(c.getString(1)))) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                    all.put(new org.json.JSONArray().put(c.getString(0)).put("data:image/jpeg;base64,"
                            + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)));
                } catch (Exception e) { /* وێنەی تێکچوو */ }
            }
        } catch (Exception e) { /* بێ مۆڵەت */ }
        return all.toString();
    }

    @JavascriptInterface
    public boolean hasSms() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission("android.permission.READ_SMS") == PackageManager.PERMISSION_GRANTED;
    }

    @JavascriptInterface
    public void askSms() {
        if (Build.VERSION.SDK_INT >= 23)
            runOnUiThread(() -> requestPermissions(new String[]{"android.permission.READ_SMS"}, 6));
    }

    // تەنها لەناو مۆبایلەکەدا دەخوێنرێتەوە و بۆ هیچ شوێنێک نانێردرێت
    @JavascriptInterface
    public String sms() {
        org.json.JSONArray all = new org.json.JSONArray();
        if (!hasSms()) return all.toString();
        try (android.database.Cursor c = getContentResolver().query(Uri.parse("content://sms"),
                new String[]{"address", "body", "date", "type"}, null, null, "date DESC")) {
            while (c != null && all.length() < 800 && c.moveToNext()) {
                all.put(new JSONObject().put("a", c.getString(0) == null ? "" : c.getString(0))
                        .put("b", c.getString(1) == null ? "" : c.getString(1))
                        .put("d", c.getLong(2)).put("t", c.getInt(3)));
            }
        } catch (Exception e) { /* بێ مۆڵەت */ }
        return all.toString();
    }

    private android.media.MediaPlayer player;

    private int toneRes(int i) {
        return getResources().getIdentifier("tone" + i, "raw", getPackageName());
    }

    @JavascriptInterface
    public synchronized void playTone(int i) {
        stopTone();
        player = android.media.MediaPlayer.create(this, toneRes(i));
        if (player != null) player.start();
    }

    @JavascriptInterface
    public synchronized void stopTone() {
        if (player != null) player.release();
        player = null;
    }

    @Override
    public void onPause() {
        stopTone();
        super.onPause();
    }

    // ئاوازەکە دەکات بە زەنگی مۆبایلەکە (ئەندرۆید ١٠ بەرەو سەرەوە)
    @JavascriptInterface
    public String setTone(int i, String title) {
        if (Build.VERSION.SDK_INT < 29) return "fail";
        if (!android.provider.Settings.System.canWrite(this)) {
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
            return "perm";
        }
        try {
            ContentResolver cr = getContentResolver();
            Uri all = android.provider.MediaStore.Audio.Media.getContentUri(
                    android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY);
            boolean msg = i > 11;   // لەحنی نامە
            String file = (msg ? "Peywend_Loud_" + (i - 11) : "peywend_flow" + i) + ".wav";
            Uri uri = null;
            try (android.database.Cursor c = cr.query(all, new String[]{"_id"}, "_display_name=?", new String[]{file}, null)) {
                if (c != null && c.moveToFirst()) uri = ContentUris.withAppendedId(all, c.getLong(0));
            }
            if (uri == null) {
                ContentValues v = new ContentValues();
                v.put("_display_name", file);
                v.put("title", title);
                v.put("mime_type", "audio/x-wav");
                v.put(msg ? "is_notification" : "is_ringtone", true);
                v.put("relative_path", msg ? Environment.DIRECTORY_NOTIFICATIONS : Environment.DIRECTORY_RINGTONES);
                uri = cr.insert(all, v);
                try (java.io.InputStream in = getResources().openRawResource(toneRes(i));
                     java.io.OutputStream out = cr.openOutputStream(uri)) {
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
            }
            android.media.RingtoneManager.setActualDefaultRingtoneUri(this, msg ? android.media.RingtoneManager.TYPE_NOTIFICATION
                    : android.media.RingtoneManager.TYPE_RINGTONE, uri);
            return "ok";
        } catch (Exception e) {
            return "fail";
        }
    }

    @JavascriptInterface
    public boolean hasCallLog() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission("android.permission.READ_CALL_LOG") == PackageManager.PERMISSION_GRANTED;
    }

    @JavascriptInterface
    public void askCallLog() {
        if (Build.VERSION.SDK_INT >= 23)
            runOnUiThread(() -> requestPermissions(new String[]{"android.permission.READ_CALL_LOG"}, 9));
    }

    // تۆماری پەیوەندییەکان، تەنها لەناو مۆبایلەکەدا دەخوێنرێتەوە
    @JavascriptInterface
    public String callLog() {
        org.json.JSONArray all = new org.json.JSONArray();
        if (!hasCallLog()) return all.toString();
        try (android.database.Cursor c = getContentResolver().query(android.provider.CallLog.Calls.CONTENT_URI,
                new String[]{"number", "type", "date", "duration", "name"}, null, null, "date DESC")) {
            while (c != null && all.length() < 500 && c.moveToNext()) {
                all.put(new JSONObject().put("n", c.getString(0) == null ? "" : c.getString(0))
                        .put("t", c.getInt(1)).put("d", c.getLong(2)).put("s", c.getLong(3))
                        .put("c", c.getString(4) == null ? "" : c.getString(4)));
            }
        } catch (Exception e) { /* بێ مۆڵەت */ }
        return all.toString();
    }

    @JavascriptInterface
    public boolean hasContacts() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission("android.permission.READ_CONTACTS") == PackageManager.PERMISSION_GRANTED;
    }

    // چوونەژوورەوەی گووگڵ: تەنها مۆڵەتی بوخچەی تایبەتی ئەم ئەپە لە Drive
    @JavascriptInterface
    public void googleToken(boolean ask) {
        AuthorizationRequest req = AuthorizationRequest.builder()
                .setRequestedScopes(java.util.Collections.singletonList(
                        new Scope("https://www.googleapis.com/auth/drive.appdata")))
                .build();
        runOnUiThread(() -> Identity.getAuthorizationClient(this).authorize(req)
                .addOnSuccessListener(r -> {
                    if (!r.hasResolution()) sendToken(r.getAccessToken());
                    else if (!ask) sendToken(null);
                    else try {
                        startIntentSenderForResult(r.getPendingIntent().getIntentSender(), 8, null, 0, 0, 0);
                    } catch (IntentSender.SendIntentException e) { sendToken(null); }
                })
                .addOnFailureListener(e -> sendToken(null)));
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != 8) return;
        try {
            AuthorizationResult r = Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data);
            sendToken(r.getAccessToken());
        } catch (Exception e) { sendToken(null); }
    }

    private void sendToken(String token) {
        getBridge().getWebView().evaluateJavascript(
                "onGoogle(" + (token == null ? "''" : JSONObject.quote(token)) + ")", null);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String n = number(i);
        if (!n.isEmpty()) getBridge().getWebView().evaluateJavascript("dialFromIntent(" + JSONObject.quote(n) + ")", null);
    }

    private String number(Intent i) {
        Uri u = i == null ? null : i.getData();
        return u != null && "tel".equals(u.getScheme()) ? u.getSchemeSpecificPart() : "";
    }

    private void askRole() {
        SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE);
        if (p.getBoolean("asked", false) || Build.VERSION.SDK_INT < 29) return;
        RoleManager r = getSystemService(RoleManager.class);
        if (r.isRoleAvailable(RoleManager.ROLE_DIALER) && !r.isRoleHeld(RoleManager.ROLE_DIALER)) {
            p.edit().putBoolean("asked", true).apply();
            startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_DIALER), 7);
        }
    }

    @JavascriptInterface
    public String pending() {
        String n = pending;
        pending = "";
        return n;
    }

    @JavascriptInterface
    public void call(String n) {
        Uri u = Uri.fromParts("tel", n, null);
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.CALL_PHONE") == PackageManager.PERMISSION_GRANTED) {
            ((TelecomManager) getSystemService(TELECOM_SERVICE)).placeCall(u, new Bundle());
        } else {
            startActivity(new Intent(Intent.ACTION_DIAL, u));
        }
    }
}
