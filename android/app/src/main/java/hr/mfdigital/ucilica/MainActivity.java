package hr.mfdigital.ucilica;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Omot aplikacije: prikazuje Učilicu iz same aplikacije. Aplikacija nema dozvolu za internet i ne šalje nikakve podatke. */
public class MainActivity extends Activity {
    private static final String TAG = "Igra";
    /* domena koju Google drži rezerviranom za sadržaj iz aplikacije; na mrežu se nikad ne ide */
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/index.html";
    private static final String GOOGLE_TTS = "com.google.android.tts";

    private FrameLayout root;
    private WebView web;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile boolean destroyed = false;
    private volatile int voiceErrors = 0;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#FFFFFF"));
        setContentView(root);
        if (state != null) toSave = state.getString("kopija");
        /* sadržaj ne ide ispod kamere, a tipkovnica ne prekriva polje za upis */
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, in) -> {
                Insets c = in.getInsets(WindowInsets.Type.displayCutout()), k = in.getInsets(WindowInsets.Type.ime());
                v.setPadding(c.left, c.top, c.right, Math.max(c.bottom, k.bottom));
                return in;
            });
        }
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) WebView.setWebContentsDebuggingEnabled(true);
        startTts(true);
        createWeb();
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::handleBack);
        }
        fullscreen();
    }

    private void createWeb() {
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#FFFFFF"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        s.setSupportZoom(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_OPEN);
                } catch (Exception e) {
                    fileCb = null;
                    toast("Na uređaju nema aplikacije za datoteke. Upotrijebite „Vrati iz teksta”.");
                    return false;
                }
                return true;
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                Log.println(m.messageLevel() == ConsoleMessage.MessageLevel.ERROR ? Log.ERROR : Log.INFO, TAG, "JS " + m.message() + " @" + m.lineNumber());
                return true;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.loadUrl(START);
    }

    private class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            String scheme = u.getScheme();
            if (!"https".equals(scheme) && !"http".equals(scheme)) return null;
            if (!HOST.equals(u.getHost())) return empty(403, "Forbidden");
            String path = u.getPath() == null || u.getPath().equals("/") ? "/index.html" : u.getPath();
            if (path.contains("..")) return empty(404, "Not Found");
            try {
                InputStream in = getAssets().open("www" + path);
                String mime = mime(path);
                Map<String, String> h = new HashMap<>();
                h.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mime, mime.startsWith("text/") || mime.contains("json") ? "utf-8" : null, 200, "OK", h, in);
            } catch (IOException e) {
                return empty(404, "Not Found");
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return !HOST.equals(r.getUrl().getHost());
        }

        /* ako tabletu ponestane memorije, igra se ponovno pokrene umjesto da se aplikacija sruši */
        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            Log.e(TAG, "Prikaz se ugasio, ponovno pokretanje");
            root.removeView(v);
            v.destroy();
            if (!destroyed) createWeb();
            return true;
        }
    }

    private static WebResourceResponse empty(int code, String why) {
        return new WebResourceResponse("text/plain", "utf-8", code, why, Collections.<String, String>emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private static String mime(String p) {
        if (p.endsWith(".html")) return "text/html";
        if (p.endsWith(".js")) return "text/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg")) return "image/jpeg";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".mp3")) return "audio/mpeg";
        return "application/octet-stream";
    }

    /* ---------- glas ---------- */
    private void startTts(final boolean google) {
        TextToSpeech.OnInitListener l = status -> new Handler(Looper.getMainLooper()).post(() -> {
            if (destroyed) return;
            if (status != TextToSpeech.SUCCESS) {
                if (google) { if (tts != null) tts.shutdown(); startTts(false); }
                else Log.w(TAG, "Nema glasa na uređaju");
                return;
            }
            setupTts(google);
        });
        tts = google ? new TextToSpeech(this, l, GOOGLE_TTS) : new TextToSpeech(this, l);
    }

    private void setupTts(boolean google) {
        int r;
        try {
            r = tts.setLanguage(new Locale("hr", "HR"));
        } catch (Exception e) {
            r = TextToSpeech.LANG_NOT_SUPPORTED;
        }
        Log.i(TAG, "Hrvatski glas: " + r);
        if (r == TextToSpeech.LANG_NOT_SUPPORTED || r == TextToSpeech.LANG_MISSING_DATA) {
            askForVoice(r == TextToSpeech.LANG_MISSING_DATA);
            return;
        }
        try {
            Voice best = null;
            for (Voice v : tts.getVoices()) {
                if (!"hr".equals(v.getLocale().getLanguage()) && !"hrv".equals(v.getLocale().getLanguage())) continue;
                if (v.isNetworkConnectionRequired() || v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                if (best == null || v.getQuality() > best.getQuality()) best = v;
            }
            if (best != null) tts.setVoice(best);
        } catch (Exception e) {
            Log.w(TAG, "Popis glasova nije dostupan");
        }
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { event(id, "start"); }
            @Override public void onDone(String id) { voiceErrors = 0; event(id, "end"); }
            @Override public void onError(String id) {
                event(id, "error");
                /* jezik postoji, ali glas nije preuzet na uređaj */
                if (++voiceErrors == 3) runOnUiThread(() -> { if (!destroyed) askForVoice(true); });
            }
            @Override public void onStop(String id, boolean interrupted) { event(id, "end"); }
        });
        ttsReady = true;
    }

    /* poruka za roditelja, samo jednom */
    private void askForVoice(boolean missingData) {
        if (getPreferences(MODE_PRIVATE).getBoolean("glasPitano", false)) return;
        getPreferences(MODE_PRIVATE).edit().putBoolean("glasPitano", true).apply();
        new AlertDialog.Builder(this)
                .setTitle("Hrvatski glas")
                .setMessage("Učilica čita naglas, ali hrvatski glas na ovom uređaju još nije spreman. U postavkama odaberite Google glas i preuzmite hrvatski jezik (treba internet, samo jednom). Učilica radi i bez njega.")
                .setPositiveButton("Postavke glasa", (d, w) -> {
                    try {
                        startActivity(missingData ? new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA) : new Intent("com.android.settings.TTS_SETTINGS"));
                    } catch (Exception e) {
                        toast("Otvorite Postavke i potražite „Pretvaranje teksta u govor”.");
                    }
                })
                .setNegativeButton("Kasnije", null)
                .setOnDismissListener(d -> fullscreen())
                .show();
    }

    private void event(String id, String what) {
        if (id == null || !id.matches("\\d+")) return;
        runOnUiThread(() -> {
            if (!destroyed && web != null) web.evaluateJavascript("window.__tts&&__tts('" + id + "','" + what + "')", null);
        });
    }

    private class Bridge {
        @JavascriptInterface
        public void speak(String id, String text, float rate, float pitch) {
            runOnUiThread(() -> {
                if (!ttsReady || tts == null) { event(id, "error"); return; }
                tts.setSpeechRate(rate);
                tts.setPitch(pitch);
                if (tts.speak(text, TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS) event(id, "error");
            });
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(() -> { if (tts != null) tts.stop(); });
        }

        @JavascriptInterface
        public void saveFile(String name, String text) {
            runOnUiThread(() -> {
                toSave = text;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, name), REQ_SAVE);
                } catch (Exception e) {
                    toSave = null;
                    MainActivity.this.toast("Na uređaju nema aplikacije za datoteke. Upotrijebite „Kopiraj kao tekst”.");
                }
            });
        }

        @JavascriptInterface
        public void toast(String t) {
            runOnUiThread(() -> MainActivity.this.toast(t));
        }
    }

    private void toast(String t) {
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
    }

    /* ---------- sigurnosna kopija ---------- */
    private static final int REQ_OPEN = 1, REQ_SAVE = 2;
    private ValueCallback<Uri[]> fileCb;
    private String toSave;

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        if (toSave != null && toSave.length() < 200000) b.putString("kopija", toSave);
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        Uri u = result == RESULT_OK && data != null ? data.getData() : null;
        if (req == REQ_OPEN && fileCb != null) {
            fileCb.onReceiveValue(u == null ? null : new Uri[]{u});
            fileCb = null;
        } else if (req == REQ_SAVE) {
            String t = toSave;
            toSave = null;
            boolean ok = false;
            if (u != null && t != null) {
                try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                    o.write(t.getBytes(StandardCharsets.UTF_8));
                    ok = true;
                } catch (Exception e) {
                    Log.e(TAG, "Kopija", e);
                    toast("Spremanje nije uspjelo.");
                }
            }
            if (web != null) web.evaluateJavascript("window.__spremljeno&&__spremljeno(" + ok + ")", null);
        }
        fullscreen();
    }

    /* ---------- natrag, cijeli zaslon, pauza ---------- */
    private void handleBack() {
        if (web == null) { moveTaskToBack(true); return; }
        web.evaluateJavascript("(window.__natrag?__natrag():false)", v -> { if (!"true".equals(v)) moveTaskToBack(true); });
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    @SuppressWarnings("deprecation")
    private void fullscreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getDecorView().getWindowInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) fullscreen();
    }

    @Override
    protected void onPause() {
        if (tts != null) tts.stop();
        if (web != null) { web.evaluateJavascript("window.__pauza&&__pauza(true)", null); web.onPause(); }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); web.evaluateJavascript("window.__pauza&&__pauza(false)", null); }
        fullscreen();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (tts != null) tts.shutdown();
        if (web != null) { root.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }
}
