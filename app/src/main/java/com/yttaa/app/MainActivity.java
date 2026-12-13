package com.yttaa.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private static final String URL_ANIMASU = "https://animasu.me/";
    private static final String URL_ANICHIN = "https://anichin.com.co/";
    private static final String URL_ANOBOY = "https://anoboy.at/";
    private static final String URL_TIKTOK = "https://ssstik.io/id";
    private static final String URL_YOUTUBE = "https://savefrom.co.id/youtube-video-downloader";

    private static final String[] AD_BLOCK_KEYWORDS = {
            "doubleclick", "googlesyndication", "googleadservices", "googletagmanager",
            "popads", "popcash", "adsterra", "exoclick", "propellerads", "hilltopads",
            "juicyads", "mgid", "taboola", "outbrain", "revcontent", "trafficjunky",
            "adcash", "bidvertiser", "clickadu", "pushame", "notifpush", "onclkds",
            "tsyndicate", "a-ads", "coinzilla", "histats", "shinystat", "adsco.re",
            "acscdn", "dtscout", "trafficstars", "ero-advertising", "plugrush"
    };

    private static final String[][] TEBAK_ABSURD = {
            {"Kenapa ayam menyeberang jalan?", "Karena di seberang lagi ada promo nasi kucing."},
            {"Apa bedanya kucing sama kulkas?", "Kucing ngeong, kulkas nge-freeze pas tagihan listrik naik."},
            {"Benda apa yang makin dipotong makin panjang?", "Bayangan pas sore-sore sambil mikirin nasib."},
            {"Kenapa nyamuk bunyinya ngiiing?", "Karena lagi nyetel nada dering sebelum nyedot darah."},
            {"Buah apa yang paling sering galau?", "Apel—karena sering dibandingin sama mangga."},
            {"Hewan apa yang jago main futsal?", "Kucing garong—posisinya kiper karena refleknya cepet pas lihat ikan."},
            {"Kenapa semut jalannya baris-berbaris?", "Karena kalau jalan sendiri-sendiri takut nyasar ke gelas kopi."},
            {"Apa persamaan kamu sama Wi-Fi?", "Kalau sinyalnya lemah langsung bikin emosi satu rumah."},
            {"Kenapa pintu kulkas kalau ditutup pelan?", "Takut ada yang bangun padahal di dalam cuma ada es batu."},
            {"Ikan apa yang paling susah ditebak?", "Ikan-nya lagi sembunyi di balik kalimat ini."}
    };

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

    private FrameLayout extraFeatureContainer;
    private int currentAbsurdIndex = 0;
    private int absurdScore = 0;
    private final Random random = new Random();

    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private FrameLayout customViewContainer;
    private int originalSystemUiVisibility;

    private ValueCallback<Uri[]> filePathCallback;
    private final List<Long> downloadIds = new ArrayList<>();
    private final List<SavedBlobItem> savedBlobItems = new ArrayList<>();
    private final Map<Long, Long> lastBytesMap = new HashMap<>();
    private final Map<Long, Long> lastTimeMap = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private static class SavedBlobItem {
        final String title;
        final String sizeText;
        final Uri uri;
        final String mimeType;

        SavedBlobItem(String title, String sizeText, Uri uri, String mimeType) {
            this.title = title;
            this.sizeText = sizeText;
            this.uri = uri;
            this.mimeType = mimeType;
        }
    }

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

        setupFullscreenContainer();
        setupExtraFeatureContainer();
        requestLegacyStoragePermissionIfNeeded();
        setupWebView();
        setupNavigation();
        setupBackNavigation();
        startDownloadTracker();

        tvHeaderTitle.setText("Yttaa — Animasu");
        webView.loadUrl(URL_ANIMASU);
    }

    private void setupExtraFeatureContainer() {
        ViewGroup decorOrContent = findViewById(android.R.id.content);
        extraFeatureContainer = new FrameLayout(this);
        extraFeatureContainer.setBackgroundColor(Color.parseColor("#0D1017"));
        extraFeatureContainer.setVisibility(View.GONE);
        decorOrContent.addView(
                extraFeatureContainer,
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );
    }

    private boolean isExtraFeatureVisible() {
        return extraFeatureContainer != null && extraFeatureContainer.getVisibility() == View.VISIBLE;
    }

    private void hideExtraFeature() {
        if (extraFeatureContainer != null) {
            extraFeatureContainer.removeAllViews();
            extraFeatureContainer.setVisibility(View.GONE);
        }
    }

    private void openUrlInWebView(String url, String title) {
        hideExtraFeature();
        showDownloadPanel(false);
        if (tvHeaderTitle != null) {
            tvHeaderTitle.setText(title);
        }
        webView.loadUrl(url);
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
    }

    private void showAbsurdGameView() {
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
        showDownloadPanel(false);
        tvHeaderTitle.setText("Yttaa — Tebak Absurd");

        extraFeatureContainer.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1017"));
        scroll.setPadding(36, 40, 36, 40);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView tvBadge = new TextView(this);
        tvBadge.setText("MINI-GAME • TEBAK-TEBAKAN ABSURD");
        tvBadge.setTextColor(Color.parseColor("#00CEC9"));
        tvBadge.setTextSize(12f);
        tvBadge.setTypeface(null, Typeface.BOLD);
        box.addView(tvBadge);

        TextView tvScore = new TextView(this);
        tvScore.setText("Skor iseng: " + absurdScore);
        tvScore.setTextColor(Color.parseColor("#949EB8"));
        tvScore.setTextSize(13f);
        tvScore.setPadding(0, 6, 0, 20);
        box.addView(tvScore);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(Color.parseColor("#161B29"));
        card.setPadding(32, 32, 32, 32);

        TextView tvQuestion = new TextView(this);
        tvQuestion.setTextColor(Color.WHITE);
        tvQuestion.setTextSize(17f);
        tvQuestion.setTypeface(null, Typeface.BOLD);
        card.addView(tvQuestion);

        TextView tvAnswer = new TextView(this);
        tvAnswer.setTextColor(Color.parseColor("#FFD166"));
        tvAnswer.setTextSize(15f);
        tvAnswer.setPadding(0, 18, 0, 6);
        tvAnswer.setVisibility(View.GONE);
        card.addView(tvAnswer);

        box.addView(card);

        Button btnReveal = new Button(this);
        btnReveal.setText("Buka Jawaban (+1 Skor)");
        btnReveal.setBackgroundColor(Color.parseColor("#00B894"));
        btnReveal.setTextColor(Color.parseColor("#0D1017"));
        btnReveal.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lpBtn1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBtn1.setMargins(0, 24, 0, 12);
        btnReveal.setLayoutParams(lpBtn1);
        box.addView(btnReveal);

        Button btnNext = new Button(this);
        btnNext.setText("Acak Soal Absurd Lain");
        btnNext.setBackgroundColor(Color.parseColor("#252D42"));
        btnNext.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lpBtn2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBtn2.setMargins(0, 0, 0, 12);
        btnNext.setLayoutParams(lpBtn2);
        box.addView(btnNext);

        Button btnBack = new Button(this);
        btnBack.setText("Kembali Nonton");
        btnBack.setBackgroundColor(Color.parseColor("#161B29"));
        btnBack.setTextColor(Color.parseColor("#949EB8"));
        box.addView(btnBack);

        final boolean[] answerShown = {false};
        Runnable renderQuestion = () -> {
            tvQuestion.setText(TEBAK_ABSURD[currentAbsurdIndex][0]);
            tvAnswer.setText("Jawaban: " + TEBAK_ABSURD[currentAbsurdIndex][1]);
            tvAnswer.setVisibility(View.GONE);
            answerShown[0] = false;
            tvScore.setText("Skor iseng: " + absurdScore);
        };

        currentAbsurdIndex = random.nextInt(TEBAK_ABSURD.length);
        renderQuestion.run();

        btnReveal.setOnClickListener(v -> {
            tvAnswer.setVisibility(View.VISIBLE);
            if (!answerShown[0]) {
                answerShown[0] = true;
                absurdScore++;
                tvScore.setText("Skor iseng: " + absurdScore);
            }
        });

        btnNext.setOnClickListener(v -> {
            int nextIdx = random.nextInt(TEBAK_ABSURD.length);
            if (nextIdx == currentAbsurdIndex && TEBAK_ABSURD.length > 1) {
                nextIdx = (currentAbsurdIndex + 1) % TEBAK_ABSURD.length;
            }
            currentAbsurdIndex = nextIdx;
            renderQuestion.run();
        });

        btnBack.setOnClickListener(v -> hideExtraFeature());

        scroll.addView(box);
        extraFeatureContainer.addView(scroll);
        extraFeatureContainer.setVisibility(View.VISIBLE);
        extraFeatureContainer.bringToFront();
    }

    private String getAppVersionName() {
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pInfo != null && pInfo.versionName != null && !pInfo.versionName.isEmpty()) {
                return pInfo.versionName;
            }
        } catch (Exception ignored) {}
        return "1.1.0";
    }

    private void showBugReportAndVersionView() {
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
        showDownloadPanel(false);
        tvHeaderTitle.setText("Yttaa — Info & Laporan Bug");

        extraFeatureContainer.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1017"));
        scroll.setPadding(36, 40, 36, 40);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView tvVersionTitle = new TextView(this);
        tvVersionTitle.setText("VERSI APLIKASI");
        tvVersionTitle.setTextColor(Color.parseColor("#00CEC9"));
        tvVersionTitle.setTextSize(12f);
        tvVersionTitle.setTypeface(null, Typeface.BOLD);
        box.addView(tvVersionTitle);

        LinearLayout infoCard = new LinearLayout(this);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        infoCard.setBackgroundColor(Color.parseColor("#161B29"));
        infoCard.setPadding(32, 28, 32, 28);
        LinearLayout.LayoutParams lpInfo = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpInfo.setMargins(0, 12, 0, 28);
        infoCard.setLayoutParams(lpInfo);

        TextView tvInfoDetail = new TextView(this);
        String currentUrl = (webView != null && webView.getUrl() != null) ? webView.getUrl() : "-";
        tvInfoDetail.setText(
                "Nama App: Yttaa\n" +
                        "Versi APK: " + getAppVersionName() + "\n" +
                        "Perangkat: " + Build.MANUFACTURER + " " + Build.MODEL + "\n" +
                        "Android SDK: " + Build.VERSION.SDK_INT + "\n" +
                        "Halaman aktif: " + currentUrl
        );
        tvInfoDetail.setTextColor(Color.WHITE);
        tvInfoDetail.setTextSize(14f);
        infoCard.addView(tvInfoDetail);
        box.addView(infoCard);

        TextView tvBugLabel = new TextView(this);
        tvBugLabel.setText("LAPORAN BUG");
        tvBugLabel.setTextColor(Color.parseColor("#00CEC9"));
        tvBugLabel.setTextSize(12f);
        tvBugLabel.setTypeface(null, Typeface.BOLD);
        box.addView(tvBugLabel);

        EditText etBug = new EditText(this);
        etBug.setHint("Tulis detail bug (contoh: video macet, iklan muncul, tombol gagal diklik)...");
        etBug.setHintTextColor(Color.parseColor("#6E7791"));
        etBug.setTextColor(Color.WHITE);
        etBug.setBackgroundColor(Color.parseColor("#161B29"));
        etBug.setMinLines(4);
        etBug.setGravity(Gravity.TOP | Gravity.START);
        etBug.setPadding(28, 24, 28, 24);
        LinearLayout.LayoutParams lpInput = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpInput.setMargins(0, 12, 0, 20);
        etBug.setLayoutParams(lpInput);
        box.addView(etBug);

        Button btnCopyBug = new Button(this);
        btnCopyBug.setText("Salin Laporan Bug");
        btnCopyBug.setBackgroundColor(Color.parseColor("#00B894"));
        btnCopyBug.setTextColor(Color.parseColor("#0D1017"));
        btnCopyBug.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lpCopy = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCopy.setMargins(0, 0, 0, 12);
        btnCopyBug.setLayoutParams(lpCopy);
        box.addView(btnCopyBug);

        Button btnShareBug = new Button(this);
        btnShareBug.setText("Kirim / Bagikan Laporan");
        btnShareBug.setBackgroundColor(Color.parseColor("#252D42"));
        btnShareBug.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lpShare = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpShare.setMargins(0, 0, 0, 12);
        btnShareBug.setLayoutParams(lpShare);
        box.addView(btnShareBug);

        Button btnBack = new Button(this);
        btnBack.setText("Tutup");
        btnBack.setBackgroundColor(Color.parseColor("#161B29"));
        btnBack.setTextColor(Color.parseColor("#949EB8"));
        box.addView(btnBack);

        java.util.function.Supplier<String> buildReportText = () -> {
            String desc = etBug.getText() != null ? etBug.getText().toString().trim() : "";
            if (desc.isEmpty()) {
                desc = "(Belum diisi)";
            }
            String activeUrl = (webView != null && webView.getUrl() != null) ? webView.getUrl() : "-";
            return "=== Laporan Bug Yttaa ===\n" +
                    "Versi APK: " + getAppVersionName() + "\n" +
                    "Device: " + Build.MANUFACTURER + " " + Build.MODEL + " (API " + Build.VERSION.SDK_INT + ")\n" +
                    "URL: " + activeUrl + "\n" +
                    "Detail: " + desc;
        };

        btnCopyBug.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Laporan Bug Yttaa", buildReportText.get()));
                Toast.makeText(this, "Laporan bug disalin ke clipboard", Toast.LENGTH_SHORT).show();
            }
        });

        btnShareBug.setOnClickListener(v -> {
            try {
                Intent sendIntent = new Intent(Intent.ACTION_SEND);
                sendIntent.setType("text/plain");
                sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Laporan Bug Yttaa v" + getAppVersionName());
                sendIntent.putExtra(Intent.EXTRA_TEXT, buildReportText.get());
                startActivity(Intent.createChooser(sendIntent, "Kirim laporan bug lewat"));
            } catch (Exception e) {
                Toast.makeText(this, "Gagal membuka menu bagikan", Toast.LENGTH_SHORT).show();
            }
        });

        btnBack.setOnClickListener(v -> hideExtraFeature());

        scroll.addView(box);
        extraFeatureContainer.addView(scroll);
        extraFeatureContainer.setVisibility(View.VISIBLE);
        extraFeatureContainer.bringToFront();
    }

    private void setupFullscreenContainer() {
        ViewGroup decorOrContent = findViewById(android.R.id.content);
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
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isInFullscreenVideo()) {
                    hideCustomVideoView();
                } else if (isExtraFeatureVisible()) {
                    hideExtraFeature();
                } else if (panelDownloads.getVisibility() == View.VISIBLE) {
                    showDownloadPanel(false);
                } else if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    public boolean isInFullscreenVideo() {
        return customVideoView != null;
    }

    private void showCustomVideoView(View view, WebChromeClient.CustomViewCallback callback) {
        if (customVideoView != null) {
            if (callback != null) {
                callback.onCustomViewHidden();
            }
            return;
        }

        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
        if (panelDownloads != null && panelDownloads.getVisibility() == View.VISIBLE) {
            panelDownloads.setVisibility(View.GONE);
        }
        if (floatingDlBar != null) {
            floatingDlBar.setVisibility(View.GONE);
        }
        if (swipeRefresh != null) {
            swipeRefresh.setRefreshing(false);
            swipeRefresh.setEnabled(false);
        }

        customVideoView = view;
        customViewCallback = callback;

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

        if (drawerLayout != null) {
            drawerLayout.setVisibility(View.INVISIBLE);
        }

        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        applyFullscreenSystemBars(true);
    }

    private void hideCustomVideoView() {
        if (customVideoView == null) {
            return;
        }

        applyFullscreenSystemBars(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

        customViewContainer.removeAllViews();
        customViewContainer.setVisibility(View.GONE);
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
            } catch (Exception ignored) {}
            customViewCallback = null;
        }

        refreshDownloadUI();
    }

    private void applyFullscreenSystemBars(boolean enableFullscreen) {
        Window window = getWindow();
        if (window == null) return;

        if (enableFullscreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                if (enableFullscreen) {
                    controller.setSystemBarsBehavior(
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    );
                    controller.hide(WindowInsetsCompat.Type.systemBars());
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars());
                }
            }
        } else {
            View decorView = window.getDecorView();
            if (enableFullscreen) {
                originalSystemUiVisibility = decorView.getSystemUiVisibility();
                decorView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                );
            } else {
                decorView.setSystemUiVisibility(originalSystemUiVisibility);
            }
        }
    }

    private void requestLegacyStoragePermissionIfNeeded() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 101);
            }
        }
    }

    private boolean isBlockedAdUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) return false;
        String u = rawUrl.toLowerCase(Locale.ROOT);
        if (u.contains("animasu") || u.contains("anichin") || u.contains("anoboy")
                || u.contains("ssstik") || u.contains("savefrom") || u.contains(".mp4")
                || u.contains(".m3u8") || u.contains(".ts") || u.contains(".mp3")
                || u.contains("blob:") || u.contains("data:")) {
            return false;
        }
        for (String kw : AD_BLOCK_KEYWORDS) {
            if (u.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleSpecialOrExternalUrl(WebView targetView, String url) {
        if (url == null || url.isEmpty()) return true;
        if (isBlockedAdUrl(url)) {
            return true;
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return false;
        }
        if (url.startsWith("intent://")) {
            try {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                if (intent != null) {
                    String fallbackUrl = intent.getStringExtra("browser_fallback_url");
                    if (fallbackUrl != null && !isBlockedAdUrl(fallbackUrl)
                            && (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))) {
                        targetView.loadUrl(fallbackUrl);
                        return true;
                    }
                    intent.addCategory(Intent.CATEGORY_BROWSABLE);
                    intent.setComponent(null);
                    startActivity(intent);
                }
            } catch (Exception ignored) {}
            return true;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {}
        return true;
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

        webView.addJavascriptInterface(new BlobDownloadBridge(), "YttaaBlobBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleSpecialOrExternalUrl(view, request.getUrl().toString());
            }

            @Nullable
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                if (isBlockedAdUrl(u)) {
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                swipeRefresh.setRefreshing(false);
                injectAdBlockerScript(view);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                showCustomVideoView(view, callback);
            }

            @Override
            public void onHideCustomView() {
                hideCustomVideoView();
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    webProgressBar.setVisibility(View.VISIBLE);
                    webProgressBar.setProgress(newProgress);
                } else {
                    webProgressBar.setVisibility(View.GONE);
                }
            }

            @SuppressLint("SetJavaScriptEnabled")
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempWeb = new WebView(view.getContext());
                WebSettings tempSettings = tempWeb.getSettings();
                tempSettings.setJavaScriptEnabled(true);
                tempSettings.setDomStorageEnabled(true);
                tempSettings.setJavaScriptCanOpenWindowsAutomatically(true);
                tempWeb.setWebChromeClient(new WebChromeClient());

                tempWeb.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
                    if (isBlockedAdUrl(url)) return;
                    String extracted = extractFileNameFromHeader(contentDisposition);
                    String guessed = (extracted != null) ? extracted : URLUtil.guessFileName(url, contentDisposition, mimeType);
                    String finalName = ensureValidFileName(guessed, mimeType, url);
                    String finalMime = resolveMimeType(finalName, mimeType);
                    if (url.startsWith("blob:") || url.startsWith("data:")) {
                        handleBlobOrDataDownload(url, finalName, finalMime);
                    } else {
                        enqueueNativeDownload(finalName, url, userAgent, finalMime);
                    }
                });

                tempWeb.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        String targetUrl = req.getUrl().toString();
                        if (isBlockedAdUrl(targetUrl)) {
                            return true;
                        }
                        if (targetUrl.startsWith("http://") || targetUrl.startsWith("https://")) {
                            webView.loadUrl(targetUrl);
                            return true;
                        }
                        return handleSpecialOrExternalUrl(webView, targetUrl);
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
                if (isBlockedAdUrl(url)) return;
                String extracted = extractFileNameFromHeader(contentDisposition);
                String guessed = (extracted != null) ? extracted : URLUtil.guessFileName(url, contentDisposition, mimeType);
                String finalName = ensureValidFileName(guessed, mimeType, url);
                String finalMime = resolveMimeType(finalName, mimeType);

                if (url.startsWith("blob:") || url.startsWith("data:")) {
                    handleBlobOrDataDownload(url, finalName, finalMime);
                } else {
                    enqueueNativeDownload(finalName, url, userAgent, finalMime);
                }
            }
        });

        swipeRefresh.setOnRefreshListener(() -> {
            if (!isInFullscreenVideo()) {
                webView.reload();
            } else {
                swipeRefresh.setRefreshing(false);
            }
        });
    }

    private void injectAdBlockerScript(WebView view) {
        String js = "(function(){" +
                "window.open=function(){return null;};" +
                "function killEl(el){" +
                "if(!el||!el.style)return;" +
                "if(el.tagName==='VIDEO'||el.querySelector('video')||el.closest('video'))return;" +
                "el.style.setProperty('display','none','important');" +
                "el.style.setProperty('visibility','hidden','important');" +
                "el.style.setProperty('opacity','0','important');" +
                "el.style.setProperty('pointer-events','none','important');" +
                "el.style.setProperty('width','0','important');" +
                "el.style.setProperty('height','0','important');" +
                "el.style.setProperty('max-height','0','important');" +
                "el.style.setProperty('margin','0','important');" +
                "el.style.setProperty('padding','0','important');" +
                "}" +
                "function isSafeDownloadEl(el){" +
                "if(!el)return false;" +
                "var txt=(el.innerText||'').toLowerCase();" +
                "var href=(el.getAttribute('href')||'').toLowerCase();" +
                "var id=(el.id||'').toLowerCase();" +
                "var cls=(el.className||'').toString().toLowerCase();" +
                "return txt.includes('download')||txt.includes('unduh')||href.includes('download')||id.includes('download')||cls.includes('download');" +
                "}" +
                "function isAdSrc(src){" +
                "if(!src)return false;" +
                "var s=src.toLowerCase();" +
                "return s.includes('doubleclick')||s.includes('googlesyndication')||s.includes('popads')||s.includes('adsterra')||s.includes('exoclick')||s.includes('propellerads')||s.includes('hilltopads')||s.includes('juicyads')||s.includes('mgid')||s.includes('taboola')||s.includes('outbrain')||s.includes('adsco.re')||s.includes('trafficjunky')||s.includes('revcontent');" +
                "}" +
                "function cleanAggressive(){" +
                "document.querySelectorAll('.kln,#overplay,#overlay,[id*=\"overplay\"],[class*=\"overplay\"],#teaser1,#teaser2,#teaser3,.blox,.footercpm,.iklan,.ads,.adsbygoogle,ins.adsbygoogle,[id*=\"floatads\"],[id*=\"banner-ad\"],[id*=\"sticky-ad\"],[id*=\"pop-ad\"],[class*=\"banner-ad\"],[class*=\"ads-box\"],[class*=\"iklan\"],[class*=\"floating-ads\"],[class*=\"sticky_ads\"]').forEach(function(el){if(!isSafeDownloadEl(el))killEl(el);});" +
                "document.querySelectorAll('iframe').forEach(function(f){" +
                "var src=f.getAttribute('src')||'';" +
                "var isPlayer=src.includes('embed')||src.includes('player')||src.includes('stream')||src.includes('mp4')||src.includes('m3u8')||src.includes('ok.ru')||src.includes('mega.nz')||src.includes('dood')||src.includes('mp4upload')||src.includes('vidhide')||src.includes('filemoon');" +
                "if(!isPlayer || isAdSrc(src)){killEl(f);}" +
                "});" +
                "document.querySelectorAll('a[href]').forEach(function(a){" +
                "var href=a.getAttribute('href')||'';" +
                "if(isAdSrc(href)&&!isSafeDownloadEl(a)){killEl(a);}" +
                "});" +
                "document.querySelectorAll('div,section,aside').forEach(function(el){" +
                "if(el.querySelector('video')||el.querySelector('iframe')||isSafeDownloadEl(el))return;" +
                "var st=window.getComputedStyle(el);" +
                "if(st.position==='fixed'||st.position==='sticky'){" +
                "var r=el.getBoundingClientRect();" +
                "if(r.height>0 && r.height<260){killEl(el);}" +
                "}" +
                "});" +
                "}" +
                "cleanAggressive();" +
                "if(!window.__yttaaCleanerLoop){" +
                "window.__yttaaCleanerLoop=setInterval(cleanAggressive,500);" +
                "if(window.MutationObserver){" +
                "var obs=new MutationObserver(function(){cleanAggressive();});" +
                "obs.observe(document.documentElement||document.body,{childList:true,subtree:true});" +
                "}" +
                "}" +
                "})();";
        view.evaluateJavascript(js, null);
    }

    private String extractFileNameFromHeader(String contentDisposition) {
        if (contentDisposition == null) return null;
        Matcher m = Pattern.compile("filename\\*?=(?:UTF-8''|\"?)([^\";]+)\"?", Pattern.CASE_INSENSITIVE).matcher(contentDisposition);
        if (m.find()) {
            return m.group(1).trim();
        }
        return null;
    }

    private void handleBlobOrDataDownload(String url, String fileName, String mimeType) {
        Toast.makeText(this, "Menyiapkan file untuk disimpan...", Toast.LENGTH_SHORT).show();
        if (url.startsWith("data:")) {
            new BlobDownloadBridge().saveBase64File(url, fileName, mimeType);
            return;
        }
        String safeUrl = url.replace("'", "\\'");
        String safeFile = fileName.replace("'", "\\'");
        String safeMime = (mimeType != null ? mimeType : "video/mp4").replace("'", "\\'");
        String js = "(function(){" +
                "fetch('" + safeUrl + "').then(r=>r.blob()).then(b=>{" +
                "var reader=new FileReader();" +
                "reader.onloadend=function(){YttaaBlobBridge.saveBase64File(reader.result,'" + safeFile + "','" + safeMime + "');};" +
                "reader.readAsDataURL(b);" +
                "}).catch(e=>YttaaBlobBridge.onBlobError(e.toString()));" +
                "})();";
        webView.evaluateJavascript(js, null);
    }

    private class BlobDownloadBridge {
        @JavascriptInterface
        public void saveBase64File(String dataUrl, String rawFileName, String mimeType) {
            try {
                int commaIdx = dataUrl.indexOf(',');
                String detectedMime = mimeType;
                if (dataUrl.startsWith("data:") && commaIdx > 5) {
                    String headerPart = dataUrl.substring(5, commaIdx);
                    int semiIdx = headerPart.indexOf(';');
                    String headerMime = (semiIdx > 0) ? headerPart.substring(0, semiIdx) : headerPart;
                    if (!headerMime.isEmpty() && !headerMime.equals("application/octet-stream")) {
                        detectedMime = headerMime;
                    }
                }
                String base64Part = (commaIdx >= 0) ? dataUrl.substring(commaIdx + 1) : dataUrl;
                byte[] bytes = Base64.decode(base64Part, Base64.DEFAULT);

                String finalName = ensureValidFileName(rawFileName, detectedMime, "");
                String finalMime = resolveMimeType(finalName, detectedMime);
                Uri savedUri = writeBytesToPublicDownloads(finalName, finalMime, bytes);

                handler.post(() -> {
                    if (savedUri != null) {
                        savedBlobItems.add(0, new SavedBlobItem(finalName, formatSize(bytes.length), savedUri, finalMime));
                        Toast.makeText(MainActivity.this, "Tersimpan di Download: " + finalName, Toast.LENGTH_LONG).show();
                        refreshDownloadUI();
                    } else {
                        Toast.makeText(MainActivity.this, "Gagal menulis file ke penyimpanan", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                onBlobError(e.getMessage());
            }
        }

        @JavascriptInterface
        public void onBlobError(String err) {
            handler.post(() -> Toast.makeText(MainActivity.this, "Gagal memproses unduhan: " + err, Toast.LENGTH_SHORT).show());
        }
    }

    private Uri writeBytesToPublicDownloads(String fileName, String mimeType, byte[] data) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.Downloads.IS_PENDING, 1);

                Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                Uri itemUri = getContentResolver().insert(collection, values);
                if (itemUri != null) {
                    try (OutputStream os = getContentResolver().openOutputStream(itemUri)) {
                        if (os != null) os.write(data);
                    }
                    values.clear();
                    values.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(itemUri, values, null, null);
                    return itemUri;
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!dir.exists()) dir.mkdirs();
                File outFile = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(data);
                }
                MediaScannerConnection.scanFile(this, new String[]{outFile.getAbsolutePath()}, new String[]{mimeType}, null);
                return Uri.fromFile(outFile);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String ensureValidFileName(String rawName, String mimeType, String url) {
        String clean = (rawName == null || rawName.trim().isEmpty())
                ? "yttaa_" + System.currentTimeMillis()
                : rawName.replaceAll("[^a-zA-Z0-9._-]", "_");

        if (clean.toLowerCase(Locale.ROOT).endsWith(".bin")) {
            clean = clean.substring(0, clean.length() - 4);
        }

        if (!clean.contains(".")) {
            String ext = null;
            if (mimeType != null && !mimeType.equalsIgnoreCase("application/octet-stream")) {
                ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            }
            if (ext == null || ext.isEmpty() || ext.equals("bin")) {
                String lower = (clean + " " + url).toLowerCase(Locale.ROOT);
                if (lower.contains("mp3") || lower.contains("audio")) {
                    ext = "mp3";
                } else if (lower.contains("ssstik") || lower.contains("tiktok") || lower.contains("savefrom") || lower.contains("youtube") || lower.contains("video") || lower.contains("mp4")) {
                    ext = "mp4";
                } else if (lower.contains("zip")) {
                    ext = "zip";
                } else {
                    ext = "mp4";
                }
            }
            clean = clean + "." + ext;
        }
        return clean;
    }

    private String resolveMimeType(String fileName, String fallbackMime) {
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0 && dot < fileName.length() - 1) {
            String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            String mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (mapped != null) return mapped;
            if (ext.equals("apk")) return "application/vnd.android.package-archive";
            if (ext.equals("mp4")) return "video/mp4";
            if (ext.equals("mp3")) return "audio/mpeg";
        }
        return (fallbackMime != null && !fallbackMime.isEmpty()) ? fallbackMime : "application/octet-stream";
    }

    private void setupNavigation() {
        findViewById(R.id.btnMenu).setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        findViewById(R.id.btnRefresh).setOnClickListener(v -> {
            hideExtraFeature();
            webView.reload();
        });
        findViewById(R.id.btnOpenDl).setOnClickListener(v -> {
            hideExtraFeature();
            showDownloadPanel(true);
        });
        findViewById(R.id.btnCloseDlPanel).setOnClickListener(v -> showDownloadPanel(false));

        View navAnimeView = findViewById(R.id.navAnime);
        if (navAnimeView != null) {
            navAnimeView.setOnClickListener(v -> openUrlInWebView(URL_ANIMASU, "Yttaa — Animasu"));
        }

        View navAnichinView = findViewById(R.id.navAnichin);
        if (navAnichinView != null) {
            navAnichinView.setOnClickListener(v -> openUrlInWebView(URL_ANICHIN, "Yttaa — Anichin"));
        }

        View navAnoboyView = findViewById(R.id.navAnoboy);
        if (navAnoboyView != null) {
            navAnoboyView.setOnClickListener(v -> openUrlInWebView(URL_ANOBOY, "Yttaa — Anoboy"));
        }

        View navTiktokView = findViewById(R.id.navTiktok);
        if (navTiktokView != null) {
            navTiktokView.setOnClickListener(v -> openUrlInWebView(URL_TIKTOK, "Yttaa — TikTok Downloader"));
        }

        View navYoutubeView = findViewById(R.id.navYoutube);
        if (navYoutubeView != null) {
            navYoutubeView.setOnClickListener(v -> openUrlInWebView(URL_YOUTUBE, "Yttaa — YouTube Downloader"));
        }

        View navDownloadsView = findViewById(R.id.navDownloads);
        if (navDownloadsView != null) {
            navDownloadsView.setOnClickListener(v -> {
                hideExtraFeature();
                showDownloadPanel(true);
                drawerLayout.closeDrawer(GravityCompat.START);
            });
        }

        View navAbsurdGameView = findViewById(R.id.navAbsurdGame);
        if (navAbsurdGameView != null) {
            navAbsurdGameView.setOnClickListener(v -> {
                drawerLayout.closeDrawer(GravityCompat.START);
                showAbsurdGameView();
            });
        }

        View navBugReportView = findViewById(R.id.navBugReport);
        if (navBugReportView != null) {
            navBugReportView.setOnClickListener(v -> {
                drawerLayout.closeDrawer(GravityCompat.START);
                showBugReportAndVersionView();
            });
        }
    }

    private void showDownloadPanel(boolean show) {
        panelDownloads.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) refreshDownloadUI();
    }

    private void enqueueNativeDownload(String safeName, String url, String userAgent, String mimeType) {
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) req.addRequestHeader("Cookie", cookies);

            String effectiveUa = (userAgent != null && !userAgent.trim().isEmpty())
                    ? userAgent
                    : (webView != null ? webView.getSettings().getUserAgentString() : null);
            if (effectiveUa != null) req.addRequestHeader("User-Agent", effectiveUa);

            String referer = (webView != null) ? webView.getUrl() : null;
            if (referer != null && (referer.startsWith("http://") || referer.startsWith("https://"))) {
                req.addRequestHeader("Referer", referer);
            }

            if (mimeType != null && !mimeType.isEmpty()) req.setMimeType(mimeType);

            req.setTitle(safeName);
            req.setDescription("Mengunduh melalui Yttaa");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setAllowedOverMetered(true);
            req.setAllowedOverRoaming(true);

            try {
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName);
            } catch (Exception secEx) {
                req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, safeName);
            }

            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                long id = dm.enqueue(req);
                downloadIds.add(0, id);
                lastBytesMap.put(id, 0L);
                lastTimeMap.put(id, System.currentTimeMillis());
                Toast.makeText(this, "Mengunduh: " + safeName, Toast.LENGTH_SHORT).show();
                refreshDownloadUI();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Membuka tautan di browser: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {}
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

        if (downloadIds.isEmpty() && savedBlobItems.isEmpty() && panelDownloads.getVisibility() == View.VISIBLE) {
            TextView empty = new TextView(this);
            empty.setText("Belum ada unduhan di sesi ini.\nSemua file video yang diunduh otomatis tersimpan di folder Download HP.");
            empty.setTextColor(Color.parseColor("#949EB8"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 80, 0, 0);
            containerDownloadList.addView(empty);
            floatingDlBar.setVisibility(View.GONE);
            return;
        }

        if (panelDownloads.getVisibility() == View.VISIBLE) {
            for (SavedBlobItem item : savedBlobItems) {
                addSavedBlobCard(item);
            }
        }

        long now = System.currentTimeMillis();

        for (Long id : downloadIds) {
            DownloadManager.Query q = new DownloadManager.Query().setFilterById(id);
            try (Cursor c = dm.query(q)) {
                if (c != null && c.moveToFirst()) {
                    String title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    int reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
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
                        if (panelDownloads.getVisibility() != View.VISIBLE && !isInFullscreenVideo() && !isExtraFeatureVisible()) {
                            floatingDlBar.setVisibility(View.VISIBLE);
                            pbFloatingDl.setProgress(percent);
                            tvFloatingDlText.setText("⏳ " + title + " • " + percent + "% (" + speedStr + ")");
                        }
                    }

                    if (panelDownloads.getVisibility() == View.VISIBLE) {
                        addDownloadCard(dm, id, title, status, reason, downloaded, total, percent, speedStr);
                    }
                }
            } catch (Exception ignored) {}
        }

        if (!hasActive || panelDownloads.getVisibility() == View.VISIBLE || isInFullscreenVideo() || isExtraFeatureVisible()) {
            floatingDlBar.setVisibility(View.GONE);
        }
    }

    private void addSavedBlobCard(SavedBlobItem item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(Color.parseColor("#141824"));
        card.setPadding(32, 28, 32, 28);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 22);
        card.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(item.title);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(14f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvInfo = new TextView(this);
        tvInfo.setPadding(0, 8, 0, 0);
        tvInfo.setTextSize(12f);
        tvInfo.setText("✓ Tersimpan di Download • " + item.sizeText + " (Ketuk untuk buka)");
        tvInfo.setTextColor(Color.parseColor("#00B894"));
        card.addView(tvInfo);

        card.setOnClickListener(v -> {
            try {
                Intent open = new Intent(Intent.ACTION_VIEW);
                open.setDataAndType(item.uri, item.mimeType);
                open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(open);
            } catch (Exception e) {
                Toast.makeText(this, "File ada di folder Download HP", Toast.LENGTH_SHORT).show();
            }
        });

        containerDownloadList.addView(card);
    }

    private void addDownloadCard(DownloadManager dm, long id, String title, int status, int reason, long downloaded, long total, int percent, String speedStr) {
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
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvInfo = new TextView(this);
        tvInfo.setPadding(0, 8, 0, 8);
        tvInfo.setTextSize(12f);

        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            tvInfo.setText("✓ Tersimpan di Download • " + formatSize(total > 0 ? total : downloaded) + " (Ketuk untuk buka)");
            tvInfo.setTextColor(Color.parseColor("#00B894"));
            card.setOnClickListener(v -> {
                try {
                    Uri fileUri = dm.getUriForDownloadedFile(id);
                    if (fileUri != null) {
                        Intent open = new Intent(Intent.ACTION_VIEW);
                        open.setDataAndType(fileUri, resolveMimeType(title, dm.getMimeTypeForDownloadedFile(id)));
                        open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(open);
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "File tersimpan di folder Download HP", Toast.LENGTH_SHORT).show();
                }
            });
        } else if (status == DownloadManager.STATUS_FAILED) {
            tvInfo.setText("✕ Unduhan gagal (Kode: " + reason + ")");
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
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (isInFullscreenVideo()) {
            hideCustomVideoView();
        }
        super.onDestroy();
    }
}
