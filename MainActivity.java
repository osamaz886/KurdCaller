package com.osamaz.contacts;

import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.telecom.TelecomManager;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import org.json.JSONObject;

public class MainActivity extends BridgeActivity {
    private String pending = "";

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        getBridge().getWebView().addJavascriptInterface(this, "Native");
        pending = number(getIntent());
        askPermissions();
    }

    private void askPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        java.util.ArrayList<String> need = new java.util.ArrayList<>();
        java.util.ArrayList<String> all = new java.util.ArrayList<>(java.util.Arrays.asList(
                "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS", "android.permission.CALL_PHONE"));
        if (Build.VERSION.SDK_INT >= 33) all.add("android.permission.POST_NOTIFICATIONS");
        for (String p : all) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        if (need.isEmpty()) askRole();
        else requestPermissions(need.toArray(new String[0]), 5);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 6) getBridge().getWebView().evaluateJavascript("renderInbox()", null);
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

    @JavascriptInterface
    public boolean hasContacts() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission("android.permission.READ_CONTACTS") == PackageManager.PERMISSION_GRANTED;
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
