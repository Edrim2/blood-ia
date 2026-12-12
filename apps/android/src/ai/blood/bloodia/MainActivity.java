package ai.blood.bloodia;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Thin WebView shell for blood-ia.
 *
 * The bloop server serves the built frontend itself, so the app only needs the
 * address of that server. The address is stored in SharedPreferences and can
 * be changed again through the gear button.
 */
public class MainActivity extends Activity {
    private static final String TAG = "BloodIA";
    private static final String PREFS = "blood_ia";
    private static final String KEY_URL = "server_url";
    private static final String DEFAULT_URL = "http://localhost:7878";

    private static final int COLOR_BG = 0xFF0E0E11;
    private static final int COLOR_CARD = 0xFF17171C;
    private static final int COLOR_STROKE = 0xFF2A2A33;
    private static final int COLOR_TEXT = 0xFFE6E6EB;
    private static final int COLOR_MUTED = 0xFF8B8B96;
    private static final int COLOR_ACCENT = 0xFFE0464B;

    private FrameLayout root;
    private SharedPreferences prefs;
    private WebView webView;
    private View setupView;
    private View gearView;
    private ProgressBar progress;
    private String serverUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        root = new FrameLayout(this);
        root.setBackgroundColor(COLOR_BG);
        setContentView(root);

        serverUrl = prefs.getString(KEY_URL, null);
        if (serverUrl == null || serverUrl.isEmpty()) {
            showSetup(DEFAULT_URL, false);
        } else {
            openServer(serverUrl);
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable roundedBox(int color, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(14));
        if (strokeColor != 0) {
            d.setStroke(dp(1), strokeColor);
        }
        return d;
    }

    private TextView text(String value, float size, int color) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private void showSetup(String currentUrl, boolean canDismiss) {
        if (webView != null) {
            webView.setVisibility(View.GONE);
        }
        if (gearView != null) {
            gearView.setVisibility(View.GONE);
        }
        if (setupView != null) {
            root.removeView(setupView);
        }

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(28);
        column.setPadding(pad, pad, pad, pad);

        TextView logo = text("blood-ia", 34, COLOR_TEXT);
        logo.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        column.addView(logo);

        TextView subtitle = text(
                "Conecte ao servidor que serve o blood-ia (frontend + API).",
                15, COLOR_MUTED);
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = dp(10);
        subtitleParams.bottomMargin = dp(26);
        column.addView(subtitle, subtitleParams);

        EditText input = new EditText(this);
        input.setHint("http://192.168.0.10:7878");
        input.setHintTextColor(COLOR_MUTED);
        input.setTextColor(COLOR_TEXT);
        input.setTextSize(16);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        input.setBackground(roundedBox(COLOR_CARD, COLOR_STROKE));
        input.setPadding(dp(16), dp(14), dp(16), dp(14));
        input.setText(currentUrl == null ? "" : currentUrl);
        input.selectAll();
        column.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = text(
                "Dica: em Wi-Fi use o IP do computador. O servidor precisa estar "
                        + "executando com o frontend compilado (frontend_dist).",
                13, COLOR_MUTED);
        LinearLayout.LayoutParams hintParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(12);
        hintParams.bottomMargin = dp(24);
        column.addView(hint, hintParams);

        Button connect = new Button(this);
        connect.setText("Conectar");
        connect.setTextSize(16);
        connect.setTextColor(Color.WHITE);
        connect.setAllCaps(false);
        connect.setBackground(roundedBox(COLOR_ACCENT, 0));
        LinearLayout.LayoutParams connectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        column.addView(connect, connectParams);

        Runnable connectAction = () -> {
            String url = normalize(input.getText().toString());
            if (url.isEmpty()) {
                input.setError("Informe o endereço do servidor");
                return;
            }
            prefs.edit().putString(KEY_URL, url).apply();
            openServer(url);
        };
        connect.setOnClickListener(v -> connectAction.run());
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                connectAction.run();
                return true;
            }
            return false;
        });

        if (canDismiss) {
            TextView cancel = text("Voltar", 14, COLOR_MUTED);
            cancel.setGravity(Gravity.CENTER);
            cancel.setPadding(0, dp(18), 0, 0);
            cancel.setOnClickListener(v -> {
                root.removeView(setupView);
                setupView = null;
                if (webView != null) {
                    webView.setVisibility(View.VISIBLE);
                }
                if (gearView != null) {
                    gearView.setVisibility(View.VISIBLE);
                }
            });
            column.addView(cancel);
        }

        setupView = column;
        root.addView(setupView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        input.requestFocus();
    }

    private String normalize(String raw) {
        String url = raw == null ? "" : raw.trim();
        if (url.isEmpty()) {
            return "";
        }
        if (!url.contains("://")) {
            url = "http://" + url;
        }
        while (url.endsWith("/") && url.length() > "https://x".length()) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private void ensureWebView() {
        if (webView != null) {
            return;
        }

        if (setupView != null) {
            root.removeView(setupView);
            setupView = null;
        }

        webView = new WebView(this);
        webView.setBackgroundColor(COLOR_BG);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setDefaultTextEncodingName("utf-8");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) {
                    return false;
                }
                String scheme = uri.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    if (serverUrl != null && !isSameServer(uri)) {
                        openExternally(uri);
                        return true;
                    }
                    return false;
                }
                openExternally(uri);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (progress != null) {
                    progress.setVisibility(View.GONE);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    showErrorPage(String.valueOf(error.getDescription()));
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                Log.d(TAG, message.message() + " (" + message.sourceId() + ":"
                        + message.lineNumber() + ")");
                return true;
            }
        });

        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        progressParams.gravity = Gravity.TOP;
        root.addView(progress, progressParams);

        TextView gear = text("\u2699", 22, COLOR_TEXT);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(roundedBox(0xCC17171C, COLOR_STROKE));
        gear.setOnClickListener(v -> showSetup(serverUrl, true));
        gearView = gear;
        FrameLayout.LayoutParams gearParams = new FrameLayout.LayoutParams(dp(40), dp(40));
        gearParams.gravity = Gravity.TOP | Gravity.END;
        gearParams.setMargins(0, dp(18), dp(10), 0);
        root.addView(gearView, gearParams);
    }

    private boolean isSameServer(Uri uri) {
        try {
            Uri base = Uri.parse(serverUrl);
            String baseHost = base.getHost();
            if (baseHost == null) {
                return true;
            }
            boolean sameHost = baseHost.equalsIgnoreCase(uri.getHost());
            int basePort = base.getPort();
            int port = uri.getPort();
            if (basePort == -1) {
                basePort = "https".equals(base.getScheme()) ? 443 : 80;
            }
            if (port == -1) {
                port = "https".equals(uri.getScheme()) ? 443 : 80;
            }
            return sameHost && basePort == port;
        } catch (Exception e) {
            return true;
        }
    }

    private void openExternally(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            startActivity(intent);
        } catch (Exception e) {
            Log.w(TAG, "Cannot open " + uri, e);
        }
    }

    private void openServer(String url) {
        serverUrl = normalize(url);
        prefs.edit().putString(KEY_URL, serverUrl).apply();
        ensureWebView();
        webView.setVisibility(View.VISIBLE);
        if (gearView != null) {
            gearView.setVisibility(View.VISIBLE);
        }
        if (progress != null) {
            progress.setVisibility(View.VISIBLE);
        }
        webView.loadUrl(serverUrl);
    }

    private void showErrorPage(String reason) {
        if (webView == null) {
            return;
        }
        String safeUrl = serverUrl == null ? "" : serverUrl;
        String html = "<!doctype html><html><head>"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<style>body{background:#0e0e11;color:#e6e6eb;font-family:sans-serif;"
                + "margin:0;padding:32px;text-align:center}h2{font-size:20px}"
                + "p{color:#8b8b96;font-size:14px;line-height:1.5}"
                + "code{color:#e6e6eb;background:#17171c;padding:2px 6px;border-radius:6px}"
                + "</style></head><body>"
                + "<h2>Não consegui conectar</h2>"
                + "<p>Verifique se o servidor do blood-ia está ligado e acessível "
                + "neste aparelho.</p>"
                + "<p><code>" + safeUrl + "</code></p>"
                + "<p>" + reason + "</p>"
                + "<p>Toque no <b>\u2699</b> no topo para corrigir o endereço.</p>"
                + "</body></html>";
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
        if (progress != null) {
            progress.setVisibility(View.GONE);
        }
    }

    @Override
    public void onBackPressed() {
        if (setupView != null) {
            if (webView != null) {
                root.removeView(setupView);
                setupView = null;
                webView.setVisibility(View.VISIBLE);
                if (gearView != null) {
                    gearView.setVisibility(View.VISIBLE);
                }
            } else {
                super.onBackPressed();
            }
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            root.removeView(webView);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
