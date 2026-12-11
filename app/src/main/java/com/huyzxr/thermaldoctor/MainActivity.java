package com.huyzxr.thermaldoctor;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Thermal Doctor — Edge-to-Edge iOS 18/26 Liquid Glass Native WebView Host (@huyzxr).
 * Zero background services; pauses telemetry automatically when backgrounded.
 */
public class MainActivity extends Activity {
    private WebView webView;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private int insetTopDp = 28;
    private int insetBottomDp = 16;
    private boolean pageReady = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window win = getWindow();
        win.setStatusBarColor(Color.TRANSPARENT);
        win.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            win.setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            win.setDecorFitsSystemWindows(false);
        } else {
            win.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        webView = new WebView(this);
        webView.setBackgroundColor(night ? Color.BLACK : Color.parseColor("#F2F2F7"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setCacheMode(WebSettings.LOAD_NO_CACHE);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(100);

        webView.addJavascriptInterface(new AppBridge(), "ThermalBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                pushInsetsToJs();
            }
        });

        webView.setOnApplyWindowInsetsListener((v, insets) -> {
            float density = getResources().getDisplayMetrics().density;
            if (density <= 0f) density = 1f;
            int topPx, bottomPx;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                topPx = sys.top;
                bottomPx = sys.bottom;
            } else {
                topPx = insets.getSystemWindowInsetTop();
                bottomPx = insets.getSystemWindowInsetBottom();
            }
            insetTopDp = Math.round(topPx / density);
            insetBottomDp = Math.round(bottomPx / density);
            pushInsetsToJs();
            return insets;
        });

        setContentView(webView);
        webView.post(() -> applySystemBarAppearance(night));
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void pushInsetsToJs() {
        if (!pageReady || webView == null) return;
        final String js = "document.documentElement.style.setProperty('--inset-top','" + insetTopDp + "px');"
                + "document.documentElement.style.setProperty('--inset-bottom','" + insetBottomDp + "px');";
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(js, null);
        });
    }

    private void applySystemBarAppearance(boolean isDark) {
        try {
            Window win = getWindow();
            if (win == null) return;
            View decor = win.getDecorView();
            if (decor == null) return;
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController ctrl = decor.getWindowInsetsController();
                if (ctrl != null) {
                    int lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    ctrl.setSystemBarsAppearance(isDark ? 0 : lightFlags, lightFlags);
                }
            } else {
                int flags = decor.getSystemUiVisibility();
                if (isDark) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                decor.setSystemUiVisibility(flags);
            }
            if (webView != null) {
                webView.setBackgroundColor(isDark ? Color.BLACK : Color.parseColor("#F2F2F7"));
            }
        } catch (Throwable ignored) {}
    }

    private void deliverJson(final String cbId, final JSONObject json) {
        String raw = json != null ? json.toString() : "{}";
        final String b64 = Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        final String safeId = cbId.replaceAll("[^A-Za-z0-9_]", "");
        runOnUiThread(() -> {
            if (webView != null && !isFinishing() && !isDestroyed()) {
                webView.evaluateJavascript("window.__tdResolve && window.__tdResolve('" + safeId + "','" + b64 + "');", null);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pageReady && webView != null) {
            webView.evaluateJavascript("window.__tdVisible && window.__tdVisible(true);", null);
        }
    }

    @Override
    protected void onPause() {
        if (pageReady && webView != null) {
            webView.evaluateJavascript("window.__tdVisible && window.__tdVisible(false);", null);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class AppBridge {
        @JavascriptInterface
        public void getLive(final String cbId, final boolean forceRootCheck) {
            executor.execute(() -> {
                JSONObject data = ThermalEngine.getLiveTelemetry(getApplicationContext(), forceRootCheck);
                deliverJson(cbId, data);
            });
        }

        @JavascriptInterface
        public void runDiagnosis(final String cbId) {
            executor.execute(() -> {
                JSONObject report = ThermalEngine.runDeepDiagnosis(getApplicationContext());
                deliverJson(cbId, report);
            });
        }

        @JavascriptInterface
        public void runFix(final String cbId, final String fixId, final String arg) {
            executor.execute(() -> {
                JSONObject res = FixExecutor.execute(fixId, arg);
                deliverJson(cbId, res);
            });
        }

        @JavascriptInterface
        public void setStatusBar(final boolean isDark) {
            runOnUiThread(() -> applySystemBarAppearance(isDark));
        }
    }
}
