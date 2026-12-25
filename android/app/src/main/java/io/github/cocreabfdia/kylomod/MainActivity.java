package io.github.cocreabfdia.kylomod;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import com.getcapacitor.BridgeActivity;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebView webView = getBridge().getWebView();
        WebSettings settings = webView.getSettings();

        // Configuración para sesiones y login interno
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        // Normalizar User-Agent sin "; wv"
        String ua = settings.getUserAgentString();
        String cleanUa = (ua != null) ? ua.replace("; wv", "") : "";
        if (!cleanUa.isEmpty()) {
            settings.setUserAgentString(cleanUa);
        }

        // Cookies normales y de terceros
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        // Puente para descargas (.pmp / .sb3)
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
                    Toast.makeText(
                        MainActivity.this,
                        "Fallo en /signin (posible widgetId/CAPTCHA de la web)",
                        Toast.LENGTH_LONG
                    ).show();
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
                    "if (typeof window.widgetId === 'undefined') { window.widgetId = null; }" +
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
                    "})();";
                view.evaluateJavascript(js, null);
            }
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
    }
}
