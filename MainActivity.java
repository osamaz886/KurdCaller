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
        askRole();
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
