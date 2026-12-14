
package com.yttaa.app;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.DownloadListener;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final String URL_GAME =
            "https://kiyan321-creator.github.io/yttaa/";

    private static final String URL_ANIME =
            "https://anichin.my/";

    private static final String URL_WHATSAPP_CHANNEL =
            "https://whatsapp.com/channel/0029Vb90uvzGufItE8hVA60B";

    private static final String URL_TIKTOK_SUPPORT =
            "https://www.tiktok.com/@rakiyansandyosavo?_r=1&_t=ZS-9C77tVhvYXu";

    // Daftar domain iklan yang dikenal
    private static final Set<String> AD_HOSTS = new HashSet<>(
            Arrays.asList(
                    "doubleclick.net",
                    "googlesyndication.com",
                    "googleadservices.com",
                    "adservice.google.com",
                    "popads.net",
                    "popcash.net",
                    "adsterra.com"
            )
    );

    private DrawerLayout drawerLayout;
    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar webProgressBar;
    private TextView tvHeaderTitle;

    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private FrameLayout customViewContainer;
    private int originalSystemUiVisibility;

    private ValueCallback<Uri[]> filePathCallback;

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {

                        if (filePathCallback == null) return;

                        Uri[] results = null;

                        if (result.getResultCode() == RESULT_OK
                                && result.getData() != null) {

                            String dataString =
                                    result.getData().getDataString();

                            if (dataString != null) {
                                results = new Uri[]{
                                        Uri.parse(dataString)
                                };
                            }
                        }

                        filePathCallback.onReceiveValue(results);
                        filePathCallback = null;
                    }
            );

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        drawerLayout = findViewById(R.id.drawerLayout);
        webView = findViewById(R.id.webView);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        webProgressBar = findViewById(R.id.webProgressBar);
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);

        setupFullscreenContainer();
        setupWebView();
        setupNavigation();
        setupBackNavigation();

        if (tvHeaderTitle != null) {
            tvHeaderTitle.setText("Yttaa — Katalog Game");
        }

        if (webView != null) {
            webView.loadUrl(URL_GAME);
        }
    }

    private void setupFullscreenContainer() {

        ViewGroup decorOrContent =
                findViewById(android.R.id.content);

        if (decorOrContent == null) return;

        customViewContainer = new FrameLayout(this);
        customViewContainer.setBackgroundColor(Color.BLACK);
        customViewContainer.setVisibility(View.GONE);

        decorOrContent.addView(
                customViewContainer,
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );
    }

    private void setupBackNavigation() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        if (isInFullscreenVideo()) {

                            hideCustomVideoView();

                        } else if (drawerLayout != null
                                && drawerLayout.isDrawerOpen(
                                GravityCompat.START)) {

                            drawerLayout.closeDrawer(
                                    GravityCompat.START
                            );

                        } else if (webView != null
                                && webView.canGoBack()) {

                            webView.goBack();

                        } else {

                            setEnabled(false);
                            getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                }
        );
    }

    public boolean isInFullscreenVideo() {
        return customVideoView != null;
    }

    private void showCustomVideoView(
            View view,
            WebChromeClient.CustomViewCallback callback) {

        if (customVideoView != null) {
            if (callback != null) {
                callback.onCustomViewHidden();
            }
            return;
        }

        if (drawerLayout != null
                && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }

        if (swipeRefresh != null) {
            swipeRefresh.setRefreshing(false);
            swipeRefresh.setEnabled(false);
        }

        customVideoView = view;
        customViewCallback = callback;

        if (customViewContainer != null) {

            customViewContainer.removeAllViews();

            customViewContainer.addView(
                    customVideoView,
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

            customViewContainer.setVisibility(View.VISIBLE);
            customViewContainer.bringToFront();
        }

        if (drawerLayout != null) {
            drawerLayout.setVisibility(View.INVISIBLE);
        }

        setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        );

        applyFullscreenSystemBars(true);
    }

    private void hideCustomVideoView() {

        if (customVideoView == null) return;

        applyFullscreenSystemBars(false);

        setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        );

        if (customViewContainer != null) {
            customViewContainer.removeAllViews();
            customViewContainer.setVisibility(View.GONE);
        }

        customVideoView = null;

        if (drawerLayout != null) {
            drawerLayout.setVisibility(View.VISIBLE);
        }

        if (swipeRefresh != null) {
            swipeRefresh.setEnabled(true);
        }

        if (customViewCallback != null) {
            try {
                customViewCallback.onCustomViewHidden();
            } catch (Exception ignored) {
            }

            customViewCallback = null;
        }
    }

    private void applyFullscreenSystemBars(boolean enableFullscreen) {

        Window window = getWindow();

        if (window == null) return;

        if (enableFullscreen) {
            window.addFlags(
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        } else {
            window.clearFlags(
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {

            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(
                            window,
                            window.getDecorView()
                    );

            if (controller != null) {

                if (enableFullscreen) {

                    controller.setSystemBarsBehavior(
                            WindowInsetsControllerCompat
                                    .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    );

                    controller.hide(
                            WindowInsetsCompat.Type.systemBars()
                    );

                } else {

                    controller.show(
                            WindowInsetsCompat.Type.systemBars()
                    );
                }
            }

        } else {

            View decorView = window.getDecorView();

            if (enableFullscreen) {

                originalSystemUiVisibility =
                        decorView.getSystemUiVisibility();

                decorView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                );

            } else {

                decorView.setSystemUiVisibility(
                        originalSystemUiVisibility
                );
            }
        }
    }

    private boolean isDownloadUrl(String url) {

        if (url == null || url.trim().isEmpty()) return false;

        String lower = url.toLowerCase(Locale.ROOT);

        return lower.contains("mediafire")
                || lower.contains("drive.google.com")
                || lower.contains("mega.nz")
                || lower.endsWith(".apk")
                || lower.endsWith(".zip")
                || lower.endsWith(".rar")
                || lower.endsWith(".7z")
                || lower.endsWith(".xapk")
                || lower.endsWith(".obb");
    }

    private boolean isBlockedAdHost(String host) {

        if (host == null || host.isEmpty()) return false;

        String normalized = host.toLowerCase(Locale.ROOT);

        for (String blocked : AD_HOSTS) {

            if (normalized.equals(blocked)
                    || normalized.endsWith("." + blocked)) {
                return true;
            }
        }

        return false;
    }

    private void openUrlExternally(String url) {

        if (url == null || url.trim().isEmpty()) return;

        try {

            if (url.startsWith("intent://")) {

                Intent parsed = Intent.parseUri(
                        url,
                        Intent.URI_INTENT_SCHEME
                );

                if (parsed != null) {

                    parsed.addCategory(Intent.CATEGORY_BROWSABLE);
                    parsed.setComponent(null);

                    startActivity(parsed);
                    return;
                }
            }

            Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(url)
            );

            intent.addCategory(Intent.CATEGORY_BROWSABLE);

            startActivity(intent);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Tidak dapat membuka tautan eksternal",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {

        if (webView == null) return;

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMediaPlaybackRequiresUserGesture(false);

        settings.setMixedContentMode(
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        );

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    WebResourceRequest request) {

                String url = request.getUrl().toString();

                if (!url.startsWith("http://")
                        && !url.startsWith("https://")) {

                    openUrlExternally(url);
                    return true;
                }

                if (isDownloadUrl(url)) {
                    openUrlExternally(url);
                    return true;
                }

                // Semua halaman HTTP/HTTPS tetap di dalam aplikasi.
                return false;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view,
                    WebResourceRequest request) {

                String host = request.getUrl().getHost();

                if (isBlockedAdHost(host)) {

                    return new WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            new ByteArrayInputStream(new byte[0])
                    );
                }

                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {

                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(false);
                }

                if (tvHeaderTitle != null) {

                    if (url != null && url.contains("anichin.my")) {
                        tvHeaderTitle.setText("Yttaa — Anime");
                    } else {
                        tvHeaderTitle.setText("Yttaa — Katalog Game");
                    }
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public void onShowCustomView(
                    View view,
                    CustomViewCallback callback) {

                showCustomVideoView(view, callback);
            }

            @Override
            public void onHideCustomView() {
                hideCustomVideoView();
            }

            @Override
            public void onProgressChanged(
                    WebView view,
                    int newProgress) {

                if (webProgressBar == null) return;

                if (newProgress < 100) {

                    webProgressBar.setVisibility(View.VISIBLE);
                    webProgressBar.setProgress(newProgress);

                } else {

                    webProgressBar.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params) {

                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }

                filePathCallback = callback;

                Intent intent = params.createIntent();

                try {

                    fileChooserLauncher.launch(intent);

                } catch (Exception e) {

                    filePathCallback = null;
                    return false;
                }

                return true;
            }
        });

        webView.setDownloadListener(
                new DownloadListener() {

                    @Override
                    public void onDownloadStart(
                            String url,
                            String userAgent,
                            String contentDisposition,
                            String mimeType,
                            long contentLength) {

                        openUrlExternally(url);
                    }
                }
        );

        if (swipeRefresh != null) {

            swipeRefresh.setOnRefreshListener(() -> {

                if (!isInFullscreenVideo()) {
                    webView.reload();
                } else {
                    swipeRefresh.setRefreshing(false);
                }
            });
        }
    }

    private void setupNavigation() {

        View btnMenu = findViewById(R.id.btnMenu);

        if (btnMenu != null && drawerLayout != null) {

            btnMenu.setOnClickListener(
                    v -> drawerLayout.openDrawer(GravityCompat.START)
            );
        }

        View btnRefresh = findViewById(R.id.btnRefresh);

        if (btnRefresh != null && webView != null) {

            btnRefresh.setOnClickListener(v -> webView.reload());
        }

        // Menu Anime
        View navAnime = findViewById(R.id.navAnime);

        if (navAnime != null && webView != null) {

            navAnime.setOnClickListener(v -> {

                if (tvHeaderTitle != null) {
                    tvHeaderTitle.setText("Yttaa — Anime");
                }

                webView.loadUrl(URL_ANIME);

                if (drawerLayout != null) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }
            });
        }

        // Menu WhatsApp
        View navJoinChannel = findViewById(R.id.navJoinChannel);

        if (navJoinChannel != null) {

            navJoinChannel.setOnClickListener(v -> {

                if (drawerLayout != null) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }

                openUrlExternally(URL_WHATSAPP_CHANNEL);
            });
        }

        // Menu TikTok
        View navSupportTiktok = findViewById(R.id.navSupportTiktok);

        if (navSupportTiktok != null) {

            navSupportTiktok.setOnClickListener(v -> {

                if (drawerLayout != null) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }

                openUrlExternally(URL_TIKTOK_SUPPORT);
            });
        }

        // Menu Katalog Game
        View navEnterWeb = findViewById(R.id.navEnterWeb);

        if (navEnterWeb != null && webView != null) {

            navEnterWeb.setOnClickListener(v -> {

                if (tvHeaderTitle != null) {
                    tvHeaderTitle.setText("Yttaa — Katalog Game");
                }

                webView.loadUrl(URL_GAME);

                if (drawerLayout != null) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }
            });
        }
    }

    @Override
    protected void onDestroy() {

        if (isInFullscreenVideo()) {
            hideCustomVideoView();
        }

        if (webView != null) {
            webView.destroy();
            webView = null;
        }

        super.onDestroy();
    }
}
