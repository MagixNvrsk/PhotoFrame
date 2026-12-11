package ru.magix.photoframe;

import android.app.Activity;
import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.pm.PackageManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.media.MediaPlayer;
import android.media.AudioManager;
import android.net.Uri;
import android.content.ContentUris;
import android.os.Bundle;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.util.LruCache;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.TimePicker;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.GridView;
import android.widget.BaseAdapter;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Calendar;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Фотофрейм — нативная версия без WebView.
 * Слайдшоу из локальной папки: раскодировка BitmapFactory (справляется с тяжёлыми снимками),
 * часы и погода Open-Meteo (HTTP — работает на Android 4.0–4.3, где HTTPS недоступен),
 * автозапуск после перезагрузки (BootReceiver).
 */
public class MainActivity extends Activity {

    private static final String PREFS = "photoframe";
    private static final String[] EXTS = {".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp"};
    private static final int MAX_PHOTOS = 5000;
    private static final int REQUEST_TREE = 4102;
    private static final int REQUEST_MUSIC_TREE = 4103;

    private static final String[] DAYS = {"воскресенье", "понедельник", "вторник", "среда", "четверг", "пятница", "суббота"};
    private static final String[] MONTHS = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"};

    private FrameLayout root, imageHost;
    private ImageView imgA, imgB, cur;
    private FillEffectView fillImage, fillImageNext;
    private Spinner fillS;
    private CheckBox zoomC, verticalC;
    private Bitmap bitmapA, bitmapB, fillBitmap, fillBitmapNext;
    private boolean fillFront = true;
    private Animator fillAnimator;
    private Animator animatorA, animatorB, darkAnimator;
    private View darkOverlay;
    private LinearLayout overlayBox;
    private TextView clockT, dateT, wxT;
    private GearIconView gearBtn;
    private LinearLayout playbackBar;
    private TextView playbackInfoT;
    private IconButtonView playbackPrev, playbackNext;
    private EditText musicFolderE;
    private TextView musicStatusT;
    private Spinner alarmSourceS;
    private final List<File> musicTracks = new ArrayList<File>();
    private final Map<String, String> musicTrackNames = new java.util.HashMap<String, String>();
    // SAF content URIs are kept separately: java.io.File normalizes the // in content://.
    private final Map<String, String> musicTrackSources = new java.util.HashMap<String, String>();
    private final java.util.Set<String> failedMusicTracks = new java.util.HashSet<String>();
    private Mp3PlaybackEngine musicPlayer;
    private int musicCurrentIndex = -1;
    private boolean muted = false;
    private String musicBrowsePath;
    private ScrollView panel;
    private LinearLayout panelBox;
    private EditText folderE, intervalE, cityE, linkE, excludeE;
    private CheckBox shuffleC, fadeC, slideC, kenC, darkC, scheduleC, protectC, autoStartC;
    private TextView scheduleStartT, scheduleEndT, alarmTimeT;
    private CheckBox alarmEnabledC;
    private Spinner radioStationS, radioGenreS;
    private Button radioFavoriteB;
    private Button radioValidateB;
    private boolean radioValidationRunning = false;
    private volatile boolean radioLoadRunning = false;
    private boolean radioAutoRefreshAttempted = false;
    private static final int REQUEST_RADIO_IMPORT = 4104;
    private static final int REQUEST_RADIO_EXPORT = 4105;
    private String pendingRadioExportJson;
    private final List<RadioStation> radioVisibleStations = new ArrayList<RadioStation>();
    private CheckBox radioEnabledC;
    private TextView radioStatusT;
    private RadioIconView radioIcon;
    private MediaPlayer radioPlayer;
    private volatile boolean radioRequested = false;
    private boolean radioSpinnerReady = false;
    private int radioCurrentIndex = -1;
    private int radioFailoverTried = 0;
    private final Runnable radioConnectTimeout = new Runnable() { public void run() { MediaPlayer p = radioPlayer; if (p != null && radioRequested) advanceRadioStation(p, "Тайм-аут подключения"); } };
    private Runnable radioBufferingTimeout;
    private final List<RadioStation> radioStations = new ArrayList<RadioStation>();
    private Spinner scaleS;
    private TextView phStatus, gStatus, linksT, linkStatus;

    private final Handler ui = new Handler();
    // Сетевые запросы/сканирование не блокируют очередь декодирования кадров.
    private final ExecutorService ioPool = Executors.newSingleThreadExecutor();
    // Загрузка и последовательная проверка радиостанций выполняются отдельно от остальных сетевых задач.
    private final ExecutorService radioPool = Executors.newSingleThreadExecutor();
    // Сканирование изолировано от сетевых и вспомогательных IO-задач.
    // Очередь ограничена: новое сканирование важнее устаревшего.
    private final ThreadPoolExecutor scanPool = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<Runnable>(1));
    private Future<?> activeScan;
    // Очередь декодирования ограничена одним ожидающим кадром: при медленном
    // чтении новый запрос не должен накапливать длинную цепочку уже ненужных фото.
    private final ThreadPoolExecutor decodePool = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<Runnable>(1));
    private Future<?> activeDecode;
    // Ограниченная очередь не позволяет галерее удерживать тысячи задач и View
    // при быстром прокручивании или закрытии окна.
    private final ThreadPoolExecutor thumbnailPool = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<Runnable>(256));
    private int thumbnailWritesSincePrune = 0;
    private final LruCache<String, Bitmap> thumbnailCache = new LruCache<String, Bitmap>(6 * 1024) {
        protected int sizeOf(String key, Bitmap value) { return value == null ? 0 : Math.max(1, value.getByteCount() / 1024); }
    };
    private volatile int galleryToken = 0;
    private final java.util.Set<String> thumbnailPending = java.util.Collections.synchronizedSet(
            new java.util.HashSet<String>());
    private final List<String> photos = new ArrayList<String>();
    private final java.util.Set<String> unreadablePhotos = java.util.Collections.synchronizedSet(
            new java.util.HashSet<String>());
    private final List<String> localPhotos = new ArrayList<String>();
    private final List<String> linkPhotos = new ArrayList<String>();
    private final List<String> links = new ArrayList<String>();
    private final List<Integer> order = new ArrayList<Integer>();
    private int cursor = 0;
    private boolean playing = false;
    // Флаги запуска слайдшоу по будильнику и временного обхода расписания.
    private boolean alarmLaunchPending = false;
    private boolean alarmOverrideActive = false;
    private boolean panelOpen = true;
    private int reqToken = 0;
    private int displayToken = 0;
    private volatile int scanToken = 0;
    private int errStreak = 0;
    private int screenW = 1280, screenH = 720;
    private long lastTickAt = 0;
    private int lastScheduleMinute = -1;
    private boolean scheduleIsActive = true;
    private BroadcastReceiver storageReceiver;
    private boolean storageReceiverRegistered = false;
    private boolean resumedOnce = false;
    // Не продолжаем декодирование и таймеры слайдшоу, пока Activity не видна.
    private volatile boolean activityResumed = false;

    private final Runnable nextRun = new Runnable() { public void run() { nextSlide(); } };
    private final Runnable wxRun = new Runnable() { public void run() { refreshWeather(); } };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (getIntent() != null && getIntent().getBooleanExtra("alarm_start_show", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        }

        refreshScreenDimensions();

        buildUi();
        alarmLaunchPending = getIntent() != null && getIntent().getBooleanExtra("alarm_start_show", false);
        alarmOverrideActive = getSharedPreferences(PREFS, MODE_PRIVATE).getLong("alarm_override_until", 0L) > System.currentTimeMillis();
        if (alarmLaunchPending) {
            alarmOverrideActive = true;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
            if (getIntent().getBooleanExtra("alarm_force_radio", false) && supportsModernHttps()
                    && !"music".equals(pref("alarm_source", "radio"))) put("radio_enabled", true);
        }

        folderE.setText(pref("folder", ""));
        if (musicFolderE != null) musicFolderE.setText(pref("music_folder", ""));
        muted = prefB("audio_muted", false);
        excludeE.setText(pref("exclude_dirs", ""));
        intervalE.setText(String.valueOf(prefI("interval", 6)));
        cityE.setText(pref("city", ""));
        shuffleC.setChecked(prefB("shuffle", true));
        fadeC.setChecked(prefB("fx_fade", true));
        slideC.setChecked(prefB("fx_slide", false));
        kenC.setChecked(prefB("fx_ken", true));
        darkC.setChecked(prefB("fx_dark", false));
        if (zoomC != null) zoomC.setChecked(prefB("fx_zoom", false));
        if (verticalC != null) verticalC.setChecked(prefB("fx_vertical", false));
        if (supportsAmbiLight()) {
            if (fillS != null) fillS.setSelection(fillSelectionForMode(prefI("fill_mode", 0)), false);
            if (prefI("fill_mode", 0) != 0 && !pref("scale", "cover").equals("contain")) put("scale", "contain");
        } else {
            put("fill_mode", FILL_OFF);
        }
        scheduleC.setChecked(prefB("schedule_enabled", false));
        protectC.setChecked(prefB("pin_enabled", false));
        updateScheduleLabels();
        if (prefB("pin_enabled", false)) setPanelVisible(false);
        setScaleSelection();
        applyScale();

        startClock();
        bootWeather();

        if (supportsModernHttps()) {
            linksFromPrefs();
            if (links.size() > 0) renderLinks();
            ensureRadioPlaylistLoadedOnce();
        } else {
            links.clear(); linkPhotos.clear();
            put("alarm_source", "music"); put("radio_enabled", false);
        }
        requestStorageIfNeeded();
        scheduleDailyAlarms(this);
        if (alarmLaunchPending && (!supportsModernHttps() || "music".equals(pref("alarm_source", "radio")))) {
            radioRequested = false; stopRadio(); scanMusicFolder(true);
        } else if (supportsModernHttps() && prefB("radio_enabled", false) && pref("radio_station_url", "").length() > 0) {
            radioRequested = true; startRadio(pref("radio_station_url", ""));
        }
    }

    /**
     * Обновляет физические размеры экрана. Activity обрабатывает поворот сама
     * (configChanges), поэтому onCreate повторно не вызывается.
     */
    private void refreshScreenDimensions() {
        android.view.Display display = getWindowManager().getDefaultDisplay();
        int width = display.getWidth();
        int height = display.getHeight();
        try {
            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            display.getClass().getMethod("getRealMetrics", android.util.DisplayMetrics.class)
                    .invoke(display, metrics);
            if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                width = metrics.widthPixels;
                height = metrics.heightPixels;
            }
        } catch (Throwable ignored) { }
        screenW = Math.max(1, width);
        screenH = Math.max(1, height);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshScreenDimensions();

        if (root == null) return;

        // Пересчитываем размеры элементов, которые задавались при создании UI.
        if (playbackBar != null) {
            ViewGroup.LayoutParams raw = playbackBar.getLayoutParams();
            if (raw instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
                lp.width = Math.max(dp(180), Math.min(screenW - dp(120), dp(520)));
                playbackBar.setLayoutParams(lp);
            }
        }
        if (panel != null) {
            ViewGroup.LayoutParams raw = panel.getLayoutParams();
            if (raw instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
                lp.width = Math.min(screenW, dp(560));
                panel.setLayoutParams(lp);
            }
        }

        root.requestLayout();
        imageHost.requestLayout();
        root.invalidate();

        // Берём Bitmap текущего фото до сброса фоновых слоёв. После поворота
        // старые слои могли сохранить геометрию/анимацию предыдущей ориентации.
        final Bitmap current = currentDisplayedBitmap();
        if (current == null || current.isRecycled()) return;

        if (fillAnimator != null) {
            Animator previous = fillAnimator;
            fillAnimator = null;
            previous.cancel();
        }
        clearFillLayer(fillImage);
        clearFillLayer(fillImageNext);
        fillImage.setAlpha(0f);
        fillImageNext.setAlpha(0f);
        fillImage.setVisibility(View.INVISIBLE);
        fillImageNext.setVisibility(View.INVISIBLE);
        fillFront = true;

        // Ждём новый layout: FillEffectView должен получить размеры уже
        // в новой ориентации до запуска перерисовки и перехода.
        root.post(new Runnable() {
            public void run() {
                if (isFinishing() || current.isRecycled()) return;
                updateFillBackground(current);
                root.invalidate();
            }
        });
    }

    private Bitmap currentDisplayedBitmap() {
        if (cur == null) return null;
        android.graphics.drawable.Drawable drawable = cur.getDrawable();
        if (drawable instanceof android.graphics.drawable.BitmapDrawable) {
            Bitmap bitmap = ((android.graphics.drawable.BitmapDrawable) drawable).getBitmap();
            if (bitmap != null && !bitmap.isRecycled()) return bitmap;
        }
        return null;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if (intent != null && intent.getBooleanExtra("alarm_start_show", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
            alarmLaunchPending = true;
            alarmOverrideActive = prefL("alarm_override_until", 0L) > System.currentTimeMillis();
            boolean forceRadio = intent.getBooleanExtra("alarm_force_radio", false);
            boolean musicAlarm = forceRadio && (!supportsModernHttps() || "music".equals(pref("alarm_source", "radio")));
            if (!supportsModernHttps()) put("alarm_source", "music");
            if (forceRadio) put("radio_enabled", supportsModernHttps() && !musicAlarm);
            if (musicAlarm) { radioRequested = false; stopRadio(); scanMusicFolder(true); }
            else if (supportsModernHttps()) { radioRequested = prefB("radio_enabled", false); String url = pref("radio_station_url", ""); if (radioRequested && url.length() > 0) startRadio(url); }
            ui.postDelayed(new Runnable() { public void run() { maybeAutoStart(); } }, 700L);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        registerStorageReceiver();
        lastScheduleMinute = -1;
        applySchedule(true);
        // События отключения/подключения USB или SD-карты могли произойти,
        // пока Activity была в фоне и BroadcastReceiver не был зарегистрирован.
        // При возврате перечитываем только съёмную выбранную папку.
        if (resumedOnce) {
            String savedFolder = pref("folder", "");
            if (savedFolder.length() > 0 && isRemovableFolderSelection(savedFolder)) {
                scanFolder(true);
            }
        }
        resumedOnce = true;
        // Если слайдшоу было активно до ухода в фон, возобновляем таймер
        // только после возвращения Activity на экран.
        if (playing && photos.size() > 0 && isWithinSchedule()) scheduleNext();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        ui.removeCallbacks(nextRun);
        // Результат декодирования, начатого до ухода в фон, больше не должен
        // менять кадр или запускать новый таймер. Ожидающие задачи удаляем сразу.
        reqToken++;
        cancelPendingDecodeWork();
        unregisterStorageReceiver();
        super.onPause();
    }

    private void registerStorageReceiver() {
        if (storageReceiverRegistered) return;
        storageReceiver = new BroadcastReceiver() {
            public void onReceive(Context context, Intent intent) {
                String action = intent == null ? null : intent.getAction();
                if (Intent.ACTION_MEDIA_MOUNTED.equals(action)) {
                    String saved = pref("folder", "");
                    if (saved.length() > 0 && isRemovableFolderSelection(saved)) {
                        folderE.setText(saved);
                        scanFolder(true);
                    }
                } else if (Intent.ACTION_MEDIA_UNMOUNTED.equals(action)
                        || Intent.ACTION_MEDIA_EJECT.equals(action)
                        || Intent.ACTION_MEDIA_REMOVED.equals(action)
                        || Intent.ACTION_MEDIA_BAD_REMOVAL.equals(action)
                        || Intent.ACTION_MEDIA_UNMOUNTABLE.equals(action)) {
                    String saved = pref("folder", "");
                    if (isRemovableFolderSelection(saved)) {
                        // Сразу делаем все результаты старого сканирования/декодирования неактуальными.
                        scanToken++;
                        reqToken++;
                        previewToken++;
                        ui.removeCallbacks(nextRun);
                        localPhotos.clear();
                        clearDisplayedPhoto();
                        rebuildPhotos();
                        phStatus("Носитель отключён. Ожидаю подключения карты памяти.", true);
                    }
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_MEDIA_MOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_EJECT);
        filter.addAction(Intent.ACTION_MEDIA_REMOVED);
        filter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTABLE);
        filter.addDataScheme("file");
        try {
            registerReceiver(storageReceiver, filter);
            storageReceiverRegistered = true;
        } catch (Throwable ignored) { }
    }

    private boolean isRemovableFolderSelection(String saved) {
        if (saved == null || saved.length() == 0) return false;
        String path = saved.replace('\\', '/').toLowerCase(java.util.Locale.US);
        if (path.startsWith("/storage/") && !path.startsWith("/storage/emulated/")) return true;
        if (path.startsWith("/mnt/media_rw/") || path.startsWith("/mnt/usb")) return true;
        // SAF document ID для съёмного тома обычно имеет вид UUID:relative/path.
        // primary: соответствует внутреннему общему хранилищу и не сбрасывается.
        if (path.startsWith("content://") && path.contains("/tree/")) {
            try {
                String decoded = Uri.decode(saved);
                int marker = decoded.indexOf("/tree/");
                if (marker >= 0) {
                    String documentId = decoded.substring(marker + 6);
                    int end = documentId.indexOf('/');
                    if (end >= 0) documentId = documentId.substring(0, end);
                    int colon = documentId.indexOf(':');
                    String volume = colon >= 0 ? documentId.substring(0, colon) : documentId;
                    return volume.length() > 0 && !"primary".equalsIgnoreCase(volume);
                }
            } catch (Throwable ignored) { }
        }
        return false;
    }

    private void unregisterStorageReceiver() {
        if (!storageReceiverRegistered || storageReceiver == null) return;
        try { unregisterReceiver(storageReceiver); } catch (Throwable ignored) { }
        storageReceiverRegistered = false;
        storageReceiver = null;
    }

    /** Освобождает только неактивные ресурсы: Bitmap текущего кадра не трогаем. */
    private void trimInactiveImageMemory() {
        try { thumbnailCache.evictAll(); } catch (Throwable ignored) { }
        // Сбрасываем ожидающие миниатюры: GridView запросит их снова при необходимости.
        cancelQueuedThumbnailWork();
        if (imgA != null && imgA != cur && imgA.getVisibility() != View.VISIBLE) {
            cancelLayerAnimator(imgA);
            releaseLayer(imgA);
        }
        if (imgB != null && imgB != cur && imgB.getVisibility() != View.VISIBLE) {
            cancelLayerAnimator(imgB);
            releaseLayer(imgB);
        }
    }

    @Override
    public void onLowMemory() {
        trimInactiveImageMemory();
        super.onLowMemory();
    }

    @Override
    public void onTrimMemory(int level) {
        // API 14+: при скрытии UI или давлении на память сбрасываем кэш,
        // не освобождая Bitmap, который прямо сейчас отображается на экране.
        if (level >= TRIM_MEMORY_RUNNING_LOW) trimInactiveImageMemory();
        super.onTrimMemory(level);
    }

    @Override
    protected void onDestroy() {
        playing = false;
        stopMusic(); stopRadio();
        reqToken++;
        displayToken++;
        scanToken++;
        ui.removeCallbacks(nextRun);
        ui.removeCallbacks(wxRun);
        try { if (activeScan != null) activeScan.cancel(true); } catch (Throwable t) { }
        // Не оставляем сетевую проверку станций жить после уничтожения Activity.
        try { radioPool.shutdownNow(); } catch (Throwable t) { }
        try { scanPool.shutdownNow(); } catch (Throwable t) { }
        try { ioPool.shutdownNow(); } catch (Throwable t) { }
        try { cancelPendingDecodeWork(); } catch (Throwable t) { }
        try { decodePool.shutdownNow(); } catch (Throwable t) { }
        try { thumbnailPool.shutdownNow(); } catch (Throwable t) { }
        galleryToken++;
        previewToken++;
        if (previewBitmap != null && !previewBitmap.isRecycled()) previewBitmap.recycle();
        previewBitmap = null;
        thumbnailCache.evictAll();
        if (animatorA != null) animatorA.cancel();
        if (animatorB != null) animatorB.cancel();
        if (darkAnimator != null) darkAnimator.cancel();
        releaseLayer(imgA);
        releaseLayer(imgB);
        stopRadio();
        super.onDestroy();
    }

    /* ---------- настройки ---------- */

    private String pref(String k, String def) { return getSharedPreferences(PREFS, MODE_PRIVATE).getString(k, def); }
    private int prefI(String k, int def) { return getSharedPreferences(PREFS, MODE_PRIVATE).getInt(k, def); }
    private long prefL(String k, long def) { return getSharedPreferences(PREFS, MODE_PRIVATE).getLong(k, def); }
    private boolean prefB(String k, boolean def) { return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(k, def); }
    private void put(String k, String v) { getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(k, v).commit(); }
    // Частые отметки текущего слайда не должны синхронно записываться на UI-потоке.
    private void putAsync(String k, String v) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(k, v).apply();
    }
    private void put(String k, int v) { getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(k, v).commit(); }
    private void put(String k, long v) { getSharedPreferences(PREFS, MODE_PRIVATE).edit().putLong(k, v).commit(); }
    private void put(String k, boolean v) { getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(k, v).commit(); }

    private void savePrefs() {
        String iv = intervalE == null ? "6" : intervalE.getText().toString().trim();
        int n = 6;
        try { n = Integer.parseInt(iv); } catch (Exception e) { }
        if (n < 1) n = 1; if (n > 3600) n = 3600;
        put("interval", n);
        if (shuffleC != null) put("shuffle", shuffleC.isChecked());
        if (fadeC != null) put("fx_fade", fadeC.isChecked());
        if (slideC != null) put("fx_slide", slideC.isChecked());
        if (kenC != null) put("fx_ken", kenC.isChecked());
        if (darkC != null) put("fx_dark", darkC.isChecked());
        if (zoomC != null) put("fx_zoom", zoomC.isChecked());
        if (verticalC != null) put("fx_vertical", verticalC.isChecked());
        int fp = 0;
        try { if (fillS != null) fp = fillS.getSelectedItemPosition(); } catch (Throwable ignored) { }
        put("fill_mode", supportsAmbiLight() ? fillModeForSelection(fp) : FILL_OFF);
        if (scheduleC != null) put("schedule_enabled", scheduleC.isChecked());
        if (autoStartC != null) put("autostart_enabled", autoStartC.isChecked());
        if (protectC != null) put("pin_enabled", protectC.isChecked());
        int sp = 0;
        try { if (scaleS != null) sp = scaleS.getSelectedItemPosition(); } catch (Throwable t) { }
        put("scale", (sp == 1) ? "contain" : (sp == 2) ? "stretch" : "cover");
        applyScale();
        if (cityE != null) put("city", cityE.getText().toString().trim());
        if (excludeE != null) put("exclude_dirs", excludeE.getText().toString().trim());
        if (musicFolderE != null) put("music_folder", musicFolderE.getText().toString().trim());
    }

    private int dp(float v) { return (int) (getResources().getDisplayMetrics().density * v + 0.5f); }

    private TextView mkText(String s, float sizeDp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setShadowLayer(4f, 0f, 1.5f, 0xB3000000);
        return t;
    }

    /* ---------- интерфейс ---------- */

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xff05070b);

        // Изображения живут в отдельном нижнем контейнере: анимация слоёв
        // больше не меняет порядок часов, панели и затемняющей подложки.
        imageHost = new FrameLayout(this);
        imageHost.setBackgroundColor(Color.BLACK);
        imageHost.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        fillImage = new FillEffectView(this);
        fillImage.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        fillImage.setAlpha(0f);
        fillImage.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        imageHost.addView(fillImage);
        fillImageNext = new FillEffectView(this);
        fillImageNext.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        fillImageNext.setAlpha(0f);
        fillImageNext.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        imageHost.addView(fillImageNext);
        root.addView(imageHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        imgA = mkLayer();
        imgB = mkLayer();
        cur = imgA;

        darkOverlay = new View(this);
        darkOverlay.setBackgroundColor(Color.BLACK);
        darkOverlay.setAlpha(0f);
        darkOverlay.setVisibility(View.GONE);
        root.addView(darkOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlayBox = new LinearLayout(this);
        overlayBox.setOrientation(LinearLayout.VERTICAL);
        overlayBox.setPadding(dp(24), dp(18), dp(24), 0);
        overlayBox.setGravity(Gravity.RIGHT);
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.gravity = Gravity.TOP | Gravity.RIGHT;
        overlayBox.setLayoutParams(olp);

        clockT = mkText("00:00", 58f, Color.WHITE, true);
        clockT.setGravity(Gravity.RIGHT);
        dateT = mkText("", 19f, Color.WHITE, false);
        dateT.setGravity(Gravity.RIGHT);
        wxT = mkText("", 20f, Color.WHITE, false);
        wxT.setGravity(Gravity.RIGHT);
        overlayBox.addView(clockT);
        overlayBox.addView(dateT);
        overlayBox.addView(wxT);
        root.addView(overlayBox);

        radioIcon = new RadioIconView(this);
        FrameLayout.LayoutParams radioIconLp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.BOTTOM | Gravity.LEFT);
        radioIconLp.leftMargin = dp(12);
        radioIconLp.bottomMargin = dp(8);
        radioIcon.setLayoutParams(radioIconLp);
        radioIcon.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleMute(); } });
        radioIcon.setVisibility(View.GONE);
        root.addView(radioIcon);

        gearBtn = new GearIconView(this);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.BOTTOM | Gravity.RIGHT);
        glp.rightMargin = dp(8); glp.bottomMargin = 0;
        gearBtn.setLayoutParams(glp);
        root.addView(gearBtn);
        gearBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { requestPanelToggle(); }
        });

        playbackBar = new LinearLayout(this);
        playbackBar.setOrientation(LinearLayout.HORIZONTAL); playbackBar.setGravity(Gravity.CENTER_VERTICAL);
        playbackBar.setPadding(dp(8), dp(2), dp(8), dp(2)); playbackBar.setBackgroundColor(Color.TRANSPARENT);
        playbackPrev = new IconButtonView(this, false); playbackNext = new IconButtonView(this, true);
        playbackInfoT = mkText("", 14f, Color.WHITE, true); playbackInfoT.setGravity(Gravity.CENTER); playbackInfoT.setSingleLine(true); playbackInfoT.setEllipsize(android.text.TextUtils.TruncateAt.END);
        playbackBar.addView(playbackPrev, new LinearLayout.LayoutParams(dp(46), dp(42)));
        playbackBar.addView(playbackInfoT, new LinearLayout.LayoutParams(0, dp(42), 1f));
        playbackBar.addView(playbackNext, new LinearLayout.LayoutParams(dp(46), dp(42)));
        FrameLayout.LayoutParams playbackLp = new FrameLayout.LayoutParams(Math.max(dp(180), Math.min(screenW - dp(120), dp(520))), dp(48), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        playbackLp.bottomMargin = dp(8); playbackBar.setLayoutParams(playbackLp); playbackBar.setVisibility(View.GONE); root.addView(playbackBar);
        playbackPrev.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { stepPlayback(-1); }});
        playbackNext.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { stepPlayback(1); }});

        buildPanel();
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                Math.min(screenW, dp(560)), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT | Gravity.TOP);
        root.addView(panel, panelLp);
        setPanelVisible(true);

        setContentView(root);

        root.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getAction() != MotionEvent.ACTION_UP) return true;
                float x = ev.getX();
                float w = root.getWidth();
                savePrefs();
                if (x < w / 3f) {
                    if (playing) { cursor = (cursor - 2 + order.size()) % order.size(); nextSlide(); }
                } else if (x > w * 2f / 3f) {
                    if (playing) nextSlide();
                } else {
                    toggleFullscreen();
                }
                return true;
            }
        });
    }

    private ImageView mkLayer() {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(Color.BLACK);
        iv.setAlpha(1f);
        iv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        iv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        imageHost.addView(iv);
        return iv;
    }

    private TextView mkLabel(String s) {
        return mkText(s, 15f, 0xffdddddd, false);
    }

    private TextView mkSection(String s) {
        TextView t = mkText(s, 11f, 0xff59c6d2, true);
        t.setShadowLayer(0, 0, 0, 0);
        t.setPadding(0, dp(8), 0, dp(2));
        return t;
    }

    private TextView mkStatus() {
        TextView t = mkText("", 13f, 0xff9e9e9e, false);
        t.setShadowLayer(0, 0, 0, 0);
        t.setTextColor(0xff9eafc2);
        return t;
    }

    private Button mkBtn(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        b.setBackgroundDrawable(makeButtonBackground(0xff176b78, 0xff12444f));
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        return b;
    }

    private EditText mkInput() {
        EditText e = new EditText(this);
        e.setTextColor(Color.WHITE);
        e.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        e.setBackgroundDrawable(makeInputBackground());
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setSingleLine(true);
        return e;
    }

    private CheckBox mkCheck(String s, boolean checked) {
        CheckBox c = new CheckBox(this);
        c.setText(s);
        c.setTextColor(0xffe4eaf2);
        c.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f);
        c.setChecked(checked);
        return c;
    }

    private GradientDrawable rounded(int color, int strokeColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private GradientDrawable makePanelBackground() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xf20b111b, 0xf20d1521});
        d.setCornerRadius(dp(0));
        d.setStroke(dp(1), 0x553c5268);
        return d;
    }

    private GradientDrawable makeButtonBackground(int top, int bottom) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), 0x6659c5d0);
        return d;
    }

    private GradientDrawable makeInputBackground() {
        return rounded(0xff111c2a, 0xff2b4056, 10);
    }

    private void buildPanel() {
        panel = new ScrollView(this);
        panel.setBackgroundDrawable(makePanelBackground());
        panel.setFillViewport(false);
        panel.setVerticalScrollBarEnabled(false);
        panel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        panelBox = new LinearLayout(this);
        panelBox.setOrientation(LinearLayout.VERTICAL);
        panelBox.setPadding(dp(22), dp(20), dp(22), dp(28));
        panel.addView(panelBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = mkText("MAGIX  /  PHOTOFRAME", 19f, 0xfff3f6fb, true);
        title.setShadowLayer(0, 0, 0, 0);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, tl);
        TextView closeBtn = mkText("\u2715", 20f, 0xffef5350, false);
        closeBtn.setPadding(dp(12), dp(4), dp(4), dp(4));
        closeBtn.setShadowLayer(0, 0, 0, 0);
        closeBtn.setClickable(true);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setPanelVisible(false); }
        });
        header.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panelBox.addView(header, vp());
        TextView subtitle = mkText("DIGITAL FRAME  •  SMART SLIDESHOW", 10f, 0xff55c7d4, true);
        subtitle.setShadowLayer(0, 0, 0, 0);
        panelBox.addView(subtitle, vp());
        View accent = new View(this);
        accent.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff25a9b8, 0xff7259d6, 0x007259d6}));
        LinearLayout.LayoutParams accentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        accentLp.topMargin = dp(12);
        panelBox.addView(accent, accentLp);

        panelBox.addView(mkSection("ФОТОГРАФИИ  /  PHOTO SOURCE"), vp());
        folderE = mkInput();
        folderE.setHint("/sdcard/DCIM/Camera");
        panelBox.addView(folderE, vp());
        panelBox.addView(mkLabel("Исключить папки (через запятую или точку с запятой)"), vp());
        excludeE = mkInput();
        excludeE.setHint("например: Thumbnails, .cache, WhatsApp/Media");
        panelBox.addView(excludeE, vp());
        panelBox.addView(mkText("Можно указать имена подпапок или относительные пути. Они и их содержимое не попадут в слайдшоу.", 11f, 0xff9eafc2, false), vp());

        Button browseB = mkBtn("Обзор…");
        panelBox.addView(browseB, vp());
        browseB.setText(android.os.Build.VERSION.SDK_INT >= 21 ? "Выбрать папку…" : "Обзор…");
        browseB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (android.os.Build.VERSION.SDK_INT >= 21) openTreePicker(); else openFolderPicker(); }
        });

        Button loadB = mkBtn("Загрузить фото из папки");
        panelBox.addView(loadB, vp());
        loadB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { savePrefs(); scanFolder(false); }
        });

        Button galleryB = mkBtn("Открыть галерею миниатюр");
        panelBox.addView(galleryB, vp());
        galleryB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { savePrefs(); openThumbnailGallery(); }
        });

        Button clearB = new Button(this);
        clearB.setText("Очистить список локальных фото");
        clearB.setTextColor(Color.WHITE);
        clearB.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        clearB.setBackgroundColor(0xff546e7a);
        clearB.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBox.addView(clearB, vp());
        clearB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                localPhotos.clear();
                rebuildPhotos();
                phStatus("Локальный список очищен (фото на самом устройстве не удалялись).", false);
            }
        });

        phStatus = mkStatus();
        panelBox.addView(phStatus, vp());
        panelBox.addView(mkText("Путь сохраняется: при каждом запуске папка читается заново, новые фото подхватываются автоматически.", 12f, 0xff9e9e9e, false), vp());

        panelBox.addView(mkSection("СЛАЙДШОУ  /  PLAYBACK"), vp());
        panelBox.addView(mkLabel("Интервал между кадрами, секунд"), vp());
        intervalE = mkInput();
        intervalE.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        panelBox.addView(intervalE, vp());

        shuffleC = mkCheck("Показывать в случайном порядке", true);
        panelBox.addView(shuffleC, vp());

        panelBox.addView(mkLabel("Спецэффекты переходов (можно несколько):"), vp());
        fadeC = mkCheck("Плавное затухание (кроссфейд)", true);
        slideC = mkCheck("Скольжение (съезд вбок)", false);
        kenC = mkCheck("Медленный наезд камеры (Ken Burns)", true);
        darkC = mkCheck("Появление из темноты", false);
        zoomC = mkCheck("Плавное увеличение при переходе", false);
        verticalC = mkCheck("Вертикальное скольжение", false);
        scaleS = new Spinner(this);
        ArrayAdapter<String> sad = new DarkSpinnerAdapter(new String[]{"Заполнить экран (обрезать края)", "Вписать целиком (с полями)", "Растянуть на весь экран"});
        sad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        scaleS.setAdapter(sad);
        scaleS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> av, View v, int pos, long id) { savePrefs(); }
            public void onNothingSelected(AdapterView<?> av) { }
        });
        panelBox.addView(fadeC, vp());
        panelBox.addView(slideC, vp());
        panelBox.addView(kenC, vp());
        panelBox.addView(darkC, vp());
        panelBox.addView(zoomC, vp());
        panelBox.addView(verticalC, vp());
        panelBox.addView(mkLabel("Масштабирование фото:"), vp());
        panelBox.addView(scaleS, vp());
        if (supportsAmbiLight()) {
            panelBox.addView(mkLabel("Фон при вписывании фото:"), vp());
            fillS = new Spinner(this);
            ArrayAdapter<String> fillAdapter = new DarkSpinnerAdapter(fillModeLabels());
            fillAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            fillS.setAdapter(fillAdapter);
            fillS.setSelection(fillSelectionForMode(prefI("fill_mode", 0)), false);
            fillS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> av, View v, int pos, long id) {
                    if (pos != 0 && scaleS != null && scaleS.getSelectedItemPosition() != 1) {
                        scaleS.setSelection(1, false);
                        put("scale", "contain");
                        applyScale();
                    }
                    savePrefs();
                    Bitmap current = currentDisplayedBitmap();
                    if (current != null) updateFillBackground(current);
                }
                public void onNothingSelected(AdapterView<?> av) { }
            });
            panelBox.addView(fillS, vp());
        } else {
            fillS = null;
        }

        panelBox.addView(mkSection("ЛОКАЛЬНАЯ МУЗЫКА  /  LOCAL MUSIC"), vp());
        musicFolderE = mkInput(); musicFolderE.setHint("Папка с аудиофайлами"); panelBox.addView(musicFolderE, vp());
        Button musicBrowseB = mkBtn("Выбрать папку с музыкой…"); panelBox.addView(musicBrowseB, vp());
        musicBrowseB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openMusicFolderPicker(); }});
        Button musicPlayB = mkBtn("Воспроизводить локальную музыку"); panelBox.addView(musicPlayB, vp());
        musicPlayB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { savePrefs(); setPanelVisible(false); scanMusicFolder(true); }});
        Button musicStopB = mkBtn("Остановить локальную музыку"); panelBox.addView(musicStopB, vp());
        musicStopB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { stopMusic(); musicStatus("Воспроизведение остановлено.", false); }});
        musicStatusT = mkStatus(); panelBox.addView(musicStatusT, vp());
        panelBox.addView(mkText("Поддерживаются только MP3. Воспроизведение встроено в приложение.", 11f, 0xff9eafc2, false), vp());

        if (supportsModernHttps()) {
        panelBox.addView(mkSection("ОНЛАЙН-РАДИО  /  INTERNET RADIO"), vp());
        panelBox.addView(mkLabel("Жанр:"), vp());
        radioGenreS = new Spinner(this);
        ArrayAdapter<String> genreAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
                new String[]{"Загрузка жанров…"});
        genreAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        radioGenreS.setAdapter(genreAdapter);
        radioGenreS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> av, View v, int pos, long id) { if (radioSpinnerReady) showRadioGenre(pos); }
            public void onNothingSelected(AdapterView<?> av) { }
        });
        panelBox.addView(radioGenreS, vp());
        panelBox.addView(mkLabel("Радиостанция:"), vp());
        radioStationS = new Spinner(this);
        ArrayAdapter<String> radioAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
                new String[]{"Загрузка списка радиостанций…"});
        radioAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        radioStationS.setAdapter(radioAdapter);
        radioStationS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> av, View v, int pos, long id) {
                if (!radioSpinnerReady || pos < 0 || pos >= radioVisibleStations.size()) return;
                RadioStation station = radioVisibleStations.get(pos);
                radioCurrentIndex = radioStations.indexOf(station);
                radioFailoverTried = 0;
                put("radio_station_url", station.url);
                put("radio_station_name", station.name);
                refreshRadioFavoriteButton();
                if (radioRequested) startRadio(station.url);
            }
            public void onNothingSelected(AdapterView<?> av) { }
        });
        panelBox.addView(radioStationS, vp());
        radioFavoriteB = mkBtn("☆ Добавить в избранное");
        panelBox.addView(radioFavoriteB, vp());
        radioFavoriteB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (radioCurrentIndex < 0 || radioCurrentIndex >= radioStations.size()) return;
                toggleRadioFavorite(radioStations.get(radioCurrentIndex));
            }
        });
        Button radioExportB = mkBtn("Экспорт плейлиста и избранного");
        panelBox.addView(radioExportB, vp());
        radioExportB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { exportRadioPlaylist(); } });
        Button radioImportB = mkBtn("Импорт плейлиста");
        panelBox.addView(radioImportB, vp());
        radioImportB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { importRadioPlaylist(); } });
        Button radioRefreshB = mkBtn("Обновить список станций из Radio Browser");
        panelBox.addView(radioRefreshB, vp());
        radioRefreshB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { refreshRadioStationsManually(); } });
        radioValidateB = mkBtn("Проверить доступность всех станций");
        panelBox.addView(radioValidateB, vp());
        radioValidateB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { validateCurrentRadioPlaylist(); } });
        radioEnabledC = mkCheck("Воспроизводить звук радио", prefB("radio_enabled", false));
        panelBox.addView(radioEnabledC, vp());
        radioStatusT = mkStatus();
        panelBox.addView(radioStatusT, vp());
        radioEnabledC.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                applyRadioEnabled(checked);
            }
        });
        }

        panelBox.addView(mkSection("ЗАПУСК УСТРОЙСТВА  /  STARTUP"), vp());
        autoStartC = mkCheck("Автозапуск PhotoFrame при включении планшета", prefB("autostart_enabled", false));
        panelBox.addView(autoStartC, vp());
        panelBox.addView(mkText("Приложение откроется автоматически после полной загрузки Android. Для работы автозапуска приложение должно быть хотя бы один раз запущено вручную после установки.", 11f, 0xff9eafc2, false), vp());
        autoStartC.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                put("autostart_enabled", checked);
                phStatus(checked ? "Автозапуск включён" : "Автозапуск выключен", false);
            }
        });

        panelBox.addView(mkSection("РАСПИСАНИЕ  /  SCHEDULE"), vp());
        scheduleC = mkCheck("Показывать фотографии только по расписанию", false);
        panelBox.addView(scheduleC, vp());
        LinearLayout scheduleRow = new LinearLayout(this);
        scheduleRow.setOrientation(LinearLayout.HORIZONTAL);
        Button startTimeB = mkBtn("Начало");
        Button endTimeB = mkBtn("Окончание");
        scheduleStartT = mkText("08:00", 16f, 0xffe4eaf2, true);
        scheduleEndT = mkText("22:00", 16f, 0xffe4eaf2, true);
        LinearLayout startCol = new LinearLayout(this);
        startCol.setOrientation(LinearLayout.VERTICAL);
        startCol.addView(startTimeB, vp());
        startCol.addView(scheduleStartT, vp());
        LinearLayout endCol = new LinearLayout(this);
        endCol.setOrientation(LinearLayout.VERTICAL);
        endCol.addView(endTimeB, vp());
        endCol.addView(scheduleEndT, vp());
        scheduleRow.addView(startCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        scheduleRow.addView(endCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panelBox.addView(scheduleRow, vp());
        panelBox.addView(mkText("Вне расписания приложение скрывает показ и убирает принудительное удержание экрана. Само устройство должно быть настроено на автоматическое пробуждение, если оно поддерживает такую функцию.", 11f, 0xff9eafc2, false), vp());

        panelBox.addView(mkSection("БУДИЛЬНИК  /  ALARM"), vp());
        if (supportsModernHttps()) {
            panelBox.addView(mkLabel("Источник звука будильника"), vp());
            alarmSourceS = new Spinner(this);
            ArrayAdapter<String> alarmSourceAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, new String[]{"Радио", "Локальная музыка"});
            alarmSourceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            alarmSourceS.setAdapter(alarmSourceAdapter); alarmSourceS.setSelection("music".equals(pref("alarm_source", "radio")) ? 1 : 0, false);
            alarmSourceS.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() { public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { put("alarm_source", pos == 1 ? "music" : "radio"); } public void onNothingSelected(AdapterView<?> p) { } });
            panelBox.addView(alarmSourceS, vp());
        } else put("alarm_source", "music");
        alarmEnabledC = mkCheck("Включать слайдшоу по будильнику", prefB("alarm_enabled", false));
        panelBox.addView(alarmEnabledC, vp());
        Button alarmTimeB = mkBtn("Время будильника");
        alarmTimeT = mkText(pref("alarm_time", "07:00"), 16f, 0xffe4eaf2, true);
        panelBox.addView(alarmTimeB, vp());
        panelBox.addView(alarmTimeT, vp());
        panelBox.addView(mkText(supportsModernHttps()
                ? "Каждый день в указанное время экран включится и запустится слайдшоу. Источник звука выбирается выше."
                : "Каждый день в указанное время экран включится и запустится слайдшоу. Звук будильника — музыка из выбранной локальной папки.", 11f, 0xff9eafc2, false), vp());
        alarmEnabledC.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                put("alarm_enabled", checked); scheduleDailyAlarms(MainActivity.this);
            }
        });
        alarmTimeB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseAlarmTime(); }
        });

        panelBox.addView(mkSection("ЗАЩИТА  /  KIOSK"), vp());
        protectC = mkCheck("Запрашивать PIN при открытии настроек", false);
        panelBox.addView(protectC, vp());
        Button pinB = mkBtn("Установить / изменить PIN");
        panelBox.addView(pinB, vp());
        pinB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showSetPinDialog(); }
        });
        protectC.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                if (checked && pref("settings_pin_hash", "").length() == 0) {
                    showSetPinDialog();
                } else {
                    put("pin_enabled", checked);
                }
            }
        });
        panelBox.addView(mkText("Это защита от случайного открытия панели, а не системная блокировка устройства. Для настоящего Android Lock Task требуется настройка владельца устройства.", 11f, 0xff9eafc2, false), vp());

        scheduleC.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                savePrefs();
                lastScheduleMinute = -1;
                applySchedule(true);
                scheduleDailyAlarms(MainActivity.this);
            }
        });
        startTimeB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseScheduleTime(true); }
        });
        endTimeB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseScheduleTime(false); }
        });

        panelBox.addView(mkSection("ИНФОРМАЦИЯ НА ЭКРАНЕ  /  WIDGETS"), vp());
        panelBox.addView(mkLabel("Часы и погода: город"), vp());
        cityE = mkInput();
        cityE.setHint("Раевская");
        panelBox.addView(cityE, vp());

        Button geoB = mkBtn("Найти город");
        panelBox.addView(geoB, vp());
        geoB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                savePrefs();
                geocodeAndShow();
            }
        });

        gStatus = mkStatus();
        panelBox.addView(gStatus, vp());

        if (supportsModernHttps()) {
        panelBox.addView(mkSection("ОБЛАКО  /  YANDEX DISK"), vp());
        linkE = mkInput();
        linkE.setHint("https://disk.yandex.ru/d/...");
        panelBox.addView(linkE, vp());

        LinearLayout lrow = new LinearLayout(this);
        lrow.setOrientation(LinearLayout.HORIZONTAL);
        Button addLinkB = mkBtn("Добавить ссылку");
        Button clrLinkB = new Button(this);
        clrLinkB.setText("Убрать все");
        clrLinkB.setTextColor(Color.WHITE);
        clrLinkB.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        clrLinkB.setBackgroundColor(0xff546e7a);
        clrLinkB.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = dp(6);
        lrow.addView(addLinkB, lp1);
        lrow.addView(clrLinkB, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        panelBox.addView(lrow, vp());
        addLinkB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String l = linkE.getText().toString().trim();
                if (l.length() == 0) { linkStatus("Вставьте ссылку на папку или фото.", true); return; }
                if (!links.contains(l)) links.add(l);
                linkE.setText("");
                linksToPrefs();
                renderLinks();
                fetchLinks();
            }
        });
        clrLinkB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                links.clear();
                linksToPrefs();
                renderLinks();
                fetchLinks();
            }
        });
        linksT = mkText("", 12f, 0xffbdbdbd, false);
        linksT.setShadowLayer(0, 0, 0, 0);
        panelBox.addView(linksT, vp());
        linkStatus = mkStatus();
        panelBox.addView(linkStatus, vp());
        }

        Button showB = mkBtn("Показ");
        panelBox.addView(showB, vp());
        showB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { savePrefs(); startShow(); }
        });

        Button quitB = new Button(this);
        quitB.setText("Закрыть приложение");
        quitB.setTextColor(Color.WHITE);
        quitB.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        quitB.setBackgroundColor(0xff84343a);
        quitB.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBox.addView(quitB, vp());
        quitB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });

        Button resetB = new Button(this);
        resetB.setText("Сбросить пользовательские настройки");
        resetB.setTextColor(0xffffcdd2);
        resetB.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
        resetB.setBackgroundDrawable(rounded(0xff33232a, 0xff75404b, 10));
        resetB.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBox.addView(resetB, vp());
        resetB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { confirmResetSettings(); }
        });
    }

    private void requestPanelToggle() {
        if (panelOpen) {
            setPanelVisible(false);
            return;
        }
        if (prefB("pin_enabled", false)) showUnlockPinDialog();
        else setPanelVisible(true);
    }

    private String createPinSalt() {
        try {
            byte[] salt = new byte[16];
            new java.security.SecureRandom().nextBytes(salt);
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < salt.length; i++) out.append(String.format(java.util.Locale.US, "%02x", salt[i] & 0xff));
            return out.toString();
        } catch (Throwable t) { return String.valueOf(System.currentTimeMillis()); }
    }

    private String hashPin(String pin, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((salt + ":" + pin).getBytes("UTF-8"));
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < bytes.length; i++) out.append(String.format(java.util.Locale.US, "%02x", bytes[i] & 0xff));
            return out.toString();
        } catch (Throwable t) { return ""; }
    }

    private void showSetPinDialog() {
        final EditText pin = mkInput();
        pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("PIN-код, 4–8 цифр");
        new AlertDialog.Builder(this).setTitle("Защита настроек")
                .setMessage("Введите новый PIN-код. Он будет храниться в виде криптографического хеша.")
                .setView(pin).setNegativeButton("Отмена", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        if (protectC != null && pref("settings_pin_hash", "").length() == 0) protectC.setChecked(false);
                    }
                }).setPositiveButton("Сохранить", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String value = pin.getText().toString();
                        if (value.length() < 4 || value.length() > 8 || !value.matches("[0-9]+")) {
                            phStatus("PIN должен содержать от 4 до 8 цифр.", true);
                            if (protectC != null) protectC.setChecked(false);
                            return;
                        }
                        String salt = createPinSalt();
                        put("settings_pin_salt", salt);
                        put("settings_pin_hash", hashPin(value, salt));
                        put("pin_enabled", true);
                        if (protectC != null) protectC.setChecked(true);
                        phStatus("PIN для настроек установлен.", false);
                    }
                }).show();
    }

    private void showUnlockPinDialog() {
        final EditText pin = mkInput();
        pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("Введите PIN-код");
        new AlertDialog.Builder(this).setTitle("Разблокировка настроек")
                .setView(pin).setNegativeButton("Отмена", null)
                .setPositiveButton("Открыть", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String expected = pref("settings_pin_hash", "");
                        String salt = pref("settings_pin_salt", "");
                        if (expected.length() > 0 && expected.equals(hashPin(pin.getText().toString(), salt))) {
                            setPanelVisible(true);
                        } else {
                            phStatus("Неверный PIN-код.", true);
                        }
                    }
                }).show();
    }

    private void updateScheduleLabels() {
        if (scheduleStartT != null) scheduleStartT.setText(pref("schedule_start", "08:00"));
        if (scheduleEndT != null) scheduleEndT.setText(pref("schedule_end", "22:00"));
    }

    private void chooseScheduleTime(final boolean start) {
        String key = start ? "schedule_start" : "schedule_end";
        String value = pref(key, start ? "08:00" : "22:00");
        int hour = 8, minute = 0;
        try {
            String[] parts = value.split(":");
            hour = Integer.parseInt(parts[0]);
            minute = Integer.parseInt(parts[1]);
        } catch (Throwable ignored) { }
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker view, int hourOfDay, int minuteOfHour) {
                String value = String.format(java.util.Locale.US, "%02d:%02d", hourOfDay, minuteOfHour);
                put(start ? "schedule_start" : "schedule_end", value);
                updateScheduleLabels();
                lastScheduleMinute = -1;
                applySchedule(true);
                scheduleDailyAlarms(MainActivity.this);
            }
        }, hour, minute, true).show();
    }

    private void chooseAlarmTime() {
        String value = pref("alarm_time", "07:00"); int h = 7, m = 0;
        try { String[] p = value.split(":"); h = Integer.parseInt(p[0]); m = Integer.parseInt(p[1]); } catch (Throwable ignored) { }
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker view, int hour, int minute) {
                String v = String.format(java.util.Locale.US, "%02d:%02d", hour, minute);
                put("alarm_time", v); if (alarmTimeT != null) alarmTimeT.setText(v);
                scheduleDailyAlarms(MainActivity.this);
            }
        }, h, m, true).show();
    }

    static void setAlarmOverrideUntil(Context context) {
        android.content.SharedPreferences p = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!p.getBoolean("schedule_enabled", false)) { p.edit().putLong("alarm_override_until", System.currentTimeMillis() + 12L * 60L * 60L * 1000L).commit(); return; }
        String end = p.getString("schedule_end", "22:00"); int mins = 1320;
        try { String[] a = end.split(":"); mins = Integer.parseInt(a[0]) * 60 + Integer.parseInt(a[1]); } catch (Throwable ignored) { }
        Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, mins / 60); c.set(Calendar.MINUTE, mins % 60); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1);
        p.edit().putLong("alarm_override_until", c.getTimeInMillis()).commit();
    }

    static void scheduleDailyAlarms(Context context) {
        android.content.SharedPreferences p = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        scheduleOneDaily(context, 5101, "alarm_enabled", "alarm_time", "ru.magix.photoframe.ALARM");
        scheduleOneDaily(context, 5102, "schedule_enabled", "schedule_start", "ru.magix.photoframe.SCHEDULE_START");
    }

    private static void scheduleOneDaily(Context context, int requestCode, String enabledKey, String timeKey, String action) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(context, AlarmReceiver.class); i.setAction(action);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 23) piFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, requestCode, i, piFlags);
        android.content.SharedPreferences p = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!p.getBoolean(enabledKey, false)) { am.cancel(pi); return; }
        String value = p.getString(timeKey, requestCode == 5101 ? "07:00" : "08:00");
        int mins = 420; try { String[] a = value.split(":"); mins = Integer.parseInt(a[0]) * 60 + Integer.parseInt(a[1]); } catch (Throwable ignored) { }
        Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, mins / 60); c.set(Calendar.MINUTE, mins % 60); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 19) am.setExact(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            else am.set(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
        } catch (SecurityException denied) {
            // На Android 12+ без разрешения точного будильника используем доступный неточный вариант.
            if (android.os.Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            else am.set(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
        }
    }

    private int parseMinutes(String value, int fallback) {
        try {
            String[] parts = value.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) return fallback;
            return h * 60 + m;
        } catch (Throwable t) { return fallback; }
    }

    private boolean isBeforeScheduleEnd() {
        if (!prefB("schedule_enabled", false)) return true;
        return prefL("alarm_override_until", 0L) > System.currentTimeMillis();
    }

    private boolean isWithinSchedule() {
        if (!prefB("schedule_enabled", false)) return true;
        Calendar now = Calendar.getInstance();
        int current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int start = parseMinutes(pref("schedule_start", "08:00"), 480);
        int end = parseMinutes(pref("schedule_end", "22:00"), 1320);
        if (start == end) return true;
        if (start < end) return current >= start && current < end;
        return current >= start || current < end;
    }

    private void applySchedule(boolean force) {
        boolean active = isWithinSchedule() || (alarmOverrideActive && isBeforeScheduleEnd());
        if (!force && active == scheduleIsActive) return;
        scheduleIsActive = active;
        if (active) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowManager.LayoutParams attrs = getWindow().getAttributes();
            attrs.screenBrightness = -1f;
            getWindow().setAttributes(attrs);
            if (gearBtn != null) gearBtn.setVisibility(View.VISIBLE);
            if (!playing && photos.size() > 0) startShow();
        } else {
            alarmOverrideActive = false;
            ui.removeCallbacks(nextRun);
            playing = false;
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            // Не держим дисплей включённым: Android выключит его по системному тайм-ауту.
            // Яркость не принудительно обнуляем, чтобы не оставлять подсветку/экран в странном состоянии.
            if (gearBtn != null) gearBtn.setVisibility(View.GONE);
            if (panel != null) setPanelVisible(false);
        }
    }

    private boolean isRadioPlaying(){try{return radioPlayer!=null&&radioPlayer.isPlaying();}catch(Throwable t){return false;}}
    private boolean isMusicPlaying(){try{return musicPlayer!=null&&musicPlayer.isPlaying();}catch(Throwable t){return false;}}
    private void updatePlaybackBar(){if(playbackBar==null)return;boolean radio=isRadioPlaying(),music=isMusicPlaying(),audioActive=radio||music;boolean controlsVisible=!panelOpen&&!muted&&audioActive;playbackBar.setBackgroundColor(Color.TRANSPARENT);playbackBar.setVisibility(controlsVisible?View.VISIBLE:View.GONE);if(controlsVisible){playbackInfoT.setText(radio?pref("radio_station_name","Радио"):(musicCurrentIndex>=0&&musicCurrentIndex<musicTracks.size()?musicTrackName(musicTracks.get(musicCurrentIndex)):"Аудио"));playbackBar.bringToFront();}if(radioIcon!=null){radioIcon.setPlaying(!muted);boolean speakerVisible=!panelOpen&&audioActive;radioIcon.setVisibility(speakerVisible?View.VISIBLE:View.GONE);if(speakerVisible)radioIcon.bringToFront();}}
    private void toggleMute(){muted=!muted;put("audio_muted",muted);float v=muted?0f:1f;try{if(radioPlayer!=null)radioPlayer.setVolume(v,v);}catch(Throwable ignored){}try{if(musicPlayer!=null)musicPlayer.setVolume(v);}catch(Throwable ignored){}if(radioIcon!=null)radioIcon.setPlaying(!muted);updatePlaybackBar();}
    private void stepPlayback(int delta){if(isRadioPlaying()){if(radioStations.isEmpty())return;radioCurrentIndex=(radioCurrentIndex+delta+radioStations.size())%radioStations.size();radioFailoverTried=0;RadioStation st=radioStations.get(radioCurrentIndex);put("radio_station_url",st.url);put("radio_station_name",st.name);if(radioStationS!=null){boolean ready=radioSpinnerReady;radioSpinnerReady=false;radioStationS.setSelection(radioCurrentIndex,false);radioSpinnerReady=ready;}startRadio(st.url);}else if(isMusicPlaying()||musicPlayer!=null){if(musicTracks.isEmpty())return;playMusicAt((musicCurrentIndex+delta+musicTracks.size())%musicTracks.size());}}
    private void stopMusic(){Mp3PlaybackEngine old=musicPlayer;musicPlayer=null;if(old!=null){try{old.stop();}catch(Throwable ignored){}}updatePlaybackBar();}
    private void scanMusicFolder(final boolean start){final String path=musicFolderE==null?pref("music_folder",""):musicFolderE.getText().toString().trim();if(path.length()==0){musicStatus("Сначала выберите папку с музыкой.",true);return;}if(path.startsWith("content://")){scanSafMusicFolder(Uri.parse(path),start);return;}put("music_folder",path);musicStatus("Ищу аудиофайлы…",false);ioPool.execute(new Runnable(){public void run(){final List<File> found=new ArrayList<File>();collectMusic(resolveDir(path),found,0);Collections.sort(found,new java.util.Comparator<File>(){public int compare(File x,File y){return x.getName().compareToIgnoreCase(y.getName());}});ui.post(new Runnable(){public void run(){musicTracks.clear();musicTracks.addAll(found);musicTrackNames.clear();musicTrackSources.clear();failedMusicTracks.clear();musicCurrentIndex=-1;if(found.isEmpty()){stopMusic();musicStatus("В папке не найдено аудиофайлов.",true);}else{musicStatus("Найдено файлов: "+found.size(),false);if(start){radioRequested=false;put("radio_enabled",false);stopRadio();playMusicAt(0);}}}});}});}
    private void collectMusic(File dir,List<File> out,int depth){if(dir==null||depth>12||out.size()>=2000||!dir.canRead())return;File[] fs=dir.listFiles();if(fs==null)return;for(File f:fs){if(out.size()>=2000)return;if(f.isDirectory()){collectMusic(f,out,depth+1);}else if(f.isFile()&&f.canRead()&&f.getName().toLowerCase(java.util.Locale.US).endsWith(".mp3")){out.add(f);}}}
    private void playMusicAt(final int index){
        if(index<0||index>=musicTracks.size())return;
        final File track=musicTracks.get(index);
        final String source=musicTrackSources.containsKey(track.getPath())?musicTrackSources.get(track.getPath()):track.getPath();
        failedMusicTracks.remove(track.getPath());
        stopRadio();radioRequested=false;put("radio_enabled",false);stopMusic();
        musicCurrentIndex=index;
        final Mp3PlaybackEngine player=new Mp3PlaybackEngine();
        musicPlayer=player;
        player.start(this,source,muted?0f:1f,new Mp3PlaybackEngine.Listener(){
            public void onStarted(){
                ui.post(new Runnable(){public void run(){
                    if(musicPlayer!=player||isFinishing())return;
                    musicStatus("Играет: "+musicTrackName(track),false);
                    updatePlaybackBar();
                }});
            }
            public void onCompleted(){
                ui.post(new Runnable(){public void run(){
                    if(musicPlayer!=player||musicTracks.isEmpty())return;
                    musicPlayer=null;
                    int next=nextPlayableMusicIndex();
                    if(next>=0)playMusicAt(next);
                    else{musicCurrentIndex=-1;musicStatus("Все MP3 в папке уже воспроизведены.",false);updatePlaybackBar();}
                }});
            }
            public void onError(final Throwable error){
                ui.post(new Runnable(){public void run(){
                    if(musicPlayer!=player)return;
                    failMusicTrack(player,index,error==null?"неизвестная ошибка":error.getClass().getSimpleName()+": "+error.getMessage());
                }});
            }
        });
        updatePlaybackBar();
    }
    private void failMusicTrack(Mp3PlaybackEngine player,int index,String reason){
        if(musicPlayer!=player||index<0||index>=musicTracks.size())return;
        File track=musicTracks.get(index);
        failedMusicTracks.add(track.getPath());
        musicPlayer=null;
        try{player.stop();}catch(Throwable ignored){}
        updatePlaybackBar();
        int next=nextPlayableMusicIndex();
        if(next>=0){musicStatus("Не удалось декодировать "+musicTrackName(track)+" ("+reason+"). Пропускаю файл…",true);playMusicAt(next);}
        else{musicCurrentIndex=-1;musicStatus("Не удалось декодировать MP3 из выбранной папки. Файл: "+musicTrackName(track)+" ("+reason+").",true);updatePlaybackBar();}
    }
    private void musicStatus(final String m,final boolean err){runOnUiThread(new Runnable(){public void run(){if(musicStatusT!=null){musicStatusT.setText(m);musicStatusT.setTextColor(err?0xffff8a80:0xff9eafc2);}}});}
    private String musicTrackName(File track){String n=musicTrackNames.get(track.getPath());if(n!=null)return n;String p=track.getPath();int slash=p.lastIndexOf("/");return slash>=0?p.substring(slash+1):track.getName();}
    private int nextPlayableMusicIndex(){if(musicTracks.isEmpty())return -1;for(int k=1;k<=musicTracks.size();k++){int ix=(musicCurrentIndex+k)%musicTracks.size();if(!failedMusicTracks.contains(musicTracks.get(ix).getPath()))return ix;}return -1;}
    private void handleMusicTreeResult(Intent data) {
        Uri tree=data.getData();if(tree==null)return;
        try{int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);getContentResolver().getClass().getMethod("takePersistableUriPermission",Uri.class,int.class).invoke(getContentResolver(),tree,Integer.valueOf(flags));}catch(Throwable ignored){}
        String value=tree.toString();put("music_folder",value);if(musicFolderE!=null)musicFolderE.setText(value);scanSafMusicFolder(tree,true);
    }
    private void scanSafMusicFolder(final Uri tree,final boolean start) {
        musicStatus("Ищу аудиофайлы…",false);
        ioPool.execute(new Runnable(){public void run(){
            final List<String[]> tracks=SafAudioTreeScanner.scan(MainActivity.this,tree);
            runOnUiThread(new Runnable(){public void run(){musicTracks.clear();musicTrackNames.clear();musicTrackSources.clear();failedMusicTracks.clear();musicCurrentIndex=-1;
                for(int i=0;i<tracks.size();i++){String[] item=tracks.get(i);File key=new File("saf-track-"+i+".mp3");musicTracks.add(key);musicTrackNames.put(key.getPath(),item[1]);musicTrackSources.put(key.getPath(),item[0]);}
                if(tracks.isEmpty()){stopMusic();musicStatus("В выбранной папке не найдено аудиофайлов или нет доступа.",true);}
                else{musicStatus("Найдено файлов: "+tracks.size(),false);if(start){radioRequested=false;put("radio_enabled",false);stopRadio();playMusicAt(0);}}
            }});
        }});
    }
    private void openMusicFolderPicker(){if(android.os.Build.VERSION.SDK_INT>=21){try{Intent it=new Intent("android.intent.action.OPEN_DOCUMENT_TREE");it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);startActivityForResult(it,REQUEST_MUSIC_TREE);return;}catch(Throwable ignored){}}File initial=resolveDir(pref("music_folder",Environment.getExternalStorageDirectory().getAbsolutePath()));musicBrowsePath=initial.isDirectory()?initial.getAbsolutePath():Environment.getExternalStorageDirectory().getAbsolutePath();showMusicFolderContents();}
    private void showMusicFolderContents(){final File dir=new File(musicBrowsePath);File[] raw=dir.listFiles();final List<File> dirs=new ArrayList<File>();if(raw!=null)for(File f:raw)if(f.isDirectory()&&f.canRead())dirs.add(f);Collections.sort(dirs,new java.util.Comparator<File>(){public int compare(File x,File y){return x.getName().compareToIgnoreCase(y.getName());}});String[] names=new String[dirs.size()+1];names[0]=".. (на уровень выше)";for(int i=0;i<dirs.size();i++)names[i+1]=dirs.get(i).getName();AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(musicBrowsePath).setItems(names,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){if(w==0){File p=dir.getParentFile();if(p!=null){musicBrowsePath=p.getAbsolutePath();showMusicFolderContents();}}else{musicBrowsePath=dirs.get(w-1).getAbsolutePath();showMusicFolderContents();}}});b.setPositiveButton("Выбрать эту папку",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){if(musicFolderE!=null)musicFolderE.setText(musicBrowsePath);put("music_folder",musicBrowsePath);musicStatus("Папка выбрана.",false);}}).setNegativeButton("Отмена",null).show();}

    private class DarkSpinnerAdapter extends ArrayAdapter<String> {
        DarkSpinnerAdapter(String[] values) { super(MainActivity.this, android.R.layout.simple_spinner_item, values); }
        private TextView row(String value, boolean dropdown) {
            TextView t = new TextView(MainActivity.this);
            t.setText(value); t.setTextColor(dropdown ? 0xffe8edf5 : Color.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(dp(12), dp(dropdown ? 12 : 10), dp(12), dp(dropdown ? 12 : 10));
            if (dropdown) t.setBackgroundColor(0xff172332);
            return t;
        }
        public View getView(int position, View convertView, ViewGroup parent) {
            return row(getItem(position), false);
        }
        public View getDropDownView(int position, View convertView, ViewGroup parent) {
            return row(getItem(position), true);
        }
    }

    private class GearIconView extends View{private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);GearIconView(Context c){super(c);setClickable(true);setFocusable(true);}protected void onDraw(Canvas c){super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f,r=dp(10);p.setColor(0x99ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);for(int i=0;i<8;i++){double a=Math.PI*i/4;c.drawLine(x+(float)Math.cos(a)*r,y+(float)Math.sin(a)*r,x+(float)Math.cos(a)*(r+dp(5)),y+(float)Math.sin(a)*(r+dp(5)),p);}c.drawCircle(x,y,r,p);c.drawCircle(x,y,dp(3),p);}}
    private class IconButtonView extends View{private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final boolean forward;IconButtonView(Context c,boolean f){super(c);forward=f;setClickable(true);setFocusable(true);}protected void onDraw(Canvas c){super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f;p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2.5f));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);Path a=new Path();if(forward){a.moveTo(x-dp(6),y-dp(11));a.lineTo(x+dp(5),y);a.lineTo(x-dp(6),y+dp(11));}else{a.moveTo(x+dp(6),y-dp(11));a.lineTo(x-dp(5),y);a.lineTo(x+dp(6),y+dp(11));}c.drawPath(a,p);}}

    private static class RadioStation {
        final String uuid;
        final String name;
        final String url;
        final List<String> genres = new ArrayList<String>();
        RadioStation(String uuid, String name, String url) {
            this.uuid = uuid == null ? "" : uuid;
            this.name = name == null || name.length() == 0 ? "Радиостанция" : name;
            this.url = url;
        }
        void addGenre(String genre) {
            if (genre != null && genre.length() > 0 && !genres.contains(genre)) genres.add(genre);
        }
        boolean hasGenre(String genre) { return genres.contains(genre); }
        String sortGenre() { return genres.isEmpty() ? "Без жанра" : genres.get(0); }
    }

    private static final String[][] RADIO_CATEGORY_TAGS = {
        {"Новости", "news", "новости"},
        {"Разговорные", "talk", "информационные", "разговорные"},
        {"Поп", "pop", "поп"},
        {"Рок", "rock", "рок"},
        {"Танцевальная", "dance", "танцевальная"},
        {"Электронная", "electronic", "электронная"},
        {"Джаз", "jazz", "джаз"},
        {"Классическая", "classical", "классическая"},
        {"Релакс", "chillout", "релакс"},
        {"Хип-хоп / рэп", "hip hop", "рэп", "хип-хоп"},
        {"Шансон", "шансон"},
        {"80-е", "80s", "80-е"},
        {"90-е", "90s", "90-е"},
        {"70-е", "70s"},
        {"60-е", "60s"},
        {"Ретро", "retro", "ретро"},
        {"Детские", "kids", "детские", "детское", "детская"},
        {"Спорт", "sport", "спорт"},
        {"Религия", "religion", "религия"},
        {"Фолк", "folk", "фолк"},
        {"Этно", "ethno", "этно"},
        {"Игры", "game", "игры"},
        {"Авто", "auto", "авто"},
        {"Армия", "military", "армия"},
        {"Юмор", "юмор", "humor"},
        {"Романтика", "romance", "романтика"},
        {"Любовь", "love"},
        {"Бард / авторская песня", "бард", "авторская песня"},
        {"Народная", "narod", "народная"}
    };

    private void ensureRadioPlaylistLoadedOnce() {
        if (radioAutoRefreshAttempted || !radioStations.isEmpty() || radioLoadRunning) return;
        radioAutoRefreshAttempted = true;
        loadRadioStations();
    }

    private void refreshRadioStationsManually() {
        if (radioLoadRunning || radioValidationRunning) {
            radioStatus("Дождитесь завершения текущей загрузки или проверки.", false);
            return;
        }
        loadRadioStations();
    }

    private void loadRadioStations() {
        if (!supportsModernHttps() || radioLoadRunning) return;
        radioLoadRunning = true;
        if (radioStatusT != null) radioStatus("Загружаю категории Radio Browser…", false);
        radioPool.execute(new Runnable() {
            public void run() {
                final Map<String, RadioStation> unique = new java.util.LinkedHashMap<String, RadioStation>();
                int requests = 0;
                try {
                    for (int categoryIndex = 0; categoryIndex < RADIO_CATEGORY_TAGS.length; categoryIndex++) {
                        String[] category = RADIO_CATEGORY_TAGS[categoryIndex];
                        String displayGenre = category[0];
                        for (int tagIndex = 1; tagIndex < category.length; tagIndex++) {
                            if (Thread.currentThread().isInterrupted()) { radioLoadRunning = false; return; }
                            String tag = category[tagIndex];
                            String endpoint = "https://de1.api.radio-browser.info/json/stations/search?countrycode=RU&hidebroken=true&order=clickcount&limit=500&tagList="
                                    + URLEncoder.encode(tag, "UTF-8");
                            HttpURLConnection connection = null;
                            BufferedReader reader = null;
                            try {
                                URL api = new URL(endpoint);
                                connection = (HttpURLConnection) api.openConnection();
                                if (connection instanceof HttpsURLConnection) ((HttpsURLConnection) connection).setSSLSocketFactory(tlsFactory());
                                connection.setConnectTimeout(8000);
                                connection.setReadTimeout(12000);
                                connection.setRequestProperty("User-Agent", "PhotoFrame/1.5 (Android)");
                                connection.setRequestProperty("Accept", "application/json");
                                reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"));
                                StringBuilder body = new StringBuilder();
                                char[] buf = new char[8192];
                                int n;
                                while ((n = reader.read(buf)) != -1) body.append(buf, 0, n);
                                JSONArray array = new JSONArray(body.toString());
                                for (int i = 0; i < array.length(); i++) {
                                    JSONObject item = array.optJSONObject(i);
                                    if (item == null) continue;
                                    String stream = item.optString("url_resolved", "");
                                    if (stream.length() == 0) stream = item.optString("url", "");
                                    if (!stream.startsWith("http://") && !stream.startsWith("https://")) continue;
                                    String uuid = item.optString("stationuuid", "");
                                    String key = uuid.length() > 0 ? "id:" + uuid : "url:" + stream.trim().toLowerCase(java.util.Locale.US);
                                    RadioStation station = unique.get(key);
                                    if (station == null) {
                                        station = new RadioStation(uuid, item.optString("name", "Радиостанция"), stream);
                                        unique.put(key, station);
                                    }
                                    station.addGenre(displayGenre);
                                }
                            } catch (Throwable requestError) {
                                // Ошибка одной категории не должна прерывать загрузку остальных.
                            } finally {
                                if (reader != null) try { reader.close(); } catch (Throwable ignored) { }
                                if (connection != null) connection.disconnect();
                            }
                            requests++;
                            if (requests % 10 == 0) {
                                final int completed = requests;
                                radioStatus("Загружено запросов категорий: " + completed + " · уникальных станций: " + unique.size(), false);
                            }
                        }
                    }
                } catch (final Throwable error) {
                    ui.post(new Runnable() { public void run() {
                        radioStatus("Не удалось полностью загрузить категории Radio Browser. Проверьте интернет.", true);
                    }});
                    if (unique.isEmpty()) { radioLoadRunning = false; return; }
                }
                if (unique.isEmpty()) {
                    radioLoadRunning = false;
                    radioStatus("Radio Browser не вернул станции по заданным категориям.", true);
                    return;
                }
                final List<RadioStation> initialList = new ArrayList<RadioStation>(unique.values());
                sortRadioStations(initialList);
                ui.post(new Runnable() { public void run() {
                    showRadioStations(initialList);
                    radioStatus("Загружено " + initialList.size() + " уникальных станций. Проверяю доступность…", false);
                }});
                List<RadioStation> valid = new ArrayList<RadioStation>();
                // Проверяем весь список уникальных станций строго последовательно.
                // Map больше не нужен: освобождаем его до длительной сетевой проверки.
                unique.clear();
                final int validationLimit = initialList.size();
                int checked = 0;
                for (int i = 0; i < validationLimit; i++) {
                    if (Thread.currentThread().isInterrupted()) { radioLoadRunning = false; return; }
                    RadioStation station = initialList.get(i);
                    if (isRadioStationReachable(station.url)) valid.add(station);
                    checked++;
                    if (checked % 25 == 0 || checked == validationLimit) {
                        final int done = checked, total = validationLimit, good = valid.size();
                        radioStatus("Проверка станций: " + done + " из " + total + " · доступно " + good, false);
                    }
                }
                sortRadioStations(valid);
                final List<RadioStation> result = valid;
                ui.post(new Runnable() { public void run() {
                    radioLoadRunning = false;
                    showRadioStations(result);
                    radioStatus("Проверка завершена: доступны " + result.size() + " из " + validationLimit + " станций.", false);
                }});
            }
        });
    }

    // Короткая проверка заголовков потока. Полный каталог не сканируем:
    // недоступные станции дополнительно исключаются автоматическим failover при запуске.
    private boolean isRadioStationReachable(String streamUrl) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(streamUrl).openConnection();
            if (connection instanceof HttpsURLConnection) {
                ((HttpsURLConnection) connection).setSSLSocketFactory(tlsFactory());
            }
            connection.setConnectTimeout(2500);
            connection.setReadTimeout(2500);
            connection.setInstanceFollowRedirects(true);
            connection.setUseCaches(false);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "PhotoFrame/1.5 (Android)");
            connection.setRequestProperty("Range", "bytes=0-0");
            connection.setRequestProperty("Connection", "close");
            int code = connection.getResponseCode();
            // Закрываем входной/ошибочный поток до disconnect, чтобы не оставлять
            // сокеты и буферы незавершёнными при тысячах последовательных проверок.
            InputStream response = null;
            try {
                response = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
                if (response != null) {
                    byte[] one = new byte[1];
                    response.read(one);
                }
            } catch (Throwable ignored) { }
            finally {
                if (response != null) try { response.close(); } catch (Throwable ignored) { }
            }
            return code >= 200 && code < 400;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void validateCurrentRadioPlaylist() {
        if (radioValidationRunning) {
            radioStatus("Проверка уже выполняется.", false);
            return;
        }
        if (radioStations.isEmpty()) {
            radioStatus("Сначала загрузите или импортируйте плейлист.", true);
            return;
        }
        final List<RadioStation> snapshot = new ArrayList<RadioStation>(radioStations);
        radioValidationRunning = true;
        if (radioValidateB != null) radioValidateB.setEnabled(false);
        radioStatus("Начинаю полную проверку: " + snapshot.size() + " станций…", false);
        radioPool.execute(new Runnable() {
            public void run() {
                final List<RadioStation> valid = new ArrayList<RadioStation>();
                for (int i = 0; i < snapshot.size(); i++) {
                    if (Thread.currentThread().isInterrupted()) return;
                    RadioStation station = snapshot.get(i);
                    if (isRadioStationReachable(station.url)) valid.add(station);
                    if ((i + 1) % 25 == 0 || i + 1 == snapshot.size()) {
                        final int done = i + 1, total = snapshot.size(), good = valid.size();
                        radioStatus("Проверка станций: " + done + " из " + total + " · доступно " + good, false);
                    }
                }
                sortRadioStations(valid);
                ui.post(new Runnable() { public void run() {
                    radioValidationRunning = false;
                    if (radioValidateB != null) radioValidateB.setEnabled(true);
                    showRadioStations(valid);
                    radioStatus("Проверка завершена: доступны " + valid.size() + " из " + snapshot.size() + " станций.", false);
                }});
            }
        });
    }

    private void exportRadioPlaylist() {
        try {
            JSONArray stations = new JSONArray();
            for (int i = 0; i < radioStations.size(); i++) {
                RadioStation station = radioStations.get(i);
                JSONObject item = new JSONObject();
                item.put("uuid", station.uuid);
                item.put("name", station.name);
                item.put("url", station.url);
                JSONArray categories = new JSONArray();
                for (int j = 0; j < station.genres.size(); j++) categories.put(station.genres.get(j));
                item.put("categories", categories);
                stations.put(item);
            }
            JSONObject root = new JSONObject();
            root.put("format", "PhotoFrameRadioPlaylist");
            root.put("version", 1);
            root.put("stations", stations);
            JSONArray favorites = new JSONArray();
            for (String id : radioFavoriteIds()) favorites.put(id);
            root.put("favorites", favorites);
            pendingRadioExportJson = root.toString(2);

            if (Build.VERSION.SDK_INT >= 19) {
                Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(Intent.EXTRA_TITLE, "radio-playlist.json");
                startActivityForResult(intent, REQUEST_RADIO_EXPORT);
                radioStatus("Выберите место для сохранения плейлиста.", false);
            } else {
                File out = new File(Environment.getExternalStorageDirectory(), "radio-playlist.json");
                try {
                    writeRadioExportFile(out);
                } catch (Throwable publicStorageError) {
                    File appDir = getExternalFilesDir(null);
                    if (appDir == null) appDir = getFilesDir();
                    out = new File(appDir, "radio-playlist.json");
                    writeRadioExportFile(out);
                }
                radioStatus("Экспортировано " + stations.length() + " станций: " + out.getAbsolutePath(), false);
            }
        } catch (Throwable error) {
            pendingRadioExportJson = null;
            radioStatus("Ошибка экспорта плейлиста: " + error.getMessage(), true);
        }
    }

    private void writeRadioExportFile(File out) throws Exception {
        FileOutputStream stream = new FileOutputStream(out);
        try {
            stream.write(pendingRadioExportJson.getBytes("UTF-8"));
            stream.flush();
        } finally {
            stream.close();
        }
        pendingRadioExportJson = null;
    }

    private void writeRadioExportUri(Uri uri) {
        try {
            if (pendingRadioExportJson == null) throw new java.io.IOException("Нет данных для экспорта");
            java.io.OutputStream stream = getContentResolver().openOutputStream(uri);
            if (stream == null) throw new java.io.IOException("Не удалось открыть файл для записи");
            try {
                stream.write(pendingRadioExportJson.getBytes("UTF-8"));
                stream.flush();
            } finally { stream.close(); }
            pendingRadioExportJson = null;
            radioStatus("Плейлист успешно экспортирован.", false);
        } catch (Throwable error) {
            radioStatus("Ошибка экспорта плейлиста: " + error.getMessage(), true);
        }
    }

    private void importRadioPlaylist() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("application/json");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(intent, "Выберите radio-playlist.json"), REQUEST_RADIO_IMPORT);
        } catch (Throwable error) {
            radioStatus("Не удалось открыть выбор файла.", true);
        }
    }

    private void readRadioPlaylist(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new java.io.IOException("Файл недоступен");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > 8 * 1024 * 1024) throw new java.io.IOException("Файл плейлиста слишком большой");
                    bytes.write(buffer, 0, n);
                }
            } finally { in.close(); }
            JSONObject root = new JSONObject(new String(bytes.toByteArray(), "UTF-8"));
            JSONArray array = root.optJSONArray("stations");
            if (array == null) throw new java.io.IOException("В файле нет списка станций");
            Map<String, RadioStation> unique = new java.util.LinkedHashMap<String, RadioStation>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                String uuid = item.optString("uuid", "");
                String url = item.optString("url", "");
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue;
                String key = uuid.length() > 0 ? "id:" + uuid : "url:" + url.trim().toLowerCase(java.util.Locale.US);
                RadioStation station = unique.get(key);
                if (station == null) {
                    station = new RadioStation(uuid, item.optString("name", "Радиостанция"), url);
                    unique.put(key, station);
                }
                JSONArray cats = item.optJSONArray("categories");
                if (cats != null) for (int j = 0; j < cats.length(); j++) station.addGenre(cats.optString(j, ""));
            }
            if (unique.isEmpty()) throw new java.io.IOException("В файле нет корректных станций");
            JSONArray fav = root.optJSONArray("favorites");
            JSONArray cleanFav = new JSONArray();
            java.util.Set<String> ids = new java.util.HashSet<String>();
            if (fav != null) for (int i = 0; i < fav.length(); i++) {
                String id = fav.optString(i, "");
                if (id.length() > 0 && ids.add(id)) cleanFav.put(id);
            }
            put("radio_favorites", cleanFav.toString());
            List<RadioStation> imported = new ArrayList<RadioStation>(unique.values());
            sortRadioStations(imported);
            showRadioStations(imported);
            radioStatus("Импортировано " + imported.size() + " станций и " + cleanFav.length() + " избранных. Запустите проверку доступности.", false);
        } catch (Throwable error) {
            radioStatus("Ошибка импорта плейлиста: " + error.getMessage(), true);
        }
    }

    private void sortRadioStations(List<RadioStation> stations) {
        Collections.sort(stations, new java.util.Comparator<RadioStation>() {
            public int compare(RadioStation a, RadioStation b) {
                int g = a.sortGenre().compareToIgnoreCase(b.sortGenre());
                return g != 0 ? g : a.name.compareToIgnoreCase(b.name);
            }
        });
    }

    private java.util.Set<String> radioFavoriteIds() {
        java.util.Set<String> ids = new java.util.HashSet<String>();
        try {
            JSONArray a = new JSONArray(pref("radio_favorites", "[]"));
            for (int i = 0; i < a.length(); i++) ids.add(a.getString(i));
        } catch (Throwable ignored) { }
        return ids;
    }

    private boolean isRadioFavorite(RadioStation station) {
        return station != null && station.uuid.length() > 0 && radioFavoriteIds().contains(station.uuid);
    }

    private void toggleRadioFavorite(RadioStation station) {
        if (station == null || station.uuid.length() == 0) {
            radioStatus("У этой станции нет идентификатора для сохранения.", true);
            return;
        }
        java.util.Set<String> ids = radioFavoriteIds();
        if (ids.contains(station.uuid)) ids.remove(station.uuid); else ids.add(station.uuid);
        JSONArray a = new JSONArray();
        for (String id : ids) a.put(id);
        put("radio_favorites", a.toString());
        refreshRadioFavoriteButton();
        if (radioGenreS != null && radioGenreS.getSelectedItemPosition() == 1) showRadioGenre(1);
    }

    private void refreshRadioFavoriteButton() {
        if (radioFavoriteB == null || radioCurrentIndex < 0 || radioCurrentIndex >= radioStations.size()) return;
        radioFavoriteB.setText(isRadioFavorite(radioStations.get(radioCurrentIndex))
                ? "★ Убрать из избранного" : "☆ Добавить в избранное");
    }

    private void showRadioGenre(int genrePosition) {
        if (radioGenreS == null || radioStationS == null) return;
        String selectedGenre = String.valueOf(radioGenreS.getSelectedItem());
        radioVisibleStations.clear();
        for (int i = 0; i < radioStations.size(); i++) {
            RadioStation station = radioStations.get(i);
            if (genrePosition == 1) {
                if (isRadioFavorite(station)) radioVisibleStations.add(station);
            } else if (genrePosition == 0 || station.hasGenre(selectedGenre)) {
                radioVisibleStations.add(station);
            }
        }
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < radioVisibleStations.size(); i++) names.add(radioVisibleStations.get(i).name);
        if (names.isEmpty()) names.add(genrePosition == 1 ? "В избранном пока пусто" : "Нет станций");
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        radioSpinnerReady = false;
        radioStationS.setAdapter(adapter);
        int selected = 0;
        String saved = pref("radio_station_url", "");
        for (int i = 0; i < radioVisibleStations.size(); i++) if (radioVisibleStations.get(i).url.equals(saved)) { selected = i; break; }
        if (!radioVisibleStations.isEmpty()) radioStationS.setSelection(selected, false);
        radioSpinnerReady = true;
        if (!radioVisibleStations.isEmpty()) {
            RadioStation station = radioVisibleStations.get(selected);
            radioCurrentIndex = radioStations.indexOf(station);
            if (pref("radio_station_url", "").length() == 0) {
                put("radio_station_url", station.url);
                put("radio_station_name", station.name);
            }
            refreshRadioFavoriteButton();
        }
    }

    private void showRadioStations(List<RadioStation> stations) {
        radioStations.clear();
        radioStations.addAll(stations);
        if (radioStationS == null || radioGenreS == null) return;
        java.util.Set<String> genreSet = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 0; i < stations.size(); i++) genreSet.addAll(stations.get(i).genres);
        List<String> genres = new ArrayList<String>();
        genres.add("Все жанры");
        genres.add("★ Избранное");
        genres.addAll(genreSet);
        ArrayAdapter<String> genreAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, genres);
        genreAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        radioSpinnerReady = false;
        radioGenreS.setAdapter(genreAdapter);
        radioGenreS.setSelection(0, false);
        radioSpinnerReady = true;
        showRadioGenre(0);
        String selected = pref("radio_station_url", "");
        for (int i = 0; i < stations.size(); i++) if (stations.get(i).url.equals(selected)) {
            radioCurrentIndex = i;
            put("radio_station_name", stations.get(i).name);
            break;
        }
        radioStatus(stations.size() + " доступных радиостанций загружено", false);
        if (radioEnabledC != null) radioEnabledC.setChecked(prefB("radio_enabled", false));
        refreshRadioFavoriteButton();
    }

    private void syncRadioSpinnerSelection() {
        if (radioStationS == null) return;
        for (int i = 0; i < radioVisibleStations.size(); i++) {
            if (radioStations.indexOf(radioVisibleStations.get(i)) == radioCurrentIndex) {
                boolean ready = radioSpinnerReady;
                radioSpinnerReady = false;
                radioStationS.setSelection(i, false);
                radioSpinnerReady = ready;
                return;
            }
        }
    }

    private void radioStatus(final String message, final boolean error) {
        if (radioStatusT == null) return;
        runOnUiThread(new Runnable() { public void run() {
            if (radioStatusT != null) {
                radioStatusT.setText(message);
                radioStatusT.setTextColor(error ? 0xffff8a80 : 0xff9eafc2);
            }
        }});
    }

    private void startRadio(final String streamUrl) {
        if (streamUrl == null || streamUrl.length() == 0 || !radioRequested) return;
        stopMusic();
        stopRadio();
        try {
            final MediaPlayer player = new MediaPlayer();
            radioPlayer = player;
            player.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer mp) {
                    if (radioPlayer != player || !radioRequested || isFinishing()) { try { player.release(); } catch (Throwable ignored) { } return; }
                    ui.removeCallbacks(radioConnectTimeout);
                    try {
                        player.setVolume(muted ? 0f : 1f, muted ? 0f : 1f);
                        player.start();
                        updateRadioIcon(); updatePlaybackBar();
                        radioStatus("Играет: " + pref("radio_station_name", "радио"), false);
                    } catch (Throwable error) { radioStatus("Не удалось запустить поток", true); }
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    advanceRadioStation(player, "Ошибка потока");
                    return true;
                }
            });
            player.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                public boolean onInfo(MediaPlayer mp, int what, int extra) {
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        if (radioBufferingTimeout != null) ui.removeCallbacks(radioBufferingTimeout);
                        radioBufferingTimeout = new Runnable() {
                            public void run() {
                                if (radioPlayer == player && radioRequested) advanceRadioStation(player, "Тайм-аут буферизации");
                            }
                        };
                        ui.postDelayed(radioBufferingTimeout, 15000L);
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                        if (radioBufferingTimeout != null) ui.removeCallbacks(radioBufferingTimeout);
                        radioBufferingTimeout = null;
                    }
                    return false;
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer mp) {
                    if (radioPlayer == player && radioRequested) advanceRadioStation(player, "Поток завершён");
                }
            });
            player.setDataSource(streamUrl);
            player.prepareAsync();
            ui.removeCallbacks(radioConnectTimeout);
            ui.postDelayed(radioConnectTimeout, 15000L);
            updateRadioIcon();
            radioStatus("Подключение к " + pref("radio_station_name", "радио") + "…", false);
        } catch (Throwable error) {
            stopRadio();
            updateRadioIcon();
            radioStatus("Не удалось подключиться. Пробуем следующую…", true);
            ui.post(new Runnable() { public void run() { advanceRadioStation(null, "Ошибка запуска"); }});
        }
    }

    private void advanceRadioStation(MediaPlayer failedPlayer, String reason) {
        if (!radioRequested) return;
        if (failedPlayer != null && radioPlayer != failedPlayer) return;
        ui.removeCallbacks(radioConnectTimeout);
        stopRadio();
        if (radioStations.isEmpty()) {
            updateRadioIcon();
            radioStatus(reason + ". Список станций пуст.", true);
            return;
        }
        // Станция, завершившаяся ошибкой, исключается из текущего рабочего списка.
        // Избранное хранится отдельно по stationuuid и не теряется.
        if (radioCurrentIndex >= 0 && radioCurrentIndex < radioStations.size()) {
            radioStations.remove(radioCurrentIndex);
        }
        if (radioStations.isEmpty()) {
            radioCurrentIndex = -1;
            updateRadioIcon();
            radioStatus("Доступных станций больше нет. Обновите плейлист позже.", true);
            return;
        }
        if (radioCurrentIndex >= radioStations.size()) radioCurrentIndex = 0;
        RadioStation next = radioStations.get(radioCurrentIndex);
        put("radio_station_url", next.url);
        put("radio_station_name", next.name);
        syncRadioSpinnerSelection();
        updateRadioIcon();
        radioStatus(reason + ". Переключение на " + next.name, true);
        startRadio(next.url);
    }

    private void stopRadio() {
        ui.removeCallbacks(radioConnectTimeout);
        if (radioBufferingTimeout != null) ui.removeCallbacks(radioBufferingTimeout);
        radioBufferingTimeout = null;
        MediaPlayer old = radioPlayer;
        radioPlayer = null;
        if (old != null) {
            try { old.setOnPreparedListener(null); old.setOnErrorListener(null); old.setOnCompletionListener(null); } catch (Throwable ignored) { }
            try { old.stop(); } catch (Throwable ignored) { }
            try { old.release(); } catch (Throwable ignored) { }
        }
    }

    private void toggleRadio() {
        boolean enabled = !radioRequested;
        if (radioEnabledC != null) {
            radioEnabledC.setChecked(enabled);
        } else {
            applyRadioEnabled(enabled);
        }
    }

    private void applyRadioEnabled(boolean enabled) {
        if (!supportsModernHttps()) enabled = false;
        radioRequested = enabled;
        put("radio_enabled", enabled);
        if (enabled) {
            String url = pref("radio_station_url", "");
            if (url.length() > 0) startRadio(url);
            else { updateRadioIcon(); radioStatus("Выберите радиостанцию в настройках", true); }
        } else {
            stopRadio();
            updateRadioIcon();
            radioStatus("Радио выключено", false);
        }
    }

    private void updateRadioIcon() {
        if (radioIcon == null) return;
        boolean isPlaying = false;
        try { isPlaying = radioPlayer != null && radioPlayer.isPlaying(); } catch (Throwable ignored) { }
        radioIcon.setPlaying(!muted);
        radioIcon.setVisibility(panelOpen || (!isPlaying && !isMusicPlaying()) ? View.GONE : View.VISIBLE);
        updatePlaybackBar();
    }

    private class RadioIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active = false;
        RadioIconView(Context context) { super(context); setClickable(true); setFocusable(true); }
        void setPlaying(boolean playingNow) { active = playingNow; invalidate(); }
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            paint.setColor(0x8cffffff); paint.setStrokeWidth(dp(2)); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStyle(Paint.Style.FILL);
            Path speaker = new Path();
            speaker.moveTo(cx - dp(12), cy - dp(5)); speaker.lineTo(cx - dp(6), cy - dp(5));
            speaker.lineTo(cx + dp(1), cy - dp(11)); speaker.lineTo(cx + dp(1), cy + dp(11));
            speaker.lineTo(cx - dp(6), cy + dp(5)); speaker.lineTo(cx - dp(12), cy + dp(5)); speaker.close();
            canvas.drawPath(speaker, paint);
            paint.setStyle(Paint.Style.STROKE);
            if (active) {
                // Android 4.x supports drawArc(RectF, ...), but not the float-coordinate overload.
                canvas.drawArc(new RectF(cx - dp(10), cy - dp(9), cx + dp(12), cy + dp(9)),
                        -55, 110, false, paint);
                canvas.drawArc(new RectF(cx - dp(13), cy - dp(13), cx + dp(17), cy + dp(13)),
                        -55, 110, false, paint);
            } else {
                canvas.drawLine(cx + dp(5), cy - dp(10), cx + dp(15), cy + dp(10), paint);
                canvas.drawLine(cx + dp(15), cy - dp(10), cx + dp(5), cy + dp(10), paint);
            }
        }
    }

    private void confirmResetSettings() {
        new AlertDialog.Builder(this)
                .setTitle("Сброс настроек")
                .setMessage("Будут удалены настройки, выбранные папки и ссылки. Фотографии на устройстве не удаляются. Продолжить?")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface dialog, int which) { resetSettings(); }
                }).show();
    }

    private void resetSettings() {
        String oldTree = pref("tree_uri", "");
        if (oldTree.startsWith("content://") && android.os.Build.VERSION.SDK_INT >= 19) {
            try {
                getContentResolver().getClass().getMethod("releasePersistableUriPermission", Uri.class, int.class)
                        .invoke(getContentResolver(), Uri.parse(oldTree), Integer.valueOf(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            } catch (Throwable ignored) { }
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().commit();
        deleteRemoteCache();
        deleteThumbnailCache();
        thumbnailCache.evictAll();
        galleryIndices.clear();
        ui.removeCallbacks(nextRun);
        playing = false;
        radioRequested = false;
        stopRadio(); stopMusic();
        updateRadioIcon();
        reqToken++;
        displayToken++;
        scanToken++;
        localPhotos.clear();
        linkPhotos.clear();
        photos.clear();
        links.clear();
        order.clear();
        cursor = 0;
        releaseLayer(imgA);
        releaseLayer(imgB);
        // Сохраняем валидный активный слой: следующий кадр может быть показан
        // сразу после сброса, поэтому cur не должен становиться null.
        cur = imgA;
        imgA.setAlpha(1f);
        imgB.setAlpha(1f);
        imgA.setVisibility(View.INVISIBLE);
        imgB.setVisibility(View.INVISIBLE);
        folderE.setText("");
        excludeE.setText("");
        intervalE.setText("6");
        cityE.setText("");
        if (linkE != null) linkE.setText("");
        shuffleC.setChecked(true);
        fadeC.setChecked(true);
        slideC.setChecked(false);
        kenC.setChecked(true);
        darkC.setChecked(false);
        if (zoomC != null) zoomC.setChecked(false);
        if (verticalC != null) verticalC.setChecked(false);
        if (fillS != null) fillS.setSelection(0, false);
        if (scheduleC != null) scheduleC.setChecked(false);
        if (autoStartC != null) autoStartC.setChecked(false);
        if (radioEnabledC != null) radioEnabledC.setChecked(false);
        if (musicFolderE != null) musicFolderE.setText("");
        if (alarmSourceS != null) alarmSourceS.setSelection(1, false);
        else if (!supportsModernHttps()) put("alarm_source", "music");
        if (protectC != null) protectC.setChecked(false);
        updateScheduleLabels();
        scheduleIsActive = true;
        lastScheduleMinute = -1;
        scaleS.setSelection(0, false);
        applyScale();
        phStatus("Настройки сброшены. Фотографии на устройстве не затронуты.", false);
        renderLinks();
        setPanelVisible(true);
    }

    private LinearLayout.LayoutParams vp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        return lp;
    }


    // Режимы хранения настроек. Значение 2 оставлено как legacy ID старого Blur,
    // чтобы корректно мигрировать настройки пользователей после обновления.
    private static final int FILL_OFF = 0;
    private static final int FILL_AMBILIGHT = 1;
    private static final int FILL_LEGACY_BLUR = 2;
    private static final int FILL_SOFT_BLUR = 4;
    private static final int FILL_LEGACY_FULL_BLUR = 5;

    private boolean supportsAmbiLight() {
        return android.os.Build.VERSION.SDK_INT >= 21;
    }

    private boolean supportsModernHttps() { return android.os.Build.VERSION.SDK_INT >= 19; }

    private String[] fillModeLabels() {
        return new String[]{"Выключено", "AmbiLight — цветовая подсветка",
                "Soft Blur — мягкое размытие"};
    }

    private int fillModeForSelection(int position) {
        if (!supportsAmbiLight()) return FILL_OFF;
        if (position == 1) return FILL_AMBILIGHT;
        if (position == 2) return FILL_SOFT_BLUR;
        return FILL_OFF;
    }

    private int normalizeFillMode(int mode) {
        // Старый режим 2 был размытым увеличенным фото: переносим его в Soft Blur.
        if (mode == FILL_LEGACY_BLUR || mode == FILL_LEGACY_FULL_BLUR) mode = FILL_SOFT_BLUR;
        if (!supportsAmbiLight()) return FILL_OFF;
        if (mode != FILL_OFF && mode != FILL_AMBILIGHT && mode != FILL_SOFT_BLUR) return FILL_OFF;
        return mode;
    }

    private int fillSelectionForMode(int mode) {
        mode = normalizeFillMode(mode);
        if (!supportsAmbiLight()) return 0;
        if (mode == FILL_AMBILIGHT) return 1;
        if (mode == FILL_SOFT_BLUR) return 2;
        return 0;
    }

    // Современный AmbiLight сохраняет прежний алгоритм; новые режимы рисуют
    // фон непосредственно из исходного Bitmap без уменьшенной копии фотографии.
    // Два независимых слоя позволяют менять фон кроссфейдом, не затрагивая фото.
    private void updateFillBackground(Bitmap source) {
        String scaleValue = pref("scale", "cover");
        int mode = normalizeFillMode(prefI("fill_mode", 0));
        boolean enabled = mode != 0 && scaleValue.equals("contain");
        Runtime runtime = Runtime.getRuntime();
        int memoryClass = -1;
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am != null) memoryClass = am.getMemoryClass();
        } catch (Throwable ignored) { }
        android.util.Log.i("PF_FILL_DIAG", "START sdk=" + android.os.Build.VERSION.SDK_INT
                + " mode=" + mode + " scale=" + scaleValue + " enabled=" + enabled
                + " hostLayerType=" + (imageHost == null ? -1 : imageHost.getLayerType())
                + " screen=" + screenW + "x" + screenH + " memoryClassMB=" + memoryClass
                + " heapUsedMB=" + ((runtime.totalMemory() - runtime.freeMemory()) / 1048576L)
                + " heapTotalMB=" + (runtime.totalMemory() / 1048576L)
                + " heapMaxMB=" + (runtime.maxMemory() / 1048576L)
                + " source=" + (source == null ? "null" : (source.isRecycled() ? "recycled" : source.getWidth() + "x" + source.getHeight())));
        if (fillImage == null || fillImageNext == null || source == null || source.isRecycled()) {
            android.util.Log.w("PF_FILL_DIAG", "ABORT missing view or invalid source"
                    + " fillImage=" + (fillImage != null) + " fillImageNext=" + (fillImageNext != null));
            return;
        }
        if (imgA != null) imgA.setBackgroundColor(enabled ? Color.TRANSPARENT : Color.BLACK);
        if (imgB != null) imgB.setBackgroundColor(enabled ? Color.TRANSPARENT : Color.BLACK);
        if (!enabled) {
            android.util.Log.w("PF_FILL_DIAG", "DISABLED mode=" + mode + " scale=" + scaleValue
                    + " modeNonZero=" + (mode != 0) + " scaleContain=" + scaleValue.equals("contain"));
            if (fillAnimator != null) { Animator previous = fillAnimator; fillAnimator = null; previous.cancel(); }
            clearFillLayer(fillImage); clearFillLayer(fillImageNext);
            fillImage.setAlpha(0f); fillImageNext.setAlpha(0f);
            fillFront = true;
            return;
        }

        Bitmap prepared = null;
        int outW = 0;
        int outH = 0;
        try {
            if (mode == FILL_AMBILIGHT) {
                // AmbiLight: прежний алгоритм без изменений, только для API 21+.
                float downScale = Math.min(1f, 480f / Math.max(screenW, screenH));
                outW = Math.max(160, Math.round(screenW * downScale));
                outH = Math.max(160, Math.round(screenH * downScale));
                android.util.Log.i("PF_FILL_DIAG", "PREPARE AmbiLight output=" + outW + "x" + outH);
                prepared = createAmbilightBitmap(source, outW, outH);
            } else {
                // Новые режимы рисуют тот же исходный Bitmap прямо на Canvas.
                // Ни уменьшенная копия фото, ни полноэкранный Bitmap не создаются.
                // Программная View сама выполняет отрисовку в onDraw(Canvas).

            }
        } catch (Throwable t) {
            if (prepared != null && !prepared.isRecycled()) prepared.recycle();
            if (fillImage != null) { clearFillLayer(fillImage); fillImage.setAlpha(0f); }
            if (fillImageNext != null) { clearFillLayer(fillImageNext); fillImageNext.setAlpha(0f); }
            if (imgA != null) imgA.setBackgroundColor(Color.BLACK);
            if (imgB != null) imgB.setBackgroundColor(Color.BLACK);
            android.util.Log.e("PhotoFrame", "Fill background generation failed", t);
            android.util.Log.e("PF_FILL_DIAG", "GENERATION_FAILED mode=" + mode + " output=" + outW + "x" + outH, t);
            return;
        }

        if (prepared != null) {
            android.util.Log.i("PF_FILL_DIAG", "AMBI_LIGHT_BITMAP_READY size=" + prepared.getWidth() + "x" + prepared.getHeight()
                    + " bytes=" + prepared.getByteCount() + " config=" + prepared.getConfig());
        } else {
            android.util.Log.i("PF_FILL_DIAG", "DIRECT_CANVAS_DRAW mode=" + mode
                    + " source=" + source.getWidth() + "x" + source.getHeight());
        }
        if (fillAnimator != null) { Animator previous = fillAnimator; fillAnimator = null; previous.cancel(); }
        final FillEffectView oldLayer = fillFront ? fillImage : fillImageNext;
        final FillEffectView newLayer = fillFront ? fillImageNext : fillImage;
        if (fillFront) {
            if (fillBitmapNext != null && !fillBitmapNext.isRecycled()) fillBitmapNext.recycle();
            fillBitmapNext = prepared;
        } else {
            if (fillBitmap != null && !fillBitmap.isRecycled()) fillBitmap.recycle();
            fillBitmap = prepared;
        }
        if (prepared != null) newLayer.setBitmap(prepared);
        else newLayer.setEffect(source, mode);
        newLayer.setBackgroundColor(Color.TRANSPARENT);
        newLayer.setAlpha(0f);
        newLayer.setVisibility(View.VISIBLE);
        oldLayer.setVisibility(View.VISIBLE);
        android.util.Log.i("PF_FILL_DIAG", "LAYER_ASSIGNED new=" + viewDiag(newLayer)
                + " old=" + viewDiag(oldLayer) + " fillFront=" + fillFront);
        // Alpha-анимация View доступна уже с Android 3.0 (API 11).
        // Ранее на Android <4.4 этот переход принудительно отключался,
        // из-за чего фон появлялся рывком. imageHost и его содержимое на
        // старых версиях уже используют программную композицию.
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(newLayer, "alpha", 0f, 1f);
        ObjectAnimator fadeOut = ObjectAnimator.ofFloat(oldLayer, "alpha", oldLayer.getAlpha(), 0f);
        android.animation.AnimatorSet set = new android.animation.AnimatorSet();
        set.playTogether(fadeIn, fadeOut);
        set.setDuration(520L);
        set.addListener(new android.animation.AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                android.util.Log.i("PF_FILL_DIAG", "ANIMATION_END new=" + viewDiag(newLayer)
                        + " old=" + viewDiag(oldLayer));
                if (fillAnimator != animation) return;
                clearFillLayer(oldLayer);
                oldLayer.setAlpha(0f);
                fillFront = !fillFront;
                fillAnimator = null;
            }
            public void onAnimationCancel(Animator animation) {
                android.util.Log.w("PF_FILL_DIAG", "ANIMATION_CANCEL new=" + viewDiag(newLayer)
                        + " old=" + viewDiag(oldLayer));
            }
        });
        fillAnimator = set;
        set.start();
    }


    /**
     * Самостоятельная программная отрисовка фонового слоя.
     * На Android 4 не используем ImageView/Drawable для новых эффектов:
     * координаты, масштабирование и проходы полностью контролируются onDraw().
     * Исходный Bitmap только читается и разделяется с основным слоем фото.
     */
    private final class FillEffectView extends View {
        private Bitmap source;
        private int mode = FILL_OFF;
        private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final RectF destination = new RectF();

        FillEffectView(Context context) {
            super(context);
            imagePaint.setFilterBitmap(true);
            imagePaint.setDither(true);
            setWillNotDraw(false);
        }

        void setBitmap(Bitmap bitmap) {
            source = bitmap;
            mode = FILL_OFF;
            invalidate();
        }

        void setEffect(Bitmap bitmap, int fillMode) {
            source = bitmap;
            mode = fillMode;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Bitmap bitmap = source;
            if (bitmap == null || bitmap.isRecycled()) return;
            int width = getWidth();
            int height = getHeight();
            if (width <= 0 || height <= 0) return;

            if (mode == FILL_OFF) {
                destination.set(0f, 0f, width, height);
                imagePaint.setAlpha(255);
                canvas.drawBitmap(bitmap, null, destination, imagePaint);
                return;
            }

            float scale = Math.max((float) width / bitmap.getWidth(),
                    (float) height / bitmap.getHeight());
            float spread = mode == FILL_SOFT_BLUR ? 1.035f : 1f;
            float drawW = bitmap.getWidth() * scale * spread;
            float drawH = bitmap.getHeight() * scale * spread;
            float left = (width - drawW) * 0.5f;
            float top = (height - drawH) * 0.5f;

            int save = canvas.save();
            canvas.clipRect(0, 0, width, height);
            if (mode == FILL_SOFT_BLUR) {
                // Мягкое размытие имитируется несколькими слегка смещёнными
                // копиями. Основной непрозрачный проход гарантирует отсутствие
                // просвечивания чёрной подложки на старых GPU.
                float d = Math.max(2f, Math.min(width, height) * 0.0045f);
                drawPass(canvas, bitmap, left, top, drawW, drawH, 255);
                drawPass(canvas, bitmap, left - d, top, drawW, drawH, 42);
                drawPass(canvas, bitmap, left + d, top, drawW, drawH, 42);
                drawPass(canvas, bitmap, left, top - d, drawW, drawH, 42);
                drawPass(canvas, bitmap, left, top + d, drawW, drawH, 42);
                canvas.drawColor(Color.argb(102, 0, 0, 0));
            }
            canvas.restoreToCount(save);
        }

        private void drawPass(Canvas canvas, Bitmap bitmap, float left, float top,
                float width, float height, int alpha) {
            destination.set(left, top, left + width, top + height);
            imagePaint.setAlpha(alpha);
            canvas.drawBitmap(bitmap, null, destination, imagePaint);
        }

    }

    /**
     * Ambilight: строим полноэкранную цветовую карту из фотографии.
     * Сначала продолжаем цвета за границы вписанного кадра (каждая точка
     * снаружи получает цвет ближайшего пикселя края), затем размываем эту
     * карту несколькими проходами. В результате получается непрерывное
     * свечение по всему экрану без диагональных границ/ромбов и чёрных зон.
     * Само фото располагается отдельным верхним слоем.
     */
    private Bitmap createAmbilightBitmap(Bitmap source, int outW, int outH) {
        Bitmap result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        // Не читаем в int[] исходное фото целиком: на Android 4 это могло
        // занимать десятки мегабайт и приводить к OutOfMemoryError.
        int maxSource = 320;
        float sampleScale = Math.min(1f, (float) maxSource / Math.max(source.getWidth(), source.getHeight()));
        Bitmap sampled = source;
        if (sampleScale < 1f) {
            int sampleW = Math.max(1, Math.round(source.getWidth() * sampleScale));
            int sampleH = Math.max(1, Math.round(source.getHeight() * sampleScale));
            sampled = Bitmap.createScaledBitmap(source, sampleW, sampleH, true);
        }
        int sw = sampled.getWidth(), sh = sampled.getHeight();
        int[] src = new int[sw * sh];
        sampled.getPixels(src, 0, sw, 0, 0, sw, sh);
        if (sampled != source && !sampled.isRecycled()) sampled.recycle();
        int[] pixels = new int[outW * outH];

        // Точная область FIT_CENTER в координатах полноэкранного холста.
        float scale = Math.min((float) outW / sw, (float) outH / sh);
        float drawW = sw * scale;
        float drawH = sh * scale;
        float offsetX = (outW - drawW) * 0.5f;
        float offsetY = (outH - drawH) * 0.5f;

        // Экстраполяция крайних цветов на всю площадь экрана. Это не копия
        // фото: наружу продолжаются только цвета его ближайших граничных пикселей.
        for (int y = 0; y < outH; y++) {
            float sourceY = (y + 0.5f - offsetY) / scale - 0.5f;
            int sy = Math.max(0, Math.min(sh - 1, Math.round(sourceY)));
            int row = y * outW;
            for (int x = 0; x < outW; x++) {
                float sourceX = (x + 0.5f - offsetX) / scale - 0.5f;
                int sx = Math.max(0, Math.min(sw - 1, Math.round(sourceX)));
                int c = src[sy * sw + sx];
                // Слегка поднимаем яркость: подсветка должна выглядеть как свет,
                // а не как тёмная растянутая текстура.
                int r = Math.min(255, (int)(Color.red(c) * 1.12f));
                int g = Math.min(255, (int)(Color.green(c) * 1.12f));
                int b = Math.min(255, (int)(Color.blue(c) * 1.12f));
                pixels[row + x] = Color.rgb(r, g, b);
            }
        }

        // Большое мягкое рассеивание. Несколько коротких separable box-blur
        // проходов дают широкий близкий к Gaussian ореол без ромбов и швов.
        int radius = Math.max(8, Math.min(22, Math.round(Math.max(outW, outH) * 0.035f)));
        int[] temp = new int[pixels.length];
        for (int pass = 0; pass < 3; pass++) {
            ambilightBlurHorizontal(pixels, temp, outW, outH, radius);
            ambilightBlurVertical(temp, pixels, outW, outH, radius);
        }

        // Мягкая виньетка только у самых дальних краёв не даёт свечению
        // выглядеть плоской заливкой, но никогда не доводит фон до чёрного.
        for (int y = 0; y < outH; y++) {
            float ny = Math.min(y + 0.5f, outH - y - 0.5f) / Math.max(1f, outH * 0.5f);
            for (int x = 0; x < outW; x++) {
                float nx = Math.min(x + 0.5f, outW - x - 0.5f) / Math.max(1f, outW * 0.5f);
                float edge = Math.min(nx, ny);
                float gain = 0.72f + 0.28f * Math.min(1f, edge * 2.4f);
                int i = y * outW + x;
                int c = pixels[i];
                pixels[i] = Color.rgb((int)(Color.red(c) * gain),
                        (int)(Color.green(c) * gain), (int)(Color.blue(c) * gain));
            }
        }
        result.setPixels(pixels, 0, outW, 0, 0, outW, outH);
        return result;
    }

    private void ambilightBlurHorizontal(int[] input, int[] output, int width, int height, int radius) {
        int diameter = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            int base = y * width;
            long sr = 0, sg = 0, sb = 0;
            for (int k = -radius; k <= radius; k++) {
                int c = input[base + Math.max(0, Math.min(width - 1, k))];
                sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c);
            }
            for (int x = 0; x < width; x++) {
                output[base + x] = Color.rgb((int)(sr / diameter), (int)(sg / diameter), (int)(sb / diameter));
                int removeX = Math.max(0, x - radius);
                int addX = Math.min(width - 1, x + radius + 1);
                int remove = input[base + removeX], add = input[base + addX];
                sr += Color.red(add) - Color.red(remove);
                sg += Color.green(add) - Color.green(remove);
                sb += Color.blue(add) - Color.blue(remove);
            }
        }
    }

    private void ambilightBlurVertical(int[] input, int[] output, int width, int height, int radius) {
        int diameter = radius * 2 + 1;
        for (int x = 0; x < width; x++) {
            long sr = 0, sg = 0, sb = 0;
            for (int k = -radius; k <= radius; k++) {
                int c = input[Math.max(0, Math.min(height - 1, k)) * width + x];
                sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c);
            }
            for (int y = 0; y < height; y++) {
                output[y * width + x] = Color.rgb((int)(sr / diameter), (int)(sg / diameter), (int)(sb / diameter));
                int removeY = Math.max(0, y - radius);
                int addY = Math.min(height - 1, y + radius + 1);
                int remove = input[removeY * width + x], add = input[addY * width + x];
                sr += Color.red(add) - Color.red(remove);
                sg += Color.green(add) - Color.green(remove);
                sb += Color.blue(add) - Color.blue(remove);
            }
        }
    }

    private String viewDiag(View view) {
        if (view == null) return "null";
        return "visibility=" + view.getVisibility() + ",alpha=" + view.getAlpha()
                + ",size=" + view.getWidth() + "x" + view.getHeight()
                + ",layerType=" + view.getLayerType();
    }

    private void clearFillLayer(FillEffectView layer) {
        if (layer == null) return;
        layer.setBitmap(null);
        layer.setEffect(null, FILL_OFF);
        if (layer == fillImage && fillBitmap != null) {
            if (!fillBitmap.isRecycled()) fillBitmap.recycle();
            fillBitmap = null;
        } else if (layer == fillImageNext && fillBitmapNext != null) {
            if (!fillBitmapNext.isRecycled()) fillBitmapNext.recycle();
            fillBitmapNext = null;
        }
    }

    private void setPanelVisible(boolean show) {
        panelOpen = show;
        if (panel != null) panel.setVisibility(show ? View.VISIBLE : View.GONE);
        if (gearBtn != null) {
            // На Android 4 у телевизоров часто ширина панели равна ширине экрана.
            // Поэтому шестерёнка не должна оставаться под панелью: показываем её
            // только после закрытия настроек и поднимаем над всеми фото-слоями.
            gearBtn.setVisibility(show ? View.GONE : View.VISIBLE);
            if (!show) gearBtn.bringToFront();
        }
        if (radioIcon != null) {
            boolean audioActive = isRadioPlaying() || isMusicPlaying();
            radioIcon.setVisibility(show || !audioActive ? View.GONE : View.VISIBLE);
            if (!show && audioActive) radioIcon.bringToFront();
        }
        updatePlaybackBar();
        if (playbackBar != null && !show && playbackBar.getVisibility() == View.VISIBLE) playbackBar.bringToFront();
    }

    /* ---------- масштабирование ---------- */

    private void setScaleSelection() {
        try {
            String s = pref("scale", "cover");
            scaleS.setSelection(s.equals("contain") ? 1 : (s.equals("stretch") ? 2 : 0), false);
        } catch (Throwable t) { }
    }

    private void applyScale() {
        try {
            String s = pref("scale", "cover");
            ImageView.ScaleType st = s.equals("stretch")
                    ? ImageView.ScaleType.FIT_XY
                    : (s.equals("contain") ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            imgA.setScaleType(st);
            imgB.setScaleType(st);
            boolean fillEnabled = supportsAmbiLight() && normalizeFillMode(prefI("fill_mode", 0)) != FILL_OFF && s.equals("contain");
            int layerBg = fillEnabled ? Color.TRANSPARENT : Color.BLACK;
            imgA.setBackgroundColor(layerBg);
            imgB.setBackgroundColor(layerBg);
            if (!fillEnabled && fillImage != null) {
                if (fillAnimator != null) { Animator previous = fillAnimator; fillAnimator = null; previous.cancel(); }
                clearFillLayer(fillImage); clearFillLayer(fillImageNext);
                fillImage.setAlpha(0f); fillImageNext.setAlpha(0f);
                fillFront = true;
            }
        } catch (Throwable t) { }
    }

    /* ---------- подмена путей: /sdcard и /storage/emulated/0 — один и тот же носитель ---------- */

    private static String translateStorage(String p) {
        if (p.startsWith("/storage/emulated/0")) return "/sdcard" + p.substring("/storage/emulated/0".length());
        if (p.startsWith("/sdcard")) return "/storage/emulated/0" + p.substring("/sdcard".length());
        if (p.startsWith("/mnt/sdcard")) return "/storage/emulated/0" + p.substring("/mnt/sdcard".length());
        return null;
    }

    private File resolveDir(String path) {
        File f = new File(path);
        try {
            if (f.isDirectory() && f.listFiles() != null) return f;
            String alt = translateStorage(path);
            if (alt != null) {
                File f2 = new File(alt);
                if (f2.isDirectory() && f2.listFiles() != null) return f2;
            }
        } catch (Throwable t) { }
        return f;
    }

    /* ---------- системный выбор каталога для Android 5.0+ ---------- */

    private void openTreePicker() {
        try {
            Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT_TREE");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_TREE);
        } catch (Throwable t) {
            phStatus("Системный выбор папки недоступен. Используйте ручной путь.", true);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_RADIO_EXPORT) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) writeRadioExportUri(data.getData());
            else { pendingRadioExportJson = null; radioStatus("Экспорт отменён.", false); }
            return;
        }
        if (requestCode == REQUEST_RADIO_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            readRadioPlaylist(data.getData());
            return;
        }
        if (requestCode == REQUEST_MUSIC_TREE && resultCode == RESULT_OK && data != null) { handleMusicTreeResult(data); return; }
        if (requestCode != REQUEST_TREE || resultCode != RESULT_OK || data == null) return;
        Uri tree = data.getData();
        if (tree == null) return;
        try {
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContentResolver().getClass().getMethod("takePersistableUriPermission", Uri.class, int.class)
                    .invoke(getContentResolver(), tree, Integer.valueOf(flags));
        } catch (Throwable ignored) { }
        String value = tree.toString();
        put("tree_uri", value);
        folderE.setText(value);
        savePrefs();
        scanFolder(false);
    }

    /* ---------- выбор папки (свой диалог: системного на Android 4.x нет) ---------- */

    private Dialog browseDlg;
    private TextView browseCurT;
    private ListView browseLv;
    private String browsePath = null;
    private final List<String> browsePaths = new ArrayList<String>();

    private void openFolderPicker() {
        if (browsePath == null) {
            String f = pref("folder", "");
            if (f.length() > 0) {
                File ff = resolveDir(f);
                try { if (ff.list() != null) browsePath = ff.getAbsolutePath(); } catch (Throwable t) { }
            }
            if (browsePath == null) browsePath = Environment.getExternalStorageDirectory().getAbsolutePath();
        }
        browseDlg = new Dialog(this);
        browseDlg.setTitle("Выбор папки");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xff101214);
        box.setPadding(dp(12), dp(8), dp(12), dp(12));

        browseCurT = mkText("", 13f, 0xff9e9e9e, false);
        browseCurT.setShadowLayer(0, 0, 0, 0);
        box.addView(browseCurT, vp());

        browseLv = new ListView(this);
        box.addView(browseLv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button pickB = mkBtn("Выбрать эту папку");
        box.addView(pickB, vp());
        pickB.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                folderE.setText(browsePath);
                savePrefs();
                browseDlg.dismiss();
                phStatus("Путь выбран: " + browsePath + ". Нажмите «Загрузить фото из папки».", false);
            }
        });

        browseLv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> av, View v, int pos, long id) {
                if (pos >= 0 && pos < browsePaths.size()) {
                    browsePath = browsePaths.get(pos);
                    fillBrowser();
                }
            }
        });

        browseDlg.setContentView(box);
        try {
            WindowManager.LayoutParams lp = browseDlg.getWindow().getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = (int) (screenH * 0.62f);
            browseDlg.getWindow().setAttributes(lp);
        } catch (Throwable t) { }
        browseDlg.show();
        fillBrowser();
    }

    private void fillBrowser() {
        if (browseDlg == null || !browseDlg.isShowing()) return;
        File dir = resolveDir(browsePath);
        browsePath = dir.getAbsolutePath();
        browseCurT.setText(browsePath);
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            fillBrowserModern();
            return;
        }
        List<String> names = new ArrayList<String>();
        List<String> paths = new ArrayList<String>();
        File parent = dir.getParentFile();
        if (parent != null) {
            names.add(".. (уровнем выше)");
            paths.add(parent.getAbsolutePath());
        }
        File[] fs = dir.listFiles();
        if (fs == null) {
            names.add("(папки не видны: это служебная папка Android — поднимитесь строкой выше)");
        } else {
            java.util.Arrays.sort(fs);
            for (int i = 0; i < fs.length; i++) {
                File f = fs[i];
                if (f.isDirectory()) {
                    names.add(f.getName() + "/");
                    paths.add(f.getAbsolutePath());
                }
            }
        }
        if (names.isEmpty()) names.add("(подпапок нет)");
        setBrowserList(names, paths);
    }

    /* на Android 10+ обычное листание папок запрещено — строим список папок из медиатеки */

    private void fillBrowserModern() {
        final String cur = browsePath;
        ioPool.execute(new Runnable() {
            public void run() {
                List<String> all = queryMediaStoreRelativePaths();
                String c = normalizeAbsoluteFolder(cur);
                java.util.Set<String> seen = new java.util.HashSet<String>();
                final List<String> names = new ArrayList<String>();
                final List<String> paths = new ArrayList<String>();
                if (c.length() > 0) {
                    String parent = c.substring(0, c.length() - 1);
                    int slash = parent.lastIndexOf('/');
                    parent = slash >= 0 ? parent.substring(0, slash + 1) : "";
                    names.add(".. (уровнем выше)");
                    paths.add(absoluteFolder(parent));
                }
                for (int i = 0; i < all.size(); i++) {
                    String rel = all.get(i);
                    if (c.length() > 0 && !rel.startsWith(c)) continue;
                    String rest = rel.substring(c.length());
                    int slash = rest.indexOf('/');
                    if (slash < 0) continue;
                    String child = c + rest.substring(0, slash + 1);
                    if (seen.add(child)) {
                        String name = rest.substring(0, slash);
                        if (name.length() > 0) {
                            names.add(name + "/");
                            paths.add(absoluteFolder(child));
                        }
                    }
                }
                if (names.isEmpty()) names.add("(папок с фото не найдено)");
                ui.post(new Runnable() {
                    public void run() {
                        if (browseDlg != null && browseDlg.isShowing()) setBrowserList(names, paths);
                    }
                });
            }
        });
    }

    private String normalizeAbsoluteFolder(String path) {
        if (path == null) return "";
        String translated = translateStorage(path);
        String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        String p = (translated == null ? path : translated).replace('\\', '/');
        String r = rootPath.replace('\\', '/');
        if (p.startsWith(r)) p = p.substring(r.length());
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p.length() == 0 ? "" : p + "/";
    }

    private String absoluteFolder(String relative) {
        String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (relative == null || relative.length() == 0) return rootPath;
        return rootPath + "/" + relative;
    }

    /* Возвращает относительные пути MediaStore; DATA на Android 10+ не является
       надёжным источником абсолютных путей при scoped storage. */
    private List<String> queryMediaStoreRelativePaths() {
        List<String> out = new ArrayList<String>();
        if (android.os.Build.VERSION.SDK_INT < 29) return out;
        Cursor c = null;
        try {
            c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Images.Media.RELATIVE_PATH}, null, null,
                    MediaStore.Images.Media.DATE_MODIFIED + " DESC");
            if (c != null) {
                java.util.Set<String> seen = new java.util.HashSet<String>();
                while (c.moveToNext() && out.size() < MAX_PHOTOS * 4) {
                    String path = c.getString(0);
                    if (path != null && path.length() > 0 && seen.add(path)) out.add(path);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    private void setBrowserList(final List<String> names, final List<String> paths) {
        browsePaths.clear();
        browsePaths.addAll(paths);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1, names) {
            public View getView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, cv, parent);
                t.setTextColor(Color.WHITE);
                t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f);
                t.setPadding(dp(8), dp(10), dp(8), dp(10));
                return t;
            }
        };
        browseLv.setAdapter(ad);
    }

    /* ---------- визуальная галерея миниатюр ---------- */

    private Dialog galleryDialog;
    private GridView galleryGrid;
    private Dialog previewDialog;
    private ImageView previewImage;
    private TextView previewCounter;
    private int previewIndex = -1;
    private volatile int previewToken = 0;
    private Bitmap previewBitmap;
    private final List<Integer> galleryIndices = new ArrayList<Integer>();
    private String galleryFilter = "";
    private int gallerySortMode = 0;
    private volatile int galleryDateSortToken = 0;
    private TextView galleryCount;
    // Metadata is fetched once per source; a comparator must never perform provider I/O repeatedly.
    // Сортировка прогревает кэш на IO-потоке, а UI читает его при построении индексов.
    // ConcurrentHashMap исключает гонку чтения/записи между этими потоками.
    private final Map<String, Long> photoDateCache = new ConcurrentHashMap<String, Long>();

    private void openThumbnailGallery() {
        if (photos.size() == 0) {
            phStatus("Сначала загрузите фотографии из выбранной папки.", true);
            return;
        }
        // Файл мог измениться по тому же пути между открытиями галереи.
        // Сбрасываем только RAM-кэш; дисковый кэш сверяет fingerprint исходника.
        thumbnailCache.evictAll();
        final int token = ++galleryToken;
        galleryDialog = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.setBackgroundColor(0xff0b111b);
        TextView heading = mkText("ГАЛЕРЕЯ  /  " + photos.size() + " ФОТО", 15f, 0xffeaf2fa, true);
        heading.setPadding(dp(4), dp(4), dp(4), dp(8));
        box.addView(heading, vp());

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        EditText search = mkInput();
        search.setHint("Поиск по имени файла");
        search.setHintTextColor(0xff8292a5);
        tools.addView(search, new LinearLayout.LayoutParams(0, dp(46), 1f));
        final Spinner sort = new Spinner(this);
        String[] sortNames = new String[]{"Как в списке", "Имя: А–Я", "Имя: Я–А", "Сначала новые", "Сначала старые"};
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<String>(MainActivity.this,
                android.R.layout.simple_spinner_item, sortNames);
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sort.setAdapter(sortAdapter);
        sort.setSelection(0);
        tools.addView(sort, new LinearLayout.LayoutParams(dp(132), dp(46)));
        box.addView(tools, vp());
        galleryCount = mkText("", 12f, 0xff9eafc2, false);
        galleryCount.setPadding(dp(4), dp(4), dp(4), dp(6));
        box.addView(galleryCount, vp());

        galleryGrid = new GridView(this);
        int adaptiveColumns = Math.max(2, Math.min(6,
                getResources().getDisplayMetrics().widthPixels / Math.max(1, dp(150))));
        galleryGrid.setNumColumns(adaptiveColumns);
        galleryGrid.setHorizontalSpacing(dp(6));
        galleryGrid.setVerticalSpacing(dp(6));
        galleryGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        galleryGrid.setSelector(android.R.color.transparent);
        box.addView(galleryGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Button close = mkBtn("Закрыть");
        box.addView(close, vp());
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (galleryDialog != null) galleryDialog.dismiss(); }
        });
        galleryDialog.setContentView(box);
        galleryDialog.setTitle("Галерея фотографий");
        galleryDialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface dialog) {
                if (token == galleryToken) {
                    galleryToken++;
                    galleryDateSortToken++;
                    cancelQueuedThumbnailWork();
                }
            }
        });
        galleryDialog.show();
        if (galleryDialog.getWindow() != null) {
            galleryDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            galleryDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    (int) (screenH * 0.88f));
        }
        galleryFilter = "";
        gallerySortMode = 0;
        rebuildGalleryIndices();
        final ThumbnailAdapter galleryAdapter = new ThumbnailAdapter(token);
        galleryGrid.setAdapter(galleryAdapter);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            public void onTextChanged(CharSequence value, int start, int before, int count) {
                galleryFilter = value == null ? "" : value.toString().trim().toLowerCase(java.util.Locale.US);
                rebuildGalleryIndices();
                galleryAdapter.notifyDataSetChanged();
            }
            public void afterTextChanged(Editable value) { }
        });
        sort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> parent) { }
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (gallerySortMode == position) return;
                gallerySortMode = position;
                final int sortMode = position;
                final int sortToken = ++galleryDateSortToken;
                if (sortMode == 3 || sortMode == 4) {
                    // Чтение метаданных content:// может выполнять IPC к провайдеру.
                    // Не делаем это внутри Comparator на главном потоке: заранее
                    // прогреваем кэш дат в фоновом потоке и только затем сортируем.
                    final int dialogToken = token;
                    final List<String> sources = new ArrayList<String>(photos);
                    ioPool.execute(new Runnable() {
                        public void run() {
                            for (int i = 0; i < sources.size(); i++) {
                                if (sortToken != galleryDateSortToken || dialogToken != galleryToken) return;
                                photoDateMillis(sources.get(i));
                            }
                            ui.post(new Runnable() {
                                public void run() {
                                    if (sortToken != galleryDateSortToken || dialogToken != galleryToken
                                            || galleryDialog == null || !galleryDialog.isShowing()
                                            || gallerySortMode != sortMode) return;
                                    rebuildGalleryIndices();
                                    galleryAdapter.notifyDataSetChanged();
                                }
                            });
                        }
                    });
                } else {
                    rebuildGalleryIndices();
                    galleryAdapter.notifyDataSetChanged();
                }
            }
        });
        galleryGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= galleryIndices.size()) return;
                int photoIndex = galleryIndices.get(position).intValue();
                if (galleryDialog != null) galleryDialog.dismiss();
                openPhotoPreview(photoIndex);
            }
        });
    }

    private void rebuildGalleryIndices() {
        galleryIndices.clear();
        final String query = galleryFilter == null ? "" : galleryFilter;
        for (int i = 0; i < photos.size(); i++) {
            String source = photos.get(i);
            String name = source;
            int cut = Math.max(source.lastIndexOf('/'), source.lastIndexOf('\\'));
            if (cut >= 0 && cut + 1 < source.length()) name = source.substring(cut + 1);
            if (query.length() == 0 || name.toLowerCase(java.util.Locale.US).contains(query)) {
                galleryIndices.add(Integer.valueOf(i));
            }
        }
        if (gallerySortMode == 1 || gallerySortMode == 2 || gallerySortMode == 3 || gallerySortMode == 4) {
            Collections.sort(galleryIndices, new java.util.Comparator<Integer>() {
                public int compare(Integer left, Integer right) {
                    String a = photos.get(left.intValue());
                    String b = photos.get(right.intValue());
                    int ai = Math.max(a.lastIndexOf('/'), a.lastIndexOf('\\'));
                    int bi = Math.max(b.lastIndexOf('/'), b.lastIndexOf('\\'));
                    String an = ai >= 0 ? a.substring(ai + 1) : a;
                    String bn = bi >= 0 ? b.substring(bi + 1) : b;
                    if (gallerySortMode >= 3) {
                        long da = photoDateMillis(a);
                        long db = photoDateMillis(b);
                        int byDate = da < db ? -1 : (da == db ? 0 : 1);
                        if (byDate == 0) byDate = an.compareToIgnoreCase(bn);
                        return gallerySortMode == 3 ? -byDate : byDate;
                    }
                    int result = an.compareToIgnoreCase(bn);
                    if (result == 0) result = a.compareToIgnoreCase(b);
                    return gallerySortMode == 2 ? -result : result;
                }
            });
        }
        if (galleryCount != null) galleryCount.setText("Найдено: " + galleryIndices.size() + " из " + photos.size());
    }

    /** Дата съёмки из MediaStore, затем дата изменения документа/файла. */
    private long photoDateMillis(String source) {
        if (source == null) return 0L;
        Long cached = photoDateCache.get(source);
        if (cached != null) return cached.longValue();
        long result = 0L;
        if (source.startsWith("content://")) {
            Uri uri = Uri.parse(source);
            Cursor c = null;
            try {
                // DATE_TAKEN хранится в миллисекундах, DATE_MODIFIED — в секундах.
                c = getContentResolver().query(uri,
                        new String[]{MediaStore.Images.Media.DATE_TAKEN,
                                MediaStore.Images.Media.DATE_MODIFIED}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    int taken = c.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN);
                    if (taken >= 0 && !c.isNull(taken)) result = c.getLong(taken);
                    if (result <= 0L) {
                        int modified = c.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED);
                        if (modified >= 0 && !c.isNull(modified)) {
                            long seconds = c.getLong(modified);
                            if (seconds > 0L) result = seconds * 1000L;
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) try { c.close(); } catch (Throwable ignored) { }
            }
            // SAF-провайдеры не обязаны поддерживать MediaStore-поля. Запрашиваем
            // их нестандартное last_modified отдельно, чтобы ошибка одного поля
            // не обнуляла доступные метаданные всего запроса.
            if (result <= 0L) {
                c = null;
                try {
                    c = getContentResolver().query(uri, new String[]{"last_modified"}, null, null, null);
                    if (c != null && c.moveToFirst()) {
                        int modified = c.getColumnIndex("last_modified");
                        if (modified >= 0 && !c.isNull(modified)) {
                            long value = c.getLong(modified);
                            if (value > 0L) result = value < 100000000000L ? value * 1000L : value;
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (c != null) try { c.close(); } catch (Throwable ignored) { }
                }
            }
        } else {
            try { result = new File(source).lastModified(); } catch (Throwable ignored) { }
        }
        // Map.putIfAbsent is a Java 8 default method and is absent on Android 4.x.
        // Keep the cache update compatible with the legacy Dalvik runtime.
        synchronized (photoDateCache) {
            Long previous = photoDateCache.get(source);
            if (previous != null) return previous.longValue();
            photoDateCache.put(source, Long.valueOf(result));
            return result;
        }
    }

    private void openPhotoPreview(int position) {
        if (position < 0 || position >= photos.size()) return;
        previewIndex = position;
        final int token = ++previewToken;
        previewDialog = new Dialog(this);
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setPadding(dp(10), dp(8), dp(10), dp(8));
        frame.setBackgroundColor(0xff080d14);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        previewCounter = mkText("", 13f, 0xffdce8f4, true);
        top.addView(previewCounter, new LinearLayout.LayoutParams(0, dp(42), 1f));
        Button done = mkBtn("Готово");
        top.addView(done, new LinearLayout.LayoutParams(dp(104), dp(42)));
        frame.addView(top, vp());

        previewImage = new ImageView(this);
        previewImage.setBackgroundColor(Color.BLACK);
        previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(previewImage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        Button previous = mkBtn("‹  Назад");
        Button next = mkBtn("Вперёд  ›");
        controls.addView(previous, new LinearLayout.LayoutParams(0, dp(46), 1f));
        controls.addView(next, new LinearLayout.LayoutParams(0, dp(46), 1f));
        frame.addView(controls, vp());

        previewDialog.setContentView(frame);
        previewDialog.setTitle("Просмотр фотографии");
        previewDialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface dialog) {
                previewToken++;
                if (previewImage != null) previewImage.setImageDrawable(null);
                if (previewBitmap != null && !previewBitmap.isRecycled()) previewBitmap.recycle();
                previewBitmap = null;
                previewImage = null;
                previewDialog = null;
                int selected = previewIndex;
                previewIndex = -1;
                if (selected >= 0 && selected < photos.size()) {
                    if (playing && order.size() > 0) {
                        for (int i = 0; i < order.size(); i++) {
                            if (order.get(i).intValue() == selected) { cursor = (i + 1) % order.size(); break; }
                        }
                    }
                    requestShow(selected);
                }
            }
        });
        done.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (previewDialog != null) previewDialog.dismiss(); }
        });
        previous.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { movePreview(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { movePreview(1); }
        });
        final float[] downX = new float[]{0f};
        previewImage.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    downX[0] = event.getX();
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    float delta = event.getX() - downX[0];
                    if (Math.abs(delta) > dp(64)) movePreview(delta < 0f ? 1 : -1);
                    return true;
                }
                return true;
            }
        });
        previewDialog.show();
        if (previewDialog.getWindow() != null) {
            previewDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            previewDialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    (int) (screenH * 0.94f));
        }
        loadPreviewPhoto(token);
    }

    private void movePreview(int direction) {
        if (photos.size() == 0 || previewIndex < 0) return;
        previewIndex = (previewIndex + direction + photos.size()) % photos.size();
        loadPreviewPhoto(++previewToken);
    }

    private void loadPreviewPhoto(final int token) {
        if (previewIndex < 0 || previewIndex >= photos.size()) return;
        final int index = previewIndex;
        final String source = photos.get(index);
        if (previewCounter != null) previewCounter.setText("ФОТО  " + (index + 1) + " / " + photos.size());
        if (previewImage != null) previewImage.setImageDrawable(null);
        try { decodePool.execute(new Runnable() {
            public void run() {
                // При быстром перелистывании не декодируем уже неактуальные запросы из очереди.
                if (token != previewToken) return;
                Bitmap decoded = null;
                try { decoded = decode(source); } catch (Throwable ignored) { }
                final Bitmap result = decoded;
                ui.post(new Runnable() {
                    public void run() {
                        if (token != previewToken || previewDialog == null || !previewDialog.isShowing()) {
                            if (result != null && !result.isRecycled()) result.recycle();
                            return;
                        }
                        if (previewBitmap != null && !previewBitmap.isRecycled()) previewBitmap.recycle();
                        previewBitmap = result;
                        if (previewImage != null) {
                            if (result != null) previewImage.setImageBitmap(result);
                            else previewImage.setImageDrawable(null);
                        }
                        if (result == null && previewCounter != null)
                            previewCounter.setText("Не удалось открыть фото  ·  " + (index + 1) + " / " + photos.size());
                    }
                });
            }
        }); } catch (Throwable ignored) { }
    }

    private Bitmap decodeRemoteThumbnail(String source) throws Exception {
        File cached = remoteCacheFile(source);
        if (cached != null && cached.isFile() && cached.length() > 0) {
            cached.setLastModified(System.currentTimeMillis());
            Bitmap ready = decodeLocalSampled(cached.getAbsolutePath(), 320);
            if (ready != null) return ready;
            cached.delete();
        }
        byte[] data = httpGetBytes(source);
        if (cached != null) {
            writeCacheAtomically(cached, data);
            if (cached.isFile() && cached.length() > 0) {
                pruneRemoteCache(80L * 1024L * 1024L);
                Bitmap ready = decodeLocalSampled(cached.getAbsolutePath(), 320);
                if (ready != null) return ready;
                cached.delete();
            }
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 320) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(data, 0, data.length, options);
    }

    private Bitmap decodeLocalSampled(String path, int target) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return decodeLocal(path, options);
    }

    private void cancelQueuedThumbnailWork() {
        try { thumbnailPool.getQueue().clear(); } catch (Throwable ignored) { }
        thumbnailPending.clear();
    }

    private final class ThumbnailAdapter extends BaseAdapter {
        private final int token;
        ThumbnailAdapter(int token) { this.token = token; }
        public int getCount() { return galleryIndices.size(); }
        public Object getItem(int position) { return photos.get(galleryIndices.get(position).intValue()); }
        public long getItemId(int position) { return galleryIndices.get(position).intValue(); }
        public View getView(int position, View convertView, ViewGroup parent) {
            ImageView image;
            if (convertView instanceof ImageView) image = (ImageView) convertView;
            else {
                image = new ImageView(MainActivity.this);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setBackgroundDrawable(rounded(0xff172333, 0xff31465d, 8));
                image.setLayoutParams(new GridView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));
                image.setPadding(dp(2), dp(2), dp(2), dp(2));
            }
            final String source = photos.get(galleryIndices.get(position).intValue());
            image.setTag(source);
            image.setImageDrawable(null);
            Bitmap cached = thumbnailCache.get(source);
            if (cached != null && !cached.isRecycled()) image.setImageBitmap(cached);
            else {
                final ImageView target = image;
                final String pendingKey = token + ":" + source;
                if (thumbnailPending.add(pendingKey)) {
                    try { thumbnailPool.execute(new Runnable() {
                        public void run() {
                            Bitmap thumb = null;
                            try {
                                if (token == galleryToken) thumb = decodeThumbnail(source);
                            } catch (Throwable ignored) {
                            } finally {
                                thumbnailPending.remove(pendingKey);
                            }
                            if (thumb != null && token == galleryToken) thumbnailCache.put(source, thumb);
                            else if (thumb != null && !thumb.isRecycled()) thumb.recycle();
                            final Bitmap result = token == galleryToken ? thumb : null;
                            ui.post(new Runnable() {
                                public void run() {
                                    if (token != galleryToken || result == null || result.isRecycled()) return;
                                    if (source.equals(target.getTag())) target.setImageBitmap(result);
                                }
                            });
                        }
                    }); } catch (Throwable ignored) { thumbnailPending.remove(pendingKey); }
                }
            }
            return image;
        }
    }

    private Bitmap decodeThumbnail(String source) throws Exception {
        File diskCache = thumbnailDiskCacheFile(source);
        if (diskCache != null && diskCache.isFile() && diskCache.length() > 0) {
            diskCache.setLastModified(System.currentTimeMillis());
            Bitmap cached = decodeLocalSampled(diskCache.getAbsolutePath(), 320);
            if (cached != null) return cached;
            diskCache.delete();
        }

        Bitmap original;
        if (source.startsWith("content://")) {
            original = decodeContentUri(Uri.parse(source), 320);
        } else if (source.startsWith("http")) {
            original = decodeRemoteThumbnail(source);
        } else {
            original = decodeLocalSampled(source, 320);
        }
        if (original == null) return null;
        int max = 320;
        float scale = Math.min(1f, Math.min((float) max / original.getWidth(), (float) max / original.getHeight()));
        Bitmap small = original;
        if (scale < 0.999f) {
            small = Bitmap.createScaledBitmap(original,
                    Math.max(1, Math.round(original.getWidth() * scale)),
                    Math.max(1, Math.round(original.getHeight() * scale)), true);
            if (small != original && !original.isRecycled()) original.recycle();
        }
        if (diskCache != null) {
            File temp = new File(diskCache.getParentFile(), diskCache.getName() + ".tmp");
            FileOutputStream out = null;
            boolean written = false;
            try {
                out = new FileOutputStream(temp);
                written = small.compress(Bitmap.CompressFormat.JPEG, 82, out);
                out.flush();
            } catch (Throwable ignored) {
                written = false;
            } finally {
                if (out != null) try { out.close(); } catch (Throwable ignored) { }
            }
            if (written && temp.isFile() && temp.length() > 0) {
                File backup = new File(diskCache.getParentFile(), diskCache.getName() + ".bak");
                if (backup.exists()) backup.delete();
                boolean hadCache = diskCache.exists();
                boolean movedOld = !hadCache || diskCache.renameTo(backup);
                if (movedOld && temp.renameTo(diskCache)) {
                    if (backup.exists()) backup.delete();
                } else {
                    if (movedOld && hadCache && backup.exists()) backup.renameTo(diskCache);
                    temp.delete();
                }
            } else {
                temp.delete();
            }
            // Сканирование каталога и сортировка файлов кэша — дорогая операция.
            // Выполняем её периодически, а не после каждой миниатюры.
            thumbnailWritesSincePrune++;
            if (thumbnailWritesSincePrune >= 20) {
                thumbnailWritesSincePrune = 0;
                pruneThumbnailCache(64L * 1024L * 1024L);
            }
        }
        return small;
    }

    /** Cache identity changes when the underlying file/document is updated. */
    private String thumbnailCacheKey(String source) {
        String identity = source;
        if (source != null && source.startsWith("content://")) {
            Cursor cursor = null;
            try {
                cursor = getContentResolver().query(Uri.parse(source),
                        new String[]{android.provider.OpenableColumns.SIZE, "last_modified"},
                        null, null, null);
                if (cursor != null && cursor.moveToFirst()) {
                    int sizeColumn = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE);
                    int modifiedColumn = cursor.getColumnIndex("last_modified");
                    long size = sizeColumn >= 0 && !cursor.isNull(sizeColumn) ? cursor.getLong(sizeColumn) : -1L;
                    long modified = modifiedColumn >= 0 && !cursor.isNull(modifiedColumn) ? cursor.getLong(modifiedColumn) : -1L;
                    identity += "|" + size + "|" + modified;
                }
            } catch (Throwable ignored) {
            } finally {
                if (cursor != null) try { cursor.close(); } catch (Throwable ignored) { }
            }
        } else if (source != null && !source.startsWith("http")) {
            File original = new File(source);
            identity += "|" + original.lastModified() + "|" + original.length();
        }
        return identity;
    }

    private File thumbnailDiskCacheFile(String source) {
        try {
            String identity = thumbnailCacheKey(source);
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(identity.getBytes("UTF-8"));
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < hash.length; i++) name.append(String.format(java.util.Locale.US, "%02x", hash[i] & 0xff));
            File dir = new File(getCacheDir(), "thumbnails");
            if (!dir.exists() && !dir.mkdirs()) return null;
            return new File(dir, name.toString() + ".jpg");
        } catch (Throwable t) { return null; }
    }

    private void pruneThumbnailCache(long maxBytes) {
        try {
            File dir = new File(getCacheDir(), "thumbnails");
            File[] files = dir.listFiles();
            if (files == null) return;
            long total = 0;
            for (int i = 0; i < files.length; i++) if (files[i].isFile()) total += files[i].length();
            if (total <= maxBytes) return;
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                public int compare(File a, File b) {
                    return a.lastModified() < b.lastModified() ? -1 : (a.lastModified() == b.lastModified() ? 0 : 1);
                }
            });
            for (int i = 0; i < files.length && total > maxBytes; i++) {
                if (files[i].isFile()) {
                    long size = files[i].length();
                    if (files[i].delete()) total -= size;
                }
            }
        } catch (Throwable ignored) { }
    }

    /* ---------- слайдшоу ---------- */

    private boolean extOk(String name) {
        if (name == null) return false;
        String n = name.toLowerCase();
        for (int i = 0; i < EXTS.length; i++) if (n.endsWith(EXTS[i])) return true;
        return false;
    }

    private List<String> queryMediaStore(String folder) {
        return queryMediaStore(folder, new ArrayList<String>());
    }

    private List<String> queryMediaStore(String folder, final List<String> excluded) {
        return queryMediaStore(folder, excluded, scanToken);
    }

    private List<String> queryMediaStore(String folder, final List<String> excluded, final int token) {
        List<String> out = new ArrayList<String>();
        Cursor c = null;
        try {
            boolean modern = android.os.Build.VERSION.SDK_INT >= 29;
            String folderKey = modern ? normalizeAbsoluteFolder(folder) : folder;
            String selection = null;
            String[] args = null;
            String[] projection;
            if (modern) {
                projection = new String[]{MediaStore.Images.Media._ID,
                        MediaStore.Images.Media.RELATIVE_PATH,
                        MediaStore.Images.Media.DISPLAY_NAME};
                if (folderKey.length() > 0) {
                    selection = MediaStore.Images.Media.RELATIVE_PATH + " = ? OR "
                            + MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
                    args = new String[]{folderKey, folderKey + "%"};
                }
            } else {
                String q = folder;
                if (q.endsWith("/")) q = q.substring(0, q.length() - 1);
                String tr = translateStorage(q);
                if (tr != null) q = tr;
                projection = new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DATA};
                if (q.length() > 0) {
                    selection = MediaStore.Images.Media.DATA + " LIKE ?";
                    args = new String[]{q + "/%"};
                }
            }
            c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection, selection, args, MediaStore.Images.Media.DATE_MODIFIED + " DESC");
            if (c != null) {
                while (scanToken == token && c.moveToNext() && out.size() < MAX_PHOTOS) {
                    long id = c.getLong(0);
                    String path = c.getString(1);
                    String name = modern ? c.getString(2) : path;
                    String exclusionPath = modern
                            ? ((path == null ? "" : path) + (name == null ? "" : name)) : path;
                    if (id > 0 && name != null && extOk(name)
                            && !isExcludedPath(exclusionPath, modern ? folderKey : folder, excluded)) {
                        out.add(ContentUris.withAppendedId(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id).toString());
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    private void scanFolder(final boolean silent) {
        String p = folderE.getText().toString().trim();
        if (p.length() == 0) {
            if (!silent) phStatus("Укажите путь к папке, например /sdcard/DCIM/Camera", true);
            return;
        }
        // SAF URI нельзя преобразовывать в путь внешнего накопителя.
        if (!p.startsWith("content://") && p.charAt(0) != '/') {
            p = Environment.getExternalStorageDirectory().getAbsolutePath() + "/" + p;
        }
        if (!p.startsWith("content://") && p.charAt(p.length() - 1) != '/') p += "/";
        put("folder", p);
        if (!silent) phStatus("Читаю папку " + p + "...", false);
        final String base = p;
        final int thisScan = ++scanToken;
        // Новое сканирование отменяет предыдущее. scanToken дополнительно
        // запрещает публикацию старого результата, даже если SAF игнорирует interrupt.
        try { if (activeScan != null) activeScan.cancel(true); } catch (Throwable ignored) { }
        try { scanPool.getQueue().clear(); } catch (Throwable ignored) { }
        final List<String> excluded = parseExcluded(pref("exclude_dirs", ""));
        try { activeScan = scanPool.submit(new Runnable() {
            public void run() {
                List<String> found = new ArrayList<String>();
                int[] dirs = new int[1];
                boolean safAccess = true;
                if (base.startsWith("content://") && android.os.Build.VERSION.SDK_INT >= 21) {
                    safAccess = collectTree(Uri.parse(base), found, dirs, 0, excluded, thisScan);
                } else if (base.startsWith("content://")) {
                    safAccess = false;
                } else if (android.os.Build.VERSION.SDK_INT >= 29) {
                    found.addAll(queryMediaStore(base, excluded, thisScan));
                    dirs[0] = 1;
                } else {
                    collect(resolveDir(base), found, dirs, 0, base, excluded, thisScan);
                }
                final List<String> res = found;
                final int nd = dirs[0];
                final boolean hasSafAccess = safAccess;
                ui.post(new Runnable() {
                    public void run() {
                        if (thisScan != scanToken || isFinishing()) return;
                        localPhotos.clear();
                        localPhotos.addAll(res);
                        if (!hasSafAccess) {
                            phStatus("Нет доступа к выбранной папке. Носитель мог отключиться или разрешение было отозвано. Выберите папку заново.", true);
                        } else if (localPhotos.size() == 0 && !silent) {
                            phStatus("В папке фотографий не найдено. Проверьте путь.", true);
                        } else {
                            phStatus("Найдено фото в папке: " + localPhotos.size() + (nd > 1 ? " (включая подпапки: " + nd + ")" : ""), false);
                        }
                        rebuildPhotos();
                    }
                });
            }
        }); } catch (Throwable rejected) {
            if (!silent) phStatus("Не удалось запустить сканирование. Повторите попытку.", true);
        }
    }

    boolean isScanCurrent(int token) { return scanToken == token; }

    private boolean collectTree(Uri tree, List<String> out, int[] dirs, int depth,
                                List<String> excluded, int token) {
        if (android.os.Build.VERSION.SDK_INT < 21 || scanToken != token) return false;
        try {
            return new SafTreeScanner(this, token).scan(tree, out, dirs, excluded);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private List<String> parseExcluded(String raw) {
        List<String> result = new ArrayList<String>();
        if (raw == null) return result;
        String[] parts = raw.split("[,;\n\r]+");
        for (int i = 0; i < parts.length; i++) {
            String value = parts[i].trim().replace('\\', '/');
            while (value.startsWith("/")) value = value.substring(1);
            while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
            if (value.length() > 0) result.add(value.toLowerCase(java.util.Locale.US));
        }
        return result;
    }

    private boolean isExcludedPath(String path, String base, List<String> excluded) {
        if (path == null || excluded == null || excluded.size() == 0) return false;
        String normalized = path.replace('\\', '/').toLowerCase(java.util.Locale.US);
        String rootPath = base == null ? "" : base.replace('\\', '/').toLowerCase(java.util.Locale.US);
        String relative = normalized.startsWith(rootPath) ? normalized.substring(rootPath.length()) : normalized;
        while (relative.startsWith("/")) relative = relative.substring(1);
        String[] segments = relative.split("/");
        for (int i = 0; i < excluded.size(); i++) {
            String rule = excluded.get(i);
            if (relative.equals(rule) || relative.startsWith(rule + "/")) return true;
            for (int j = 0; j < segments.length; j++) {
                if (segments[j].equals(rule)) return true;
            }
        }
        return false;
    }

    private void collect(File dir, List<String> out, int[] dirs, int depth,
                         String base, List<String> excluded, int token) {
        collect(dir, out, dirs, depth, base, excluded, token,
                new java.util.HashSet<String>());
    }

    // Канонические пути не дают рекурсивно обходить один каталог через
    // символические ссылки. Дополнительный лимит каталогов защищает устройства
    // с очень большими деревьями и нестандартными файловыми системами.
    private void collect(File dir, List<String> out, int[] dirs, int depth,
                         String base, List<String> excluded, int token,
                         java.util.Set<String> visitedDirs) {
        if (scanToken != token || dir == null || depth > 32
                || out.size() >= MAX_PHOTOS || dirs[0] >= 10000) return;
        if (isExcludedPath(dir.getAbsolutePath(), base, excluded)) return;
        String canonical;
        try { canonical = dir.getCanonicalPath(); }
        catch (Throwable ignored) { canonical = dir.getAbsolutePath(); }
        if (!visitedDirs.add(canonical)) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        java.util.Arrays.sort(fs);
        for (int i = 0; i < fs.length && scanToken == token
                && out.size() < MAX_PHOTOS && dirs[0] < 10000; i++) {
            File f = fs[i];
            if (f.isDirectory()) {
                dirs[0]++;
                collect(f, out, dirs, depth + 1, base, excluded, token, visitedDirs);
            } else if (extOk(f.getName())) {
                out.add(f.getAbsolutePath());
            }
        }
    }

    private void buildOrder() {
        order.clear();
        for (int i = 0; i < photos.size(); i++) order.add(Integer.valueOf(i));
        if (prefB("shuffle", true)) Collections.shuffle(order, new Random(System.currentTimeMillis()));
        cursor = 0;
        String last = pref("last_photo", "");
        if (last.length() > 0) {
            for (int i = 0; i < order.size(); i++) {
                int photoIndex = order.get(i).intValue();
                if (last.equals(photos.get(photoIndex))) {
                    // При первом запуске/возобновлении после остановки показываем
                    // последний сохранённый кадр. Если список перестраивается во
                    // время уже работающего слайдшоу, продолжаем со следующего,
                    // чтобы не повторять только что показанную фотографию.
                    cursor = playing ? (i + 1) % Math.max(1, order.size()) : i;
                    break;
                }
            }
        }
    }

    private void clearDisplayedPhoto() {
        displayToken++;
        if (animatorA != null) animatorA.cancel();
        if (animatorB != null) animatorB.cancel();
        if (imgA != null) {
            imgA.setImageDrawable(null);
            releaseLayer(imgA);
            imgA.setAlpha(1f);
            imgA.setVisibility(View.INVISIBLE);
        }
        if (imgB != null) {
            imgB.setImageDrawable(null);
            releaseLayer(imgB);
            imgB.setAlpha(1f);
            imgB.setVisibility(View.INVISIBLE);
        }
        cur = null;
        if (imageHost != null) imageHost.setBackgroundColor(Color.BLACK);
    }

    private void rebuildPhotos() {
        // Любое изменение списка делает декодирование предыдущего набора устаревшим.
        // Открытая галерея закрывается: её позиции больше не соответствовали бы фото.
        galleryToken++;
        galleryDateSortToken++;
        if (galleryDialog != null && galleryDialog.isShowing()) galleryDialog.dismiss();
        if (previewDialog != null && previewDialog.isShowing()) {
            previewIndex = -1;
            previewDialog.dismiss();
        }
        previewToken++;
        thumbnailCache.evictAll();
        photoDateCache.clear();
        reqToken++;
        ui.removeCallbacks(nextRun);
        photos.clear();
        unreadablePhotos.clear();
        photos.addAll(localPhotos);
        photos.addAll(linkPhotos);
        buildOrder();
        if (playing) {
            if (photos.size() > 0 && isWithinSchedule()) {
                nextSlide();
            } else {
                playing = false;
                updateRadioIcon();
                if (photos.size() == 0) phStatus("Список фотографий пуст.", true);
            }
        } else {
            maybeAutoStart();
        }
    }

    private void maybeAutoStart() {
        if ((isWithinSchedule() || alarmOverrideActive || alarmLaunchPending) && !playing && photos.size() > 0) {
            alarmLaunchPending = false;
            startShow();
        }
    }

    private void startShow() {
        if (!isWithinSchedule() && !alarmOverrideActive) { applySchedule(true); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (photos.size() == 0) {
            scanFolder(false);
            return;
        }
        playing = true;
        setPanelVisible(false);
        nextSlide();
    }

    private void nextSlide() {
        ui.removeCallbacks(nextRun);
        if (!activityResumed || !playing || order.size() == 0) return;
        if (cursor >= order.size()) cursor = 0;
        int checked = 0;
        while (checked < order.size()) {
            int idx = order.get(cursor).intValue();
            cursor++;
            if (cursor >= order.size()) cursor = 0;
            checked++;
            if (!unreadablePhotos.contains(photos.get(idx))) {
                requestShow(idx);
                return;
            }
        }
        playing = false;
        updateRadioIcon();
        phStatus("Не удалось прочитать фотографии. Проверьте файлы или подключение накопителя.", true);
    }

    private void scheduleNext() {
        ui.removeCallbacks(nextRun);
        if (activityResumed && playing) {
            int seconds = Math.max(1, Math.min(3600, prefI("interval", 6)));
            ui.postDelayed(nextRun, seconds * 1000L);
        }
    }

    private void cancelPendingDecodeWork() {
        try { if (activeDecode != null) activeDecode.cancel(true); } catch (Throwable ignored) { }
        activeDecode = null;
        try { decodePool.getQueue().clear(); } catch (Throwable ignored) { }
    }

    private void requestShow(final int idx) {
        reqToken++;
        final int tok = reqToken;
        final String path = photos.get(idx);
        // Отменяем предыдущий запрос и освобождаем единственное место в очереди.
        // Уже выполняющееся чтение может завершиться позже, но токен не даст ему
        // опубликовать устаревший Bitmap.
        cancelPendingDecodeWork();
        try { activeDecode = decodePool.submit(new Runnable() {
            public void run() {
                // Не тратим время на кадры, запросы которых были заменены до начала декодирования.
                if (tok != reqToken) return;
                Bitmap b = null;
                try { b = decode(path); } catch (Throwable t) { b = null; }
                final Bitmap bm = b;
                ui.post(new Runnable() {
                    public void run() {
                        if (tok != reqToken || !activityResumed) {
                            if (bm != null && !bm.isRecycled()) bm.recycle();
                            return;
                        }
                        if (bm == null) {
                            unreadablePhotos.add(path);
                            errStreak++;
                            if (errStreak >= 5) {
                                errStreak = 0;
                                phStatus("Пропускаю недоступные фотографии.", true);
                            }
                            ui.postDelayed(nextRun, 900L);
                            return;
                        }
                        errStreak = 0;
                        showBitmap(bm, idx);
                    }
                });
            }
        }); } catch (Throwable rejected) {
            if (tok == reqToken && activityResumed) {
                phStatus("Не удалось запустить декодирование фотографии.", true);
                ui.postDelayed(nextRun, 900L);
            }
        }
    }

    private Bitmap decode(String src) throws Exception {
        try {
            return decodeNormally(src);
        } catch (OutOfMemoryError memoryError) {
            // На старых устройствах крупные фотографии могут не поместиться в память
            // даже после штатного downsampling. Освобождаем временные объекты и
            // повторяем попытку с целевым размером вдвое меньше.
            System.gc();
            try {
                int reducedTarget = Math.max(320, Math.max(screenW, screenH) / 2);
                if (src.startsWith("content://")) {
                    return decodeContentUri(Uri.parse(src), reducedTarget);
                }
                if (src.startsWith("http")) {
                    File cached = remoteCacheFile(src);
                    if (cached != null && cached.isFile() && cached.length() > 0) {
                        return decodeLocalSampled(cached.getAbsolutePath(), reducedTarget);
                    }
                    throw memoryError;
                }
                return decodeLocalSampled(src, reducedTarget);
            } catch (OutOfMemoryError retryError) {
                throw memoryError;
            } catch (Exception retryError) {
                throw memoryError;
            }
        }
    }

    private Bitmap decodeNormally(String src) throws Exception {
        if (src.startsWith("content://")) return decodeContentUri(Uri.parse(src));
        if (src.startsWith("http")) {
            File cached = remoteCacheFile(src);
            if (cached != null && cached.isFile() && cached.length() > 0) {
                cached.setLastModified(System.currentTimeMillis());
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(cached.getAbsolutePath(), bounds);
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    int sample = 1;
                    while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= Math.max(screenW, screenH)) sample *= 2;
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = sample;
                    Bitmap cachedBitmap = decodeLocal(cached.getAbsolutePath(), opts);
                    if (cachedBitmap != null) return cachedBitmap;
                }
                cached.delete();
            }
            byte[] data = httpGetBytes(src);
            if (cached != null) {
                boolean stored = writeCacheAtomically(cached, data);
                // Готовый файл публикуется атомарным переименованием после закрытия потока.
                if (stored) {
                    pruneRemoteCache(80L * 1024L * 1024L);
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(cached.getAbsolutePath(), opts);
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        int sample = 1;
                        while (Math.max(opts.outWidth, opts.outHeight) / (sample * 2) >= Math.max(screenW, screenH)) sample *= 2;
                        BitmapFactory.Options decoded = new BitmapFactory.Options();
                        decoded.inSampleSize = sample;
                        Bitmap cachedBitmap = decodeLocal(cached.getAbsolutePath(), decoded);
                        if (cachedBitmap != null) return cachedBitmap;
                    } else {
                        try { cached.delete(); } catch (Throwable ignored) { }
                    }
                }
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= Math.max(screenW, screenH)) sample *= 2;
            BitmapFactory.Options decoded = new BitmapFactory.Options();
            decoded.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, decoded);
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(src, o);
        int w = o.outWidth, h = o.outHeight;
        if (w <= 0 || h <= 0) return null;
        int target = Math.max(screenW, screenH);
        int sample = 1;
        while (Math.max(w, h) / (sample * 2) >= target) sample *= 2;
        o.inSampleSize = sample;
        return decodeLocal(src, o);
    }

    /** Записывает кэш во временный файл и публикует его только после успешного закрытия. */
    private boolean writeCacheAtomically(File destination, byte[] data) {
        if (destination == null || data == null) return false;
        File parent = destination.getParentFile();
        if (parent == null || (!parent.exists() && !parent.mkdirs())) return false;
        File temp = new File(parent, destination.getName() + ".tmp");
        FileOutputStream out = null;
        boolean written = false;
        try {
            out = new FileOutputStream(temp);
            out.write(data);
            out.flush();
            written = true;
        } catch (Throwable ignored) {
            written = false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { written = false; }
        }
        if (!written || !temp.isFile() || temp.length() != data.length) {
            try { temp.delete(); } catch (Throwable ignored) { }
            return false;
        }
        File backup = new File(parent, destination.getName() + ".bak");
        if (backup.exists()) try { backup.delete(); } catch (Throwable ignored) { }
        boolean hadDestination = destination.exists();
        if (hadDestination && !destination.renameTo(backup)) {
            try { temp.delete(); } catch (Throwable ignored) { }
            return false;
        }
        if (!temp.renameTo(destination)) {
            if (hadDestination && backup.exists()) backup.renameTo(destination);
            try { temp.delete(); } catch (Throwable ignored) { }
            return false;
        }
        if (backup.exists()) try { backup.delete(); } catch (Throwable ignored) { }
        return destination.isFile() && destination.length() == data.length;
    }

    private void deleteRemoteCache() {
        try {
            File dir = new File(getCacheDir(), "remote_photos");
            File[] files = dir.listFiles();
            if (files != null) for (int i = 0; i < files.length; i++) if (files[i].isFile()) files[i].delete();
            dir.delete();
        } catch (Throwable ignored) { }
    }

    private void deleteThumbnailCache() {
        try {
            File dir = new File(getCacheDir(), "thumbnails");
            File[] files = dir.listFiles();
            if (files != null) {
                for (int i = 0; i < files.length; i++) {
                    if (files[i].isFile()) files[i].delete();
                }
            }
            dir.delete();
        } catch (Throwable ignored) { }
    }

    private File remoteCacheFile(String source) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(source.getBytes("UTF-8"));
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < hash.length; i++) name.append(String.format(java.util.Locale.US, "%02x", hash[i] & 0xff));
            File dir = new File(getCacheDir(), "remote_photos");
            if (!dir.exists() && !dir.mkdirs()) return null;
            return new File(dir, name.toString() + ".img");
        } catch (Throwable t) { return null; }
    }

    private void pruneRemoteCache(long maxBytes) {
        try {
            File dir = new File(getCacheDir(), "remote_photos");
            File[] files = dir.listFiles();
            if (files == null) return;
            long total = 0;
            for (int i = 0; i < files.length; i++) if (files[i].isFile()) total += files[i].length();
            if (total <= maxBytes) return;
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                public int compare(File a, File b) { return a.lastModified() < b.lastModified() ? -1 : (a.lastModified() == b.lastModified() ? 0 : 1); }
            });
            for (int i = 0; i < files.length && total > maxBytes; i++) {
                if (files[i].isFile()) {
                    long size = files[i].length();
                    if (files[i].delete()) total -= size;
                }
            }
        } catch (Throwable ignored) { }
    }

    private Bitmap decodeContentUri(Uri uri) throws Exception {
        return decodeContentUri(uri, Math.max(screenW, screenH));
    }

    private Bitmap decodeContentUri(Uri uri, int targetSize) throws Exception {
        InputStream boundsStream = null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try {
            boundsStream = getContentResolver().openInputStream(uri);
            if (boundsStream == null) return null;
            BitmapFactory.decodeStream(boundsStream, null, bounds);
        } finally {
            if (boundsStream != null) try { boundsStream.close(); } catch (Throwable ignored) { }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        int target = Math.max(160, targetSize);
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        InputStream imageStream = null;
        Bitmap bitmap = null;
        try {
            imageStream = getContentResolver().openInputStream(uri);
            if (imageStream == null) return null;
            bitmap = BitmapFactory.decodeStream(imageStream, null, opts);
        } finally {
            if (imageStream != null) try { imageStream.close(); } catch (Throwable ignored) { }
        }
        if (bitmap == null) return null;
        // SAF URI может указывать на фото с EXIF-поворотом. InputStream-конструктор
        // ExifInterface доступен только на новых Android, поэтому вызываем его
        // отражением: старые Android 4.x продолжают работать без этой коррекции.
        InputStream exifStream = null;
        try {
            Class<?> cls = Class.forName("android.media.ExifInterface");
            java.lang.reflect.Constructor<?> ctor = cls.getConstructor(InputStream.class);
            exifStream = getContentResolver().openInputStream(uri);
            if (exifStream != null) {
                Object exif = ctor.newInstance(exifStream);
                int orientation = ((Integer) cls.getMethod("getAttributeInt", String.class, int.class)
                        .invoke(exif, "Orientation", Integer.valueOf(1))).intValue();
                bitmap = applyExifOrientation(bitmap, orientation);
            }
        } catch (Throwable ignored) {
        } finally {
            if (exifStream != null) try { exifStream.close(); } catch (Throwable ignored) { }
        }
        return bitmap;
    }

    private Bitmap decodeLocal(String path, BitmapFactory.Options o) throws Exception {
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = o.inSampleSize;
        Bitmap b = BitmapFactory.decodeFile(path, o2);
        if (b == null) return null;
        try {
            ExifInterface ex = new ExifInterface(path);
            int or = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            b = applyExifOrientation(b, or);
        } catch (Throwable t) { }
        return b;
    }

    private Bitmap applyExifOrientation(Bitmap bitmap, int orientation) {
        if (bitmap == null || bitmap.isRecycled() || orientation < 2 || orientation > 8) return bitmap;
        Matrix matrix = new Matrix();
        switch (orientation) {
            case 2: matrix.postScale(-1f, 1f); break;
            case 3: matrix.postRotate(180f); break;
            case 4: matrix.postScale(1f, -1f); break;
            case 5: matrix.postRotate(90f); matrix.postScale(-1f, 1f); break;
            case 6: matrix.postRotate(90f); break;
            case 7: matrix.postRotate(270f); matrix.postScale(-1f, 1f); break;
            case 8: matrix.postRotate(270f); break;
        }
        try {
            Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (rotated != bitmap) {
                bitmap.recycle();
                return rotated;
            }
        } catch (Throwable ignored) { }
        return bitmap;
    }

    private void showBitmap(final Bitmap b, int idx) {
        if (b == null || b.isRecycled()) return;
        applyScale();

        final ImageView incoming = (cur == imgA) ? imgB : imgA;
        final ImageView outgoing = cur;
        final int token = ++displayToken;

        // Сначала отменяем ВСЕ эффекты предыдущего перехода. Отмена старой
        // анимации может вызвать onAnimationEnd, поэтому каждый callback проверяет token.
        cancelLayerAnimator(incoming);
        cancelLayerAnimator(outgoing);
        incoming.clearAnimation();
        incoming.animate().cancel();
        if (outgoing != null) { outgoing.clearAnimation(); outgoing.animate().cancel(); }

        releaseLayer(incoming);
        // Не закрываем фоновый эффект чёрным прямоугольником ImageView.
        // updateFillBackground() уже выставил прозрачный фон при FIT_CENTER + fill mode.
        boolean fillBehindPhoto = supportsAmbiLight() && normalizeFillMode(prefI("fill_mode", 0)) != FILL_OFF && "contain".equals(pref("scale", "cover"));
        incoming.setBackgroundColor(fillBehindPhoto ? Color.TRANSPARENT : Color.BLACK);
        incoming.setScaleX(1f);
        incoming.setScaleY(1f);
        incoming.setTranslationX(0f);
        incoming.setTranslationY(0f);
        incoming.setImageBitmap(b);
        setLayerBitmap(incoming, b);
        updateFillBackground(b);
        incoming.setVisibility(View.VISIBLE);
        incoming.setAlpha(0f);
        // Контейнер изображений находится ниже UI, поэтому bringToFront безопасен:
        // новый кадр гарантированно рисуется над предыдущим, а не под ним.
        incoming.bringToFront();
        if (outgoing != null && outgoing != incoming) outgoing.setAlpha(1f);

        // Переключаем активный слой только после того, как новый bitmap установлен.
        cur = incoming;

        final boolean fade = prefB("fx_fade", true);
        final long fadeDuration = fade ? 550L : 0L;
        if (!fade) incoming.setAlpha(1f);

        // Скольжение и Ken Burns оставлены отдельными view-анимациями.
        // Они не управляют прозрачностью и потому не конфликтуют с кроссфейдом.
        AnimationSet motion = new AnimationSet(true);
        boolean hasMotion = false;
        if (prefB("fx_slide", false)) {
            float dx = (idx % 2 == 0) ? 0.10f : -0.10f;
            TranslateAnimation slide = new TranslateAnimation(
                    Animation.RELATIVE_TO_PARENT, dx, Animation.RELATIVE_TO_PARENT, 0f,
                    Animation.RELATIVE_TO_PARENT, 0f, Animation.RELATIVE_TO_PARENT, 0f);
            slide.setDuration(650L);
            motion.addAnimation(slide);
            hasMotion = true;
        }
        if (prefB("fx_vertical", false)) {
            float dy = (idx % 2 == 0) ? 0.08f : -0.08f;
            TranslateAnimation vertical = new TranslateAnimation(
                    Animation.RELATIVE_TO_PARENT, 0f, Animation.RELATIVE_TO_PARENT, 0f,
                    Animation.RELATIVE_TO_PARENT, dy, Animation.RELATIVE_TO_PARENT, 0f);
            vertical.setDuration(700L);
            motion.addAnimation(vertical);
            hasMotion = true;
        }
        if (prefB("fx_ken", true) || prefB("fx_zoom", false)) {
            long duration = Math.max(1000L, prefI("interval", 6) * 1000L);
            float target = prefB("fx_zoom", false) ? 1.085f : 1.055f;
            incoming.setPivotX(incoming.getWidth() / 2f);
            incoming.setPivotY(incoming.getHeight() / 2f);
            incoming.animate().scaleX(target).scaleY(target).setDuration(duration)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        if (hasMotion) {
            motion.setInterpolator(new DecelerateInterpolator());
            motion.setFillAfter(false);
            incoming.startAnimation(motion);
        }

        if (fade) {
            ObjectAnimator inAlpha = ObjectAnimator.ofFloat(incoming, "alpha", 0f, 1f);
            inAlpha.setDuration(fadeDuration);
            setLayerAnimator(incoming, inAlpha);
            inAlpha.start();
            if (outgoing != null && outgoing != incoming && outgoing.getVisibility() == View.VISIBLE) {
                final ObjectAnimator outAlpha = ObjectAnimator.ofFloat(outgoing, "alpha", 1f, 0f);
                outAlpha.setDuration(fadeDuration);
                outAlpha.addListener(new android.animation.AnimatorListenerAdapter() {
                    public void onAnimationEnd(Animator animation) {
                        if (token != displayToken || outgoing == cur) return;
                        releaseLayer(outgoing);
                        outgoing.setAlpha(1f);
                        outgoing.setVisibility(View.INVISIBLE);
                        setLayerAnimator(outgoing, null);
                    }
                });
                setLayerAnimator(outgoing, outAlpha);
                outAlpha.start();
            }
        } else {
            if (outgoing != null && outgoing != incoming) {
                releaseLayer(outgoing);
                outgoing.setAlpha(1f);
                outgoing.setVisibility(View.INVISIBLE);
            }
        }

        if (darkAnimator != null) {
            darkAnimator.cancel();
            darkAnimator = null;
        }
        darkOverlay.clearAnimation();
        darkOverlay.setAlpha(0f);
        darkOverlay.setVisibility(View.GONE);
        if (prefB("fx_dark", false)) {
            darkOverlay.setVisibility(View.VISIBLE);
            darkOverlay.setAlpha(1f);
            ObjectAnimator da = ObjectAnimator.ofFloat(darkOverlay, "alpha", 1f, 0f);
            da.setDuration(750L);
            da.addListener(new android.animation.AnimatorListenerAdapter() {
                public void onAnimationEnd(Animator animation) {
                    if (token != displayToken) return;
                    darkOverlay.setVisibility(View.GONE);
                    darkOverlay.setAlpha(0f);
                    darkAnimator = null;
                }
            });
            darkAnimator = da;
            da.start();
        }

        if (idx >= 0 && idx < photos.size()) putAsync("last_photo", photos.get(idx));
        if (playing) scheduleNext();
    }

    private void cancelLayerAnimator(ImageView layer) {
        Animator a = (layer == imgA) ? animatorA : animatorB;
        if (a != null) {
            try { a.cancel(); } catch (Throwable ignored) { }
        }
        setLayerAnimator(layer, null);
    }

    private void setLayerAnimator(ImageView layer, Animator animator) {
        if (layer == imgA) animatorA = animator;
        else if (layer == imgB) animatorB = animator;
    }

    private void setLayerBitmap(ImageView layer, Bitmap bitmap) {
        if (layer == imgA) bitmapA = bitmap;
        else if (layer == imgB) bitmapB = bitmap;
    }

    private void releaseLayer(ImageView layer) {
        if (layer == null) return;
        Bitmap old = null;
        if (layer == imgA) { old = bitmapA; bitmapA = null; }
        else if (layer == imgB) { old = bitmapB; bitmapB = null; }
        layer.clearAnimation();
        layer.setImageDrawable(null);
        if (old != null && !old.isRecycled()) {
            try { old.recycle(); } catch (Throwable ignored) { }
        }
    }

    /* ---------- полный экран ---------- */

    private boolean fullscreen = true;

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        if (fullscreen) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LOW_PROFILE | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    /* ---------- часы ---------- */

    private void startClock() {
        ui.post(new Runnable() {
            public void run() {
                Date d = new Date();
                clockT.setText(new SimpleDateFormat("HH:mm").format(d));
                dateT.setText(DAYS[d.getDay()] + ", " + d.getDate() + " " + MONTHS[d.getMonth()] + " " + (d.getYear() + 1900));
                Calendar now = Calendar.getInstance();
                int minuteKey = now.get(Calendar.DAY_OF_YEAR) * 1440 + now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
                if (minuteKey != lastScheduleMinute) {
                    lastScheduleMinute = minuteKey;
                    applySchedule(false);
                }
                ui.postDelayed(this, 1000);
            }
        });
    }

    /* ---------- погода (Open-Meteo, HTTP — работает на Android 4.0–4.3) ---------- */

    private static String weatherIcon(int code) {
        if (code == 0) return "ясно";
        if (code <= 3) return "облачно";
        if (code == 45 || code == 48) return "туман";
        if (code >= 51 && code <= 67) return "дождь";
        if (code >= 71 && code <= 77) return "снег";
        if (code >= 80 && code <= 82) return "ливень";
        if (code >= 85 && code <= 86) return "снегопад";
        if (code >= 95) return "гроза";
        return "";
    }

    private void bootWeather() {
        String city = pref("city", "");
        if (city.length() == 0) return;
        long ts = prefL("wxTs", 0);
        if (System.currentTimeMillis() - ts < 1800000L) {
            wxT.setText(pref("wxCached", ""));
        }
        ui.postDelayed(wxRun, wxT.getText().length() > 0 ? 1800000L : 3000L);
    }

    private void geocodeAndShow() {
        gStatus("Ищу «" + pref("city", "") + "»...", false);
        ioPool.execute(new Runnable() {
            public void run() { doGeocode(true); }
        });
    }

    private void refreshWeather() {
        String city = pref("city", "");
        if (city.length() == 0) return;
        ioPool.execute(new Runnable() {
            public void run() { doGeocode(false); }
        });
        ui.postDelayed(wxRun, 1800000L);
    }

    private void doGeocode(boolean manual) {
        try {
            String city = pref("city", "");
            if (city.length() == 0) return;
            double lat = parseD(pref("lat", "")), lon = parseD(pref("lon", ""));
            if (lat == 0 && lon == 0 || manual) {
                String u = "http://geocoding-api.open-meteo.com/v1/search?name=" +
                        URLEncoder.encode(city, "UTF-8") + "&count=1&language=ru&format=json";
                String body = httpGet(u);
                JSONObject jo = new JSONObject(body);
                JSONArray rs = jo.optJSONArray("results");
                if (rs == null || rs.length() == 0) {
                    gStatus(manual ? "Населённый пункт «" + city + "» не найден." : "", manual);
                    return;
                }
                JSONObject r0 = rs.getJSONObject(0);
                lat = r0.getDouble("latitude");
                lon = r0.getDouble("longitude");
                final String nm = r0.optString("name", city);
                put("lat", trimNum(lat));
                put("lon", trimNum(lon));
                gStatus("Найдено: " + nm + " (" + trimNum(lat) + ", " + trimNum(lon) + ")", false);
            }
            String u2 = "http://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
                    "&current=temperature_2m,weather_code&timezone=auto";
            String body2 = httpGet(u2);
            JSONObject jo2 = new JSONObject(body2);
            JSONObject c = jo2.getJSONObject("current");
            int temp = (int) Math.round(c.getDouble("temperature_2m"));
            int code = c.optInt("weather_code", 0);
            String icon = weatherIcon(code);
            final String line = temp + "°" + (icon.length() > 0 ? ", " + icon : "") + " · " + pref("city", "");
            put("wxCached", line);
            put("wxTs", System.currentTimeMillis());
            wxT.setText(line);
        } catch (Throwable t) {
            gStatus("Погода недоступна (нет интернета?). Попробую позже.", manual);
        }
    }

    private static double parseD(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    private static String trimNum(double d) {
        String s = String.valueOf(d);
        if (s.length() > 8) s = s.substring(0, 8);
        return s;
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            r.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    /* ---------- разрешения на фото (Android 6+ — рантайм) ---------- */

    private boolean hasPerm(String p) {
        if (android.os.Build.VERSION.SDK_INT < 23) return true;
        try {
            Object r = getClass().getMethod("checkSelfPermission", String.class).invoke(this, p);
            return ((Integer) r) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return true;
        }
    }

    private void requestStorageIfNeeded() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                String[] permissions;
                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    permissions = new String[]{
                            "android.permission.READ_MEDIA_IMAGES",
                            "android.permission.READ_MEDIA_AUDIO",
                            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
                    if (hasPerm(permissions[0]) && hasPerm(permissions[1])) {
                        onDataReady();
                        return;
                    }
                } else if (android.os.Build.VERSION.SDK_INT >= 33) {
                    permissions = new String[]{
                            "android.permission.READ_MEDIA_IMAGES",
                            "android.permission.READ_MEDIA_AUDIO"};
                    if (hasPerm(permissions[0]) && hasPerm(permissions[1])) { onDataReady(); return; }
                } else {
                    permissions = new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
                    if (hasPerm(permissions[0])) { onDataReady(); return; }
                }
                try {
                    getClass().getMethod("requestPermissions", String[].class, int.class)
                            .invoke(this, permissions, Integer.valueOf(1));
                    return;
                } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
        onDataReady();
    }

    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        boolean ok = false;
        for (int i = 0; i < res.length; i++) if (res[i] == PackageManager.PERMISSION_GRANTED) ok = true;
        if (ok) {
            onDataReady();
        } else {
            phStatus("Нет разрешения на фото. Нажмите «Загрузить фото из папки» ещё раз — система спросит доступ, или выдайте его в Настройках приложения.", true);
        }
    }

    private void onDataReady() {
        String f = pref("folder", "");
        if (f.length() > 0) {
            folderE.setText(f);
            scanFolder(true);
        }
        if (supportsModernHttps() && links.size() > 0) fetchLinks();
    }

    /* ---------- Яндекс Диск (нативно; TLS 1.2 включается принудительно для Android 4.1–4.4) ---------- */

    private void linksFromPrefs() {
        links.clear();
        try {
            JSONArray a = new JSONArray(pref("links", "[]"));
            for (int i = 0; i < a.length(); i++) links.add(a.getString(i));
        } catch (Throwable t) { }
    }

    private void linksToPrefs() {
        JSONArray a = new JSONArray();
        for (String l : links) a.put(l);
        put("links", a.toString());
    }

    private void renderLinks() {
        if (linksT == null) return;
        if (links.size() == 0) {
            linksT.setText("Ссылок нет. Фото с Диска подгружаются автоматически.");
        } else {
            StringBuilder sb = new StringBuilder("Ссылок: " + links.size() + "\n");
            for (String l : links) sb.append("• ").append(l).append("\n");
            linksT.setText(sb.toString());
        }
    }

    private void fetchLinks() {
        if (!supportsModernHttps()) return;
        final List<String> snapshot = new ArrayList<String>(links);
        if (snapshot.isEmpty()) {
            linkPhotos.clear();
            rebuildPhotos();
            return;
        }
        linkStatus("Обновляю фото со ссылок...", false);
        ioPool.execute(new Runnable() {
            public void run() {
                List<String[]> all = new ArrayList<String[]>();
                boolean sslFail = false, netFail = false;
                for (int i = 0; i < snapshot.size(); i++) {
                    try {
                        all.addAll(linkFromCacheOrFetch(snapshot.get(i)));
                    } catch (SSLException e) {
                        sslFail = true;
                    } catch (Throwable t) {
                        netFail = true;
                    }
                }
                final List<String[]> res = all;
                final boolean sf = sslFail, nf = netFail;
                ui.post(new Runnable() {
                    public void run() {
                        linkPhotos.clear();
                        for (int i = 0; i < res.size(); i++) linkPhotos.add(res.get(i)[0]);
                        if (sf) linkStatus("Яндекс недоступен: этот Android не умеет современный HTTPS. Используйте локальную папку.", true);
                        else if (nf) linkStatus("Яндекс: список не получен (нет интернета?). Использую кэш, если есть.", true);
                        else linkStatus("Яндекс: " + res.size() + " фото из " + snapshot.size() + " ссыл(ки).", false);
                        rebuildPhotos();
                    }
                });
            }
        });
    }

    private List<String[]> linkFromCacheOrFetch(String link) throws Exception {
        String key = "lc_" + Integer.toHexString(link.hashCode());
        String tkey = "lct_" + Integer.toHexString(link.hashCode());
        long ts = prefL(tkey, 0);
        if (System.currentTimeMillis() - ts < 86400000L) {
            String cached = pref(key, "");
            if (cached.length() > 0) {
                List<String[]> out = new ArrayList<String[]>();
                JSONArray a = new JSONArray(cached);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject it = a.getJSONObject(i);
                    out.add(new String[]{it.getString("u"), it.optString("n", "")});
                }
                if (out.size() > 0) return out;
            }
        }
        List<String[]> entries = new ArrayList<String[]>();
        fetchLinkListing(link, entries);
        JSONArray a = new JSONArray();
        for (String[] e : entries) {
            JSONObject o = new JSONObject();
            o.put("u", e[0]); o.put("n", e[1]);
            a.put(o);
        }
        put(key, a.toString());
        put(tkey, System.currentTimeMillis());
        return entries;
    }

    private void fetchLinkListing(String link, List<String[]> out) throws Exception {
        String base = "https://cloud-api.yandex.net/v1/disk/public/resources?public_key=" +
                URLEncoder.encode(link, "UTF-8") + "&limit=200&preview_size=XXXL";
        List<String> queue = new ArrayList<String>();
        queue.add("");
        int dirsChecked = 0;
        while (!queue.isEmpty() && out.size() < MAX_PHOTOS && dirsChecked < 400) {
            String path = queue.remove(0);
            String u = base;
            if (path.length() > 0) u += "&path=" + URLEncoder.encode(path, "UTF-8");
            while (u != null && out.size() < MAX_PHOTOS) {
                String body = httpGet(u);
                JSONObject jo = new JSONObject(body);
                if (!jo.has("_embedded")) {
                    if ("image".equals(jo.optString("type"))) {
                        String pu = jo.optString("preview", null);
                        if (pu == null) pu = jo.optString("file", null);
                        if (pu != null) out.add(new String[]{pu, jo.optString("name", "")});
                    }
                    break;
                }
                JSONObject emb = jo.getJSONObject("_embedded");
                JSONArray items = emb.getJSONArray("items");
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.getJSONObject(i);
                    if ("dir".equals(it.optString("type"))) {
                        if (dirsChecked < 400) { queue.add(it.getString("path")); dirsChecked++; }
                    } else {
                        String pu = it.optString("preview", null);
                        if (pu == null) pu = it.optString("file", null);
                        if (pu != null) out.add(new String[]{pu, it.optString("name", "")});
                    }
                }
                String next = emb.optString("next", null);
                u = next;
            }
        }
    }

    private static byte[] httpGetBytes(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (url.startsWith("https") && c instanceof HttpsURLConnection) {
            ((HttpsURLConnection) c).setSSLSocketFactory(tlsFactory());
        }
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        InputStream in = null;
        try {
            int declared = c.getContentLength();
            final int maxBytes = 40 * 1024 * 1024;
            if (declared > maxBytes) throw new java.io.IOException("Remote image is too large");
            in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream(declared > 0 ? declared : 32768);
            byte[] buf = new byte[16384];
            int n;
            int total = 0;
            while ((n = in.read(buf)) != -1) {
                if (n == 0) continue;
                total += n;
                if (total > maxBytes) throw new java.io.IOException("Remote image exceeds 40 MB limit");
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { }
            c.disconnect();
        }
    }

    private static SSLSocketFactory tlsFactory() {
        try {
            final SSLSocketFactory df = (SSLSocketFactory) SSLSocketFactory.getDefault();
            return new SSLSocketFactory() {
                private SSLSocket fix(SSLSocket s) {
                    try { s.setEnabledProtocols(new String[]{"TLSv1.2", "TLSv1.1", "TLSv1"}); } catch (Throwable t) { }
                    return s;
                }
                public String[] getDefaultCipherSuites() { return df.getDefaultCipherSuites(); }
                public String[] getSupportedCipherSuites() { return df.getSupportedCipherSuites(); }
                public java.net.Socket createSocket(java.net.Socket s, String h, int p, boolean cl) throws java.io.IOException {
                    return fix((SSLSocket) df.createSocket(s, h, p, cl));
                }
                public java.net.Socket createSocket(String h, int p) throws java.io.IOException {
                    return fix((SSLSocket) df.createSocket(h, p));
                }
                public java.net.Socket createSocket(String h, int p, java.net.InetAddress lh, int lp) throws java.io.IOException {
                    return fix((SSLSocket) df.createSocket(h, p, lh, lp));
                }
                public java.net.Socket createSocket(java.net.InetAddress h, int p) throws java.io.IOException {
                    return fix((SSLSocket) df.createSocket(h, p));
                }
                public java.net.Socket createSocket(java.net.InetAddress h, int p, java.net.InetAddress lh, int lp) throws java.io.IOException {
                    return fix((SSLSocket) df.createSocket(h, p, lh, lp));
                }
            };
        } catch (Throwable t) {
            return (SSLSocketFactory) SSLSocketFactory.getDefault();
        }
    }

    /* ---------- статусы ---------- */

    private void linkStatus(final String s, final boolean err) {
        ui.post(new Runnable() {
            public void run() {
                linkStatus.setText(s);
                linkStatus.setTextColor(err ? 0xffef5350 : 0xff9e9e9e);
            }
        });
    }

    private void phStatus(final String s, final boolean err) {
        ui.post(new Runnable() {
            public void run() {
                phStatus.setText(s);
                phStatus.setTextColor(err ? 0xffef5350 : 0xff9e9e9e);
            }
        });
    }

    private void gStatus(final String s, final boolean err) {
        ui.post(new Runnable() {
            public void run() {
                gStatus.setText(s);
                gStatus.setTextColor(err ? 0xffef5350 : 0xff9e9e9e);
            }
        });
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }
}
/* ==END== */
