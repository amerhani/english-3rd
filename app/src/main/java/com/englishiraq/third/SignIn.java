package com.englishiraq.third;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.CancellationSignal;
import android.util.Base64;
import android.util.Log;

import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * One sign-in with the Google account already on the phone, so that subscribers can be counted.
 * Stored: collection subscribers_english3, one record per account id: platform, first date and email (the sign-in screen says so).
 */
final class SignIn {
    interface Done { void result(int r); }
    static final int IN = 0, CANCELLED = 1, NO_NET = 2, NO_GOOGLE = 3;

    /* off until the Firebase project's values are filled in (app/build.gradle) */
    static boolean on() { return !BuildConfig.FB_API_KEY.isEmpty() && !BuildConfig.FB_WEB_CLIENT.isEmpty(); }
    private static SharedPreferences box(Context c) { return c.getSharedPreferences("sign", Context.MODE_PRIVATE); }
    static boolean needed(Context c) { return on() && !box(c).getBoolean("in", false); }
    static void skip(Context c) { box(c).edit().putBoolean("in", true).putLong("asked", System.currentTimeMillis()).apply(); }
    /* phones that came in before emails were kept, or without an account: asked again, at most every three days; the book opens either way */
    static boolean again(Context c) {
        return on() && box(c).getBoolean("in", false) && !box(c).getBoolean("mail", false) && !box(c).contains("later")
                && System.currentTimeMillis() - box(c).getLong("asked", 0) > 3 * 86400000L;
    }

    static void start(Activity a, Done done) {
        if (!on()) { done.result(NO_GOOGLE); return; }
        GetCredentialRequest q = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(BuildConfig.FB_WEB_CLIENT).build()).build();
        CredentialManager.create(a).getCredentialAsync(a, q, new CancellationSignal(), Runnable::run,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse r) {
                        String t = null;
                        try { t = GoogleIdTokenCredential.createFrom(r.getCredential().getData()).getIdToken(); } catch (RuntimeException e) { Log.w("English3SignIn", e.toString()); }
                        if (t == null) a.runOnUiThread(() -> done.result(NO_GOOGLE)); else enter(a, t, done);
                    }
                    @Override public void onError(GetCredentialException e) {
                        Log.w("English3SignIn", e.getType() + " " + e.getMessage());
                        a.runOnUiThread(() -> { if (e instanceof GetCredentialCancellationException) done.result(CANCELLED); else older(a, done); });
                    }
                });
    }

    /* the older account screen: for phones whose Google services are old, and it offers to add an account when there is none */
    static final int ASK = 77;
    private static Done waiting;
    @SuppressWarnings("deprecation")
    private static void older(Activity a, Done done) {
        try {
            GoogleSignInOptions o = new GoogleSignInOptions.Builder().requestEmail().requestIdToken(BuildConfig.FB_WEB_CLIENT).build();
            waiting = done;
            a.startActivityForResult(GoogleSignIn.getClient(a, o).getSignInIntent(), ASK);
        } catch (RuntimeException e) { Log.w("English3SignIn", "older: " + e); waiting = null; done.result(NO_GOOGLE); }
    }

    @SuppressWarnings("deprecation")
    static void answer(Activity a, Intent data) {
        Done d = waiting; waiting = null;
        if (d == null) return;
        try {
            String t = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class).getIdToken();
            if (t == null) d.result(NO_GOOGLE); else enter(a, t, d);
        } catch (ApiException e) {
            Log.w("English3SignIn", "older: " + e);
            int c = e.getStatusCode();
            d.result(c == CommonStatusCodes.NETWORK_ERROR ? NO_NET : NO_GOOGLE);
        }
    }

    private static void enter(Activity a, String token, Done done) {
        Context app = a.getApplicationContext();
        new Thread(() -> {
            int out;
            try {
                JSONObject u = post(app, "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=" + BuildConfig.FB_API_KEY, "POST", null,
                        new JSONObject().put("postBody", "id_token=" + URLEncoder.encode(token, "UTF-8") + "&providerId=google.com")
                                .put("requestUri", "http://localhost").put("returnSecureToken", true));
                /* signed in: the book opens now; the record is written here, or at a later opening if this fails */
                box(app).edit().putBoolean("in", true).putString("later", u.getString("refreshToken")).apply();
                out = IN;
                try { record(app, u.getString("localId"), u.getString("idToken")); } catch (Exception e) { Log.w("English3SignIn", "record: " + e); }
            } catch (IOException e) { out = NO_NET; } catch (Exception e) { Log.w("English3SignIn", e.toString()); out = NO_GOOGLE; }
            int o = out;
            a.runOnUiThread(() -> done.result(o));
        }).start();
    }

    /* a record that could not be written at sign-in */
    static void retry(Context a) {
        Context app = a.getApplicationContext();
        String t = box(app).getString("later", null);
        if (!on() || t == null) return;
        new Thread(() -> {
            try {
                JSONObject r = post(app, "https://securetoken.googleapis.com/v1/token?key=" + BuildConfig.FB_API_KEY, "POST", null,
                        new JSONObject().put("grant_type", "refresh_token").put("refresh_token", t));
                record(app, r.getString("user_id"), r.getString("id_token"));
            } catch (Exception e) { /* next opening */ }
        }).start();
    }

    private static void record(Context c, String uid, String token) throws Exception {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        String email = new JSONObject(new String(Base64.decode(token.split("\\.")[1], Base64.URL_SAFE), "UTF-8")).getString("email");
        String doc = "https://firestore.googleapis.com/v1/projects/" + BuildConfig.FB_PROJECT + "/databases/(default)/documents/subscribers_english3/" + uid;
        JSONObject d = new JSONObject()
                .put("platform", new JSONObject().put("stringValue", "android"))
                .put("email", new JSONObject().put("stringValue", email));
        /* a record that exists keeps its first date; a new one is refused without a date, and is written whole */
        try { post(c, doc + "?updateMask.fieldPaths=platform&updateMask.fieldPaths=email", "PATCH", token, new JSONObject().put("fields", d)); }
        catch (IllegalStateException e) {
            post(c, doc, "PATCH", token, new JSONObject().put("fields", d.put("at", new JSONObject().put("timestampValue", f.format(new Date())))));
        }
        box(c).edit().remove("later").putBoolean("mail", true).apply();
    }

    private static JSONObject post(Context x, String url, String method, String token, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(15000); c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("X-Android-Package", x.getPackageName());
        c.setRequestProperty("X-Android-Cert", cert(x));
        if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
        c.getOutputStream().write(body.toString().getBytes("UTF-8"));
        int code = c.getResponseCode();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (InputStream i = code < 400 ? c.getInputStream() : c.getErrorStream()) { byte[] b = new byte[4096]; for (int n; i != null && (n = i.read(b)) > 0; ) o.write(b, 0, n); }
        if (code >= 400) throw new IllegalStateException(code + " " + o.toString("UTF-8"));
        return new JSONObject(o.toString("UTF-8"));
    }

    @SuppressWarnings("deprecation")
    private static String cert(Context c) throws Exception {
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
        StringBuilder s = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-1").digest(p.signatures[0].toByteArray())) s.append(String.format("%02X", b));
        return s.toString();
    }
}
