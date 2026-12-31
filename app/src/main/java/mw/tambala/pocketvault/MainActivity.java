package mw.tambala.pocketvault;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;

/** The PocketVault web app, plus a bridge for the Airtel Money alerts. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Uri home = Uri.parse(BuildConfig.APP_URL);
        web = new WebView(this);
        setContentView(web);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                String page = "<meta name='viewport' content='width=device-width'><body style='background:#08503b;color:#fff;"
                        + "font-family:sans-serif;text-align:center;padding:30vh 24px 0'><h2>Can't reach PocketVault</h2>"
                        + "<p>Check your connection. Your money is not affected.</p><a href='" + BuildConfig.APP_URL
                        + "' style='display:inline-block;background:#f4c95d;color:#2b2105;padding:14px 28px;border-radius:16px;"
                        + "font-weight:bold;text-decoration:none'>Try again</a>";
                view.loadDataWithBaseURL(null, page, "text/html", "utf-8", null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (home.getHost().equals(url.getHost()) && "https".equals(url.getScheme())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (Exception ignored) {
                    // No app can open this link.
                }
                return true;
            }
        });

        // Only pages from our own server can talk to the bridge.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            String origin = home.getScheme() + "://" + home.getAuthority();
            WebViewCompat.addWebMessageListener(web, "PocketVaultAndroid", Collections.singleton(origin),
                    (view, message, source, isMainFrame, reply) -> {
                        if (!isMainFrame) return;
                        try {
                            JSONObject ask = new JSONObject(String.valueOf(message.getData()));
                            String action = ask.optString("action");
                            if (action.equals("done")) AlertStore.done(this, ask.optString("text"));
                            if (action.equals("settings")) startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                            JSONObject answer = new JSONObject().put("id", ask.optInt("id")).put("access", hasAccess());
                            if (action.equals("list")) answer.put("alerts", AlertStore.waiting(this));
                            reply.postMessage(answer.toString());
                        } catch (JSONException ignored) {
                            // Not a request we understand.
                        }
                    });
        }

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 1);
        }
        web.loadUrl(BuildConfig.APP_URL);
    }

    private boolean hasAccess() {
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        String mine = new ComponentName(this, AlertListener.class).flattenToString();
        return enabled != null && enabled.contains(mine);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript("window.dispatchEvent(new Event('pv-resume'))", null);
    }

    @Override
    public void onBackPressed() {
        // The page closes what is open or goes Home; only then does Back leave.
        web.evaluateJavascript("window.pvBack ? window.pvBack() : false", handled -> {
            if ("true".equals(handled)) return;
            if (web.canGoBack()) web.goBack();
            else finish();
        });
    }
}
