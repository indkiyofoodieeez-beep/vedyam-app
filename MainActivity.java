package in.vedyam.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.google.zxing.client.android.Intents;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Vedyam app shell: opens the portal's /app/ (every login: sales, gate, plant head, logistics, driver, production)
 * in a WebView. Adds what a plain WebView lacks:
 *  - camera photos for the file fields (bills, ODO, Aadhaar, receiving, CNG slips, vehicle papers)
 *  - GPS for attendance / visits
 *  - window.VedyamAndroid.scan()       : barcode / QR scan of the pallet labels (result to window.__vedyamScan)
 *  - window.VedyamAndroid.printHtml(h) : print the pallet labels through Android printing (Wi-Fi / Bluetooth / USB
 *                                        printers with their print service)
 */
public class MainActivity extends Activity {
    private static final int REQ_FILE = 11, REQ_SCAN = 12, REQ_PERM = 13;
    private WebView web;
    private ValueCallback<Uri[]> fileCb;
    private Uri cameraUri;
    private PermissionRequest pendingWebPerm;
    private GeolocationPermissions.Callback geoCb;
    private String geoOrigin;
    private String home;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        home = BuildConfig.PORTAL_URL + "/app/";
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString() + " VedyamApp/" + BuildConfig.VERSION_NAME);
        web.setBackgroundColor(0xFF0A1424);
        web.addJavascriptInterface(new Bridge(), "VedyamAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return openOutside(r.getUrl());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return openOutside(Uri.parse(url));
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame() && !online()) showOffline();
            }
        });
        web.setWebChromeClient(new Chrome());
        if (b != null) web.restoreState(b);
        else web.loadUrl(home);
    }

    private boolean openOutside(Uri u) {
        String h = Uri.parse(BuildConfig.PORTAL_URL).getHost();
        if (u.getHost() != null && u.getHost().equalsIgnoreCase(h)) return false;   // the portal stays in the app
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));                        // WhatsApp, tel:, maps, other sites
        } catch (ActivityNotFoundException ignored) {
        }
        return true;
    }

    private boolean online() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }

    private void showOffline() {
        String html = "<html><body style='background:#0A1424;color:#F3F1EA;font-family:sans-serif;text-align:center;padding-top:30%'>"
                + "<h2 style='color:#C9A24A'>Vedyam</h2><p>No network. Check the mobile data or Wi-Fi.</p>"
                + "<p><a style='color:#C9A24A' href='" + home + "'>Try again</a></p></body></html>";
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    // ------------------------------------------------------------------ file fields (photos) + permissions
    private class Chrome extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (fileCb != null) fileCb.onReceiveValue(null);
            fileCb = cb;
            List<Intent> extra = new ArrayList<>();
            cameraUri = null;
            if (has(Manifest.permission.CAMERA)) {
                try {
                    File dir = new File(getCacheDir(), "camera");
                    //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                    File f = File.createTempFile("photo_", ".jpg", dir);
                    cameraUri = FileProvider.getUriForFile(MainActivity.this, "in.vedyam.app.files", f);
                    Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                    cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    extra.add(cam);
                } catch (Exception ignored) {
                    cameraUri = null;
                }
            } else {
                ask(Manifest.permission.CAMERA);
            }
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("image/*");
            Intent chooser;
            if (p.isCaptureEnabled() && !extra.isEmpty()) {
                chooser = extra.get(0);                                              // capture="environment": camera at once
            } else {
                chooser = Intent.createChooser(pick, "Photo");
                if (!extra.isEmpty()) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, extra.toArray(new Intent[0]));
            }
            try {
                startActivityForResult(chooser, REQ_FILE);
            } catch (ActivityNotFoundException e) {
                fileCb = null;
                return false;
            }
            return true;
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
            if (has(Manifest.permission.ACCESS_FINE_LOCATION)) {
                cb.invoke(origin, true, false);
            } else {
                geoCb = cb;
                geoOrigin = origin;
                ask(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        }

        @Override
        public void onPermissionRequest(PermissionRequest r) {
            runOnUiThread(() -> {
                if (has(Manifest.permission.CAMERA)) r.grant(r.getResources());
                else {
                    pendingWebPerm = r;
                    ask(Manifest.permission.CAMERA);
                }
            });
        }
    }

    private boolean has(String p) {
        return ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED;
    }

    private void ask(String p) {
        ActivityCompat.requestPermissions(this, new String[]{p}, REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms, @NonNull int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (geoCb != null) {
            geoCb.invoke(geoOrigin, has(Manifest.permission.ACCESS_FINE_LOCATION), false);
            geoCb = null;
        }
        if (pendingWebPerm != null) {
            if (has(Manifest.permission.CAMERA)) pendingWebPerm.grant(pendingWebPerm.getResources());
            else pendingWebPerm.deny();
            pendingWebPerm = null;
        }
        if (!ok && perms.length > 0 && Manifest.permission.CAMERA.equals(perms[0]))
            Toast.makeText(this, "Allow the camera in the phone's settings to take photos", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE) {
            Uri[] out = null;
            if (res == RESULT_OK) {
                if (data != null && data.getData() != null) out = new Uri[]{data.getData()};
                else if (cameraUri != null) out = new Uri[]{cameraUri};
            }
            if (fileCb != null) fileCb.onReceiveValue(out);
            fileCb = null;
        } else if (req == REQ_SCAN) {
            String code = (res == RESULT_OK && data != null) ? data.getStringExtra(Intents.Scan.RESULT) : null;
            String js = code == null ? "window.__vedyamScan && window.__vedyamScan(null)"
                    : "window.__vedyamScan && window.__vedyamScan(" + jsString(code) + ")";
            web.evaluateJavascript(js, null);
        }
    }

    private static String jsString(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32 || c == '<' || c == '>' || c == ' ' || c == ' ') b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    // ------------------------------------------------------------------ the bridge used by the app's pages
    private class Bridge {
        @JavascriptInterface
        public String version() {
            return BuildConfig.VERSION_NAME;
        }

        @JavascriptInterface
        public void scan() {
            runOnUiThread(() -> {
                if (!has(Manifest.permission.CAMERA)) {
                    ask(Manifest.permission.CAMERA);
                    return;
                }
                Intent i = new Intent(MainActivity.this, CaptureActivity.class);
                i.setAction(Intents.Scan.ACTION);
                i.putExtra(Intents.Scan.PROMPT_MESSAGE, "Scan the barcode on the pallet label");
                i.putExtra(Intents.Scan.BEEP_ENABLED, true);
                i.putExtra(Intents.Scan.ORIENTATION_LOCKED, false);
                startActivityForResult(i, REQ_SCAN);
            });
        }

        @JavascriptInterface
        public void printHtml(final String html, final String title) {
            runOnUiThread(() -> {
                final WebView pw = new WebView(MainActivity.this);
                pw.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView v, String url) {
                        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                        String name = (title == null || title.isEmpty()) ? "Vedyam labels" : title;
                        PrintDocumentAdapter ad = Build.VERSION.SDK_INT >= 21 ? v.createPrintDocumentAdapter(name) : v.createPrintDocumentAdapter();
                        PrintAttributes.Builder ab = new PrintAttributes.Builder()
                                .setMediaSize(new PrintAttributes.MediaSize("VEDYAM_100x70", "Label 100 x 70 mm", 3937, 2756))
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS);
                        if (pm != null) pm.print(name, ad, ab.build());
                    }
                });
                pw.getSettings().setJavaScriptEnabled(false);
                pw.loadDataWithBaseURL(BuildConfig.PORTAL_URL + "/", html, "text/html", "utf-8", null);
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.setVisibility(View.GONE);
            web.destroy();
        }
        super.onDestroy();
    }
}
