package com.englishiraq.third;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;

/**
 * English for Iraq 3 as an Android app. Designed by Amer Hani.
 * A thin shell: the book is the live web app, so whatever is published there reaches this app by itself.
 * The web app keeps its page (service worker) and lessons (Cache storage) in this app's own storage, so they open offline.
 */
public class MainActivity extends Activity {
    private static final String LIVE = "https://amerhani.github.io/english-3rd/app/";
    /* {"code": 2, "url": "https://..."}: only needed when this shell itself must change */
    private static final String SHELL_VERSION = LIVE + "android.json";
    private static final long REFRESH_AFTER = BuildConfig.DEBUG ? 4000L : 20 * 60 * 1000L;
    /* the web app treats an installed app (navigator.standalone) as one that downloads the open unit by itself */
    private static final String INSTALLED =
            "try{Object.defineProperty(navigator,'standalone',{get:function(){return true}})}catch(e){}";

    private FrameLayout root;
    private WebView web;
    private View offline;
    private String home = LIVE;
    private boolean failed, early, asked;
    private long leftAt;
    private ConnectivityManager net;
    private final ConnectivityManager.NetworkCallback onNet = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { runOnUiThread(() -> { if (failed) load(); }); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true);
            String u = getIntent().getStringExtra("url");
            if (u != null && u.startsWith("http://localhost:")) home = u;
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.navy));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });
        setContentView(root);
        offline = offlineScreen();
        makeWeb();
        root.addView(offline);
        load();
        net = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (Build.VERSION.SDK_INT >= 24) try { net.registerDefaultNetworkCallback(onNet); } catch (RuntimeException e) { /* the button still works */ }
        checkShell();
    }

    private void makeWeb() {
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.navy));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        s.setUserAgentString(s.getUserAgentString().replace("; wv)", ")") + " English3App/" + BuildConfig.VERSION_CODE);
        Uri h = Uri.parse(home);
        String origin = h.getScheme() + "://" + h.getEncodedAuthority();
        early = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if (early) WebViewCompat.addDocumentStartJavaScript(web, INSTALLED, Collections.singleton(origin));
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) {
                if (!early) v.evaluateJavascript(INSTALLED, null);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (r.getUrl().toString().startsWith(home)) return false;
                if ("https".equals(r.getUrl().getScheme())) open(r.getUrl());
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) { failed = true; offline.setVisibility(View.VISIBLE); web.setVisibility(View.INVISIBLE); }
            }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, android.webkit.WebResourceResponse e) {
                if (r.isForMainFrame()) { failed = true; offline.setVisibility(View.VISIBLE); web.setVisibility(View.INVISIBLE); }
            }
            @Override public void onPageFinished(WebView v, String u) {
                if (!failed) { offline.setVisibility(View.GONE); web.setVisibility(View.VISIBLE); }
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                root.removeView(web); web.destroy(); makeWeb(); load(); return true;
            }
        });
        root.addView(web, 0, new FrameLayout.LayoutParams(-1, -1));
    }

    private void load() { failed = false; web.loadUrl(home); }

    private View offlineScreen() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(getColor(R.color.navy));
        int p = Math.round(24 * getResources().getDisplayMetrics().density);
        l.setPadding(p, p, p, p);
        TextView t = new TextView(this);
        t.setText(R.string.first_net); t.setTextColor(Color.WHITE); t.setTextSize(19); t.setGravity(Gravity.CENTER);
        t.setLineSpacing(0, 1.3f);
        Button b = new Button(this);
        b.setText(R.string.retry); b.setTextSize(18); b.setAllCaps(false); b.setMinHeight(p * 7 / 3); b.setPadding(p, 0, p, 0);
        b.setOnClickListener(v -> load());
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2);
        q.topMargin = p;
        l.addView(t); l.addView(b, q);
        l.setVisibility(View.GONE);
        l.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
        return l;
    }

    private void open(Uri u) { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { /* no browser */ } }

    /* the page moves back inside a lesson through its own history; on the first screen Back leaves the app */
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (!failed && web.canGoBack()) web.goBack(); else moveTaskToBack(true);
    }

    @Override protected void onStart() {
        super.onStart();
        web.onResume();
        /* an app left open for days would never ask for the new version: on the lessons list, look again */
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > REFRESH_AFTER)
            web.evaluateJavascript("(function(){var a=document.getElementById('app');if(navigator.onLine&&a&&a.dataset.v==='menu')location.reload()})()", null);
    }

    @Override protected void onStop() {
        web.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){m.pause()})", null);
        web.onPause();
        leftAt = SystemClock.elapsedRealtime();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (Build.VERSION.SDK_INT >= 24) try { net.unregisterNetworkCallback(onNet); } catch (RuntimeException e) { /* was not registered */ }
        root.removeView(web);
        web.destroy();
        super.onDestroy();
    }

    private void checkShell() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(SHELL_VERSION).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setUseCaches(false);
                if (c.getResponseCode() != 200) return;
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                try (InputStream i = c.getInputStream()) { byte[] a = new byte[2048]; for (int n; (n = i.read(a)) > 0 && o.size() < 20000; ) o.write(a, 0, n); }
                JSONObject j = new JSONObject(o.toString("UTF-8"));
                String u = j.getString("url");
                if (j.getInt("code") > BuildConfig.VERSION_CODE && (u.startsWith("https://amerhani.github.io/") || u.startsWith("https://github.com/amerhani/")))
                    runOnUiThread(() -> offer(u));
            } catch (Exception e) { /* offline or no file: nothing to offer */ }
        }).start();
    }

    private void offer(String u) {
        if (asked || isFinishing()) return;
        asked = true;
        new AlertDialog.Builder(this).setMessage(R.string.new_app)
                .setPositiveButton(R.string.get_it, (d, w) -> open(Uri.parse(u))).setNegativeButton(R.string.later, null).show();
    }
}
