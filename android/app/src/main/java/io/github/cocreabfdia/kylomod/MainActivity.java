package io.github.cocreabfdia.kylomod;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.getcapacitor.BridgeActivity;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BridgeActivity {
    private final List<String> dbgLogs = new ArrayList<>();
    private TextView dbgPanel;
    private ScrollView dbgScroll;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebView webView = getBridge().getWebView();
        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        String ua = settings.getUserAgentString();
        String cleanUa = (ua != null) ? ua.replace("; wv", "") : "";
        if (!cleanUa.isEmpty()) {
            settings.setUserAgentString(cleanUa);
        }

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        setupDebugOverlay();
        webView.addJavascriptInterface(new DownloadBridge(), "AndroidDownloader");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView popupView = new WebView(MainActivity.this);
                WebSettings pSettings = popupView.getSettings();
                pSettings.setJavaScriptEnabled(true);
                pSettings.setDomStorageEnabled(true);
                pSettings.setDatabaseEnabled(true);
                pSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
                if (!cleanUa.isEmpty()) {
                    pSettings.setUserAgentString(cleanUa);
                }
                cookieManager.setAcceptCookie(true);
                cookieManager.setAcceptThirdPartyCookies(popupView, true);

                popupView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        String url = request.getUrl().toString();
                        view.loadUrl(url);
                        CookieManager.getInstance().flush();
                        return true;
                    }

                    @Override
                    public void onPageFinished(WebView v, String url) {
                        super.onPageFinished(v, url);
                        CookieManager.getInstance().flush();
                    }
                });

                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popupView);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                if (message != null && message.trim().equals("error:")) {
                    pushDbg("ALERT error: en " + url);
                    result.confirm();
                    return true;
                }
                return super.onJsAlert(view, url, message, result);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();

                String js = "(function() {" +
                    "if (window.__kyloDL) return; window.__kyloDL = true;" +
                    "document.addEventListener('click', function(e) {" +
                    "  var a = e.target.closest('a');" +
                    "  if (!a || !a.href) return;" +
                    "  var href = a.href;" +
                    "  if (href.startsWith('blob:') || href.startsWith('data:')) {" +
                    "    e.preventDefault();" +
                    "    var name = a.getAttribute('download') || 'proyecto.pmp';" +
                    "    fetch(href).then(r => r.blob()).then(b => {" +
                    "      var reader = new FileReader();" +
                    "      reader.onloadend = function() {" +
                    "        var base64 = reader.result.split(',')[1];" +
                    "        AndroidDownloader.saveFile(base64, name, b.type || 'application/octet-stream');" +
                    "      };" +
                    "      reader.readAsDataURL(b);" +
                    "    });" +
                    "  }" +
                    "}, true);" +
                    "function isNoise(u) {" +
                    "  return /google-analytics|googletagmanager|doubleclick|\\/g\\/collect/i.test(String(u || ''));" +
                    "}" +
                    "function report(tag, msg) {" +
                    "  if (isNoise(msg)) return;" +
                    "  try { if (window.AndroidDownloader && AndroidDownloader.logError) AndroidDownloader.logError(tag + ': ' + msg); } catch (e) {}" +
                    "}" +
                    "window.addEventListener('error', function(e) {" +
                    "  report('ERR', (e.message || 'sin msg') + ' @ ' + (e.filename || '') + ':' + (e.lineno || 0));" +
                    "});" +
                    "window.addEventListener('unhandledrejection', function(e) {" +
                    "  var r = e.reason;" +
                    "  report('PROMISE', (r && (r.message || r.toString())) || 'rechazo vacío');" +
                    "});" +
                    "var origFetch = window.fetch;" +
                    "if (origFetch) {" +
                    "  window.fetch = function() {" +
                    "    var url = arguments[0] && arguments[0].url ? arguments[0].url : String(arguments[0]);" +
                    "    if (isNoise(url)) return origFetch.apply(this, arguments);" +
                    "    return origFetch.apply(this, arguments).then(function(res) {" +
                    "      if (!res.ok) report('HTTP ' + res.status, url);" +
                    "      return res;" +
                    "    }).catch(function(err) {" +
                    "      report('FETCH_FAIL', url + ' -> ' + (err && err.message ? err.message : err));" +
                    "      throw err;" +
                    "    });" +
                    "  };" +
                    "}" +
                    "})();";
                view.evaluateJavascript(js, null);
            }
        });
    }

    private void setupDebugOverlay() {
        ViewGroup root = findViewById(android.R.id.content);
        dbgScroll = new ScrollView(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            420,
            Gravity.BOTTOM
        );
        dbgScroll.setLayoutParams(params);
        dbgScroll.setBackgroundColor(Color.parseColor("#E6111111"));
        dbgScroll.setVisibility(ScrollView.GONE);

        dbgPanel = new TextView(this);
        dbgPanel.setTextColor(Color.parseColor("#7CFF7C"));
        dbgPanel.setTextSize(12f);
        dbgPanel.setPadding(24, 18, 24, 18);
        dbgPanel.setOnClickListener(v -> {
            String all = String.join("\n", dbgLogs);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("KyloMod DBG", all));
            }
            Toast.makeText(this, "Logs copiados al portapapeles", Toast.LENGTH_SHORT).show();
        });
        dbgPanel.setOnLongClickListener(v -> {
            dbgScroll.setVisibility(ScrollView.GONE);
            return true;
        });

        dbgScroll.addView(dbgPanel);
        root.addView(dbgScroll);
    }

    private void pushDbg(String line) {
        runOnUiThread(() -> {
            dbgLogs.add(line);
            if (dbgLogs.size() > 30) {
                dbgLogs.remove(0);
            }
            dbgPanel.setText("Toca para copiar | Mantén para ocultar\n" + String.join("\n", dbgLogs));
            dbgScroll.setVisibility(ScrollView.VISIBLE);
            dbgScroll.post(() -> dbgScroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    @Override
    public void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    public class DownloadBridge {
        @JavascriptInterface
        public void saveFile(String base64Data, String fileName, String mimeType) {
            try {
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                    values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri != null) {
                        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                            out.write(bytes);
                        }
                    }
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Guardado en Descargas: " + fileName, Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Error al guardar: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }

        @JavascriptInterface
        public void logError(String detail) {
            pushDbg("[DBG] " + detail);
        }
    }
}
