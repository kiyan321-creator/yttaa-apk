package com.yttaa.app;

import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String URL_GAME = "https://kiyan321-creator.github.io/yttaa/";
    private static final String URL_ANIME = "https://animasu.me/";
    private static final String URL_TIKTOK = "https://ssstik.io/";

    private DrawerLayout drawerLayout;
    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar webProgressBar;
    private TextView tvHeaderTitle;

    private LinearLayout panelDownloads;
    private LinearLayout containerDownloadList;
    private LinearLayout floatingDlBar;
    private TextView tvFloatingDlText;
    private ProgressBar pbFloatingDl;

    private ValueCallback<Uri[]> filePathCallback;
    private final List<Long> downloadIds = new ArrayList<>();
    private final Map<Long, Long> lastBytesMap = new HashMap<>();
    private final Map<Long, Long> lastTimeMap = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (filePathCallback == null) return;
                Uri[] results = null;
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String dataString = result.getData().getDataString();
                    if (dataString != null) {
                        results = new Uri[]{Uri.parse(dataString)};
                    }
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            });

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

        panelDownloads = findViewById(R.id.panelDownloads);
        containerDownloadList = findViewById(R.id.containerDownloadList);
        floatingDlBar = findViewById(R.id.floatingDlBar);
        tvFloatingDlText = findViewById(R.id.tvFloatingDlText);
        pbFloatingDl = findViewById(R.id.pbFloatingDl);

        setupWebView();
        setupNavigation();
        startDownloadTracker();

        webView.loadUrl(URL_GAME);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {}
                return true;
            }

            @Nullable
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString().toLowerCase(Locale.ROOT);
                if (u.contains("doubleclick") || u.contains("googlesyndication") ||
                    u.contains("popads") || u.contains("adsterra") || u.contains("exoclick")) {
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                swipeRefresh.setRefreshing(false);
                if (!url.contains("github.io")) {
                    String adCleanJs = "setInterval(function(){document.querySelectorAll('.kln,#overplay,#teaser1,#teaser2,#teaser3,.blox,.footercpm,.iklan,.ads,[id*=\"floatads\"]').forEach(e=>e.remove());},700);";
                    view.evaluateJavascript(adCleanJs, null);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    webProgressBar.setVisibility(View.VISIBLE);
                    webProgressBar.setProgress(newProgress);
                } else {
                    webProgressBar.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempWeb = new WebView(view.getContext());
                tempWeb.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        webView.loadUrl(req.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(tempWeb);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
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

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                enqueueNativeDownload(fileName, url, userAgent);
            }
        });

        swipeRefresh.setOnRefreshListener(() -> webView.reload());
    }

    private void setupNavigation() {
        findViewById(R.id.btnMenu).setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        findViewById(R.id.btnRefresh).setOnClickListener(v -> webView.reload());
        findViewById(R.id.btnOpenDl).setOnClickListener(v -> showDownloadPanel(true));
        findViewById(R.id.btnCloseDlPanel).setOnClickListener(v -> showDownloadPanel(false));

        findViewById(R.id.navGame).setOnClickListener(v -> {
            showDownloadPanel(false);
            tvHeaderTitle.setText("Yttaa — Katalog Game");
            webView.loadUrl(URL_GAME);
            drawerLayout.closeDrawer(GravityCompat.START);
        });
        findViewById(R.id.navAnime).setOnClickListener(v -> {
            showDownloadPanel(false);
            tvHeaderTitle.setText("Yttaa — Nonton Anime");
            webView.loadUrl(URL_ANIME);
            drawerLayout.closeDrawer(GravityCompat.START);
        });
        findViewById(R.id.navTiktok).setOnClickListener(v -> {
            showDownloadPanel(false);
            tvHeaderTitle.setText("Yttaa — TT Downloader");
            webView.loadUrl(URL_TIKTOK);
            drawerLayout.closeDrawer(GravityCompat.START);
        });
        findViewById(R.id.navDownloads).setOnClickListener(v -> {
            showDownloadPanel(true);
            drawerLayout.closeDrawer(GravityCompat.START);
        });
    }

    private void showDownloadPanel(boolean show) {
        panelDownloads.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) refreshDownloadUI();
    }

    private void enqueueNativeDownload(String title, String url, String userAgent) {
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) req.addRequestHeader("Cookie", cookies);
            if (userAgent != null) req.addRequestHeader("User-Agent", userAgent);

            String safeName = title.replaceAll("[^a-zA-Z0-9._-]", "_");
            req.setTitle(title);
            req.setDescription("Mengunduh melalui Yttaa");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName);

            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                long id = dm.enqueue(req);
                downloadIds.add(0, id);
                lastBytesMap.put(id, 0L);
                lastTimeMap.put(id, System.currentTimeMillis());
                Toast.makeText(this, "Mengunduh: " + title, Toast.LENGTH_SHORT).show();
                refreshDownloadUI();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Gagal memulai unduhan: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void startDownloadTracker() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshDownloadUI();
                handler.postDelayed(this, 700);
            }
        }, 700);
    }

    private void refreshDownloadUI() {
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return;

        boolean hasActive = false;
        if (panelDownloads.getVisibility() == View.VISIBLE) {
            containerDownloadList.removeAllViews();
        }

        if (downloadIds.isEmpty() && panelDownloads.getVisibility() == View.VISIBLE) {
            TextView empty = new TextView(this);
            empty.setText("Belum ada unduhan di sesi ini.\nSemua file game/video yang diunduh otomatis tercatat di sini dengan kecepatan real-time.");
            empty.setTextColor(Color.parseColor("#949EB8"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 80, 0, 0);
            containerDownloadList.addView(empty);
            floatingDlBar.setVisibility(View.GONE);
            return;
        }

        long now = System.currentTimeMillis();

        for (Long id : downloadIds) {
            DownloadManager.Query q = new DownloadManager.Query().setFilterById(id);
            try (Cursor c = dm.query(q)) {
                if (c != null && c.moveToFirst()) {
                    String title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long downloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));

                    int percent = (total > 0) ? (int) ((downloaded * 100L) / total) : 0;
                    boolean running = (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING);

                    long prevBytes = lastBytesMap.containsKey(id) ? lastBytesMap.get(id) : downloaded;
                    long prevTime = lastTimeMap.containsKey(id) ? lastTimeMap.get(id) : now;
                    long dt = Math.max(1, now - prevTime);
                    long speedBytesPerSec = Math.max(0, ((downloaded - prevBytes) * 1000L) / dt);
                    lastBytesMap.put(id, downloaded);
                    lastTimeMap.put(id, now);
                    String speedStr = formatSize(speedBytesPerSec) + "/s";

                    if (running && !hasActive) {
                        hasActive = true;
                        if (panelDownloads.getVisibility() != View.VISIBLE) {
                            floatingDlBar.setVisibility(View.VISIBLE);
                            pbFloatingDl.setProgress(percent);
                            tvFloatingDlText.setText("⏳ " + title + " • " + percent + "% (" + speedStr + ")");
                        }
                    }

                    if (panelDownloads.getVisibility() == View.VISIBLE) {
                        addDownloadCard(dm, id, title, status, downloaded, total, percent, speedStr);
                    }
                }
            } catch (Exception ignored) {}
        }

        if (!hasActive || panelDownloads.getVisibility() == View.VISIBLE) {
            floatingDlBar.setVisibility(View.GONE);
        }
    }

    private void addDownloadCard(DownloadManager dm, long id, String title, int status, long downloaded, long total, int percent, String speedStr) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(Color.parseColor("#141824"));
        card.setPadding(32, 28, 32, 28);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 22);
        card.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(14f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvInfo = new TextView(this);
        tvInfo.setPadding(0, 8, 0, 8);
        tvInfo.setTextSize(12f);

        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            tvInfo.setText("✓ Selesai • " + formatSize(total > 0 ? total : downloaded) + " (Ketuk untuk buka)");
            tvInfo.setTextColor(Color.parseColor("#00B894"));
            card.setOnClickListener(v -> {
                try {
                    Uri fileUri = dm.getUriForDownloadedFile(id);
                    if (fileUri != null) {
                        Intent open = new Intent(Intent.ACTION_VIEW);
                        open.setDataAndType(fileUri, dm.getMimeTypeForDownloadedFile(id));
                        open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(open);
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "File tersimpan di folder Download HP", Toast.LENGTH_SHORT).show();
                }
            });
        } else if (status == DownloadManager.STATUS_FAILED) {
            tvInfo.setText("✕ Unduhan gagal");
            tvInfo.setTextColor(Color.parseColor("#FF7675"));
        } else {
            tvInfo.setText("⏳ " + formatSize(downloaded) +
                    (total > 0 ? " / " + formatSize(total) : "") + " • " + percent + "% (" + speedStr + ")");
            tvInfo.setTextColor(Color.parseColor("#00CEC9"));
        }
        card.addView(tvInfo);

        if (status != DownloadManager.STATUS_SUCCESSFUL && status != DownloadManager.STATUS_FAILED) {
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(100);
            pb.setProgress(percent);
            card.addView(pb);
        }

        containerDownloadList.addView(card);
    }

    private String formatSize(long bytes) {
        if (bytes <= 0) return "0 KB";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    @Override
    public void onBackPressed() {
        if (panelDownloads.getVisibility() == View.VISIBLE) {
            showDownloadPanel(false);
        } else if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
