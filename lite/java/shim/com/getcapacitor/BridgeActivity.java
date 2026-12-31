package com.getcapacitor;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** The app's one screen: a WebView with the web app from the APK, on Android's own (old) WebView. */
public class BridgeActivity extends Activity {
    private WebView web;
    private Bridge bridge;
    private Class<? extends Plugin> plugin;

    protected void registerPlugin(Class<? extends Plugin> p) { plugin = p; }

    @SuppressLint({ "SetJavaScriptEnabled", "AddJavascriptInterface" })
    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        web = new WebView(this);
        web.setBackgroundColor(0xFFF3F1EA);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        setContentView(web, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setSaveFormData(false);
        s.setTextZoom(100); // the app has its own "big text"
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            /** Only the app's own page is ever shown here. */
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return !url.startsWith(HOME); }
        });
        try {
            bridge = new Bridge(this, web, plugin.newInstance());
        } catch (Exception e) { throw new IllegalStateException(e); }
        web.addJavascriptInterface(bridge, "PingNative");
        bridge.start();
        web.loadUrl(HOME + "index.html");
    }

    private static final String HOME = "file:///android_asset/www/";

    @Override
    public void onBackPressed() { bridge.js("PingLite.back()"); }

    /** The middle key of the arrows is "OK": the page knows it as Enter. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_DPAD_CENTER) return super.dispatchKeyEvent(e);
        return super.dispatchKeyEvent(new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), KeyEvent.KEYCODE_ENTER, e.getRepeatCount(), e.getMetaState(),
            e.getDeviceId(), e.getScanCode(), e.getFlags(), e.getSource()));
    }

    /** The keypad's soft keys: "menu" is the ⋮ of the screen that is shown. */
    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) { bridge.js("PingLite.menu()"); return true; }
        return super.onKeyUp(code, e);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        bridge.result(code, result, data);
    }

    // MainActivity (shared with the regular app) opens these two up
    @Override public void onStart() { super.onStart(); }

    @Override public void onStop() { super.onStop(); }

    @Override
    protected void onPause() {
        bridge.js("PingLite.shown(false)");
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        bridge.js("PingLite.shown(true)");
    }

    @Override
    protected void onDestroy() {
        bridge.close();
        ((ViewGroup) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }
}
