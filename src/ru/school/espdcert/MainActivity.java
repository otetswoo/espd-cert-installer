package ru.school.espdcert;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.ProxyInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.security.KeyChain;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

/**
 * ЕСПД — доступ в интернет: установка корневого сертификата Ростелекома,
 * подсказка адреса регионального прокси 10.0.&lt;код&gt;.52:3128 и проверка.
 */
public class MainActivity extends Activity implements View.OnClickListener,
        AdapterView.OnItemSelectedListener, Runnable {

    private static final String CERT_ASSET = "ca.root.crt";
    private static final String CERT_NAME = "ESPD Root Rostelecom";
    private static final int REQ_PICK_CERT = 1001;
    private static final int DEFAULT_PORT = 3128;

    private static final String REPO_URL = "https://github.com/otetswoo/espd-cert-installer";
    private static final String REPO_URL_SHORT = "github.com/otetswoo/espd-cert-installer";
    private static final String PM_GRANT_CMD =
            "adb shell pm grant ru.school.espdcert android.permission.WRITE_SECURE_SETTINGS";

    private TextView certBadgeView;
    private TextView proxyBadgeView;
    private TextView proxyStatusView;
    private TextView logView;
    private Spinner regionSpinner;
    private EditText hostEdit;
    private EditText portEdit;
    private android.widget.Button btnInstallCert;
    private android.widget.Button btnPickCert;
    private android.widget.Button btnCheckProxy;
    private android.widget.Button btnCheckAll;
    private android.widget.Button btnApplyProxy;
    private android.widget.Button btnOpenSettings;

    private Dialog devDialog;
    private TextView devModeBadgeView;
    private TextView usbBadgeView;
    private TextView wifiBadgeView;
    private TextView ipView;
    private TextView cmdView;
    private android.widget.Button devModeActionBtn;
    private android.widget.Button devOpenBtn;
    private android.widget.Button usbActionBtn;
    private android.widget.Button wifiOpenBtn;
    private android.widget.Button wifiToggleBtn;
    private android.widget.Button permBtn;

    private volatile String bgResult = "";
    private volatile String reqHost = "";
    private volatile int reqPort = DEFAULT_PORT;
    private volatile boolean fullCheck = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        styleWindow();
        setContentView(buildMainScreen());
        prefillFromNetwork();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        if (devDialog != null && devDialog.isShowing()) {
            refreshDevUi();
        }
    }

    private int dp(float value) {
        return Ui.dp(this, value);
    }

    private void styleWindow() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.CARD);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private View buildMainScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(10), dp(16), dp(28));
        scroll.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(buildCertCard(), cardParams(14));
        root.addView(buildProxyCard(), cardParams(14));
        root.addView(buildLogCard(), cardParams(14));
        return scroll;
    }

    private LinearLayout.LayoutParams cardParams(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(topDp), 0, 0);
        return p;
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, "ЕСПД", 27, Ui.TEXT, true);
        TextView subtitle = Ui.text(this, "доступ в интернет · сертификат и прокси", 13, Ui.MUTED, false);
        Ui.margin(subtitle, 0, 2, 0, 0);
        titles.addView(title);
        titles.addView(subtitle);
        header.addView(titles, Ui.lpWeight(1));

        android.widget.Button menuBtn = Ui.button(this, "Меню  ⋮", false, true);
        menuBtn.setContentDescription("Меню: режим разработчика, ADB и о программе");
        menuBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDevSheet();
            }
        });
        header.addView(menuBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return header;
    }

    private View buildCertCard() {
        LinearLayout card = Ui.card(this);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(this, "Сертификат ЕСПД", 17, Ui.TEXT, true), Ui.lpWeight(1));
        certBadgeView = Ui.badge(this);
        head.addView(certBadgeView);
        card.addView(head);

        TextView desc = Ui.text(this,
                "Корневой CA Ростелекома — нужен для доступа к ЕСПД.", 13, Ui.MUTED, false);
        Ui.margin(desc, 0, 6, 0, 0);
        card.addView(desc);

        btnInstallCert = Ui.button(this, "Установить сертификат", true, false);
        btnInstallCert.setOnClickListener(this);
        Ui.margin(btnInstallCert, 0, 14, 0, 0);
        card.addView(btnInstallCert);

        btnPickCert = Ui.button(this, "Установить из файла…", false, false);
        btnPickCert.setOnClickListener(this);
        Ui.margin(btnPickCert, 0, 8, 0, 0);
        card.addView(btnPickCert);

        return card;
    }

    private View buildProxyCard() {
        LinearLayout card = Ui.card(this);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(this, "Прокси", 17, Ui.TEXT, true), Ui.lpWeight(1));
        proxyBadgeView = Ui.badge(this);
        head.addView(proxyBadgeView);
        card.addView(head);

        proxyStatusView = Ui.text(this, "В сети: не задан", 13, Ui.MUTED, false);
        Ui.margin(proxyStatusView, 0, 6, 0, 0);
        card.addView(proxyStatusView);

        TextView regionLabel = Ui.text(this, "Регион", 12, Ui.MUTED, true);
        Ui.margin(regionLabel, 0, 14, 0, 0);
        card.addView(regionLabel);

        LinearLayout spinnerWrap = new LinearLayout(this);
        spinnerWrap.setOrientation(LinearLayout.HORIZONTAL);
        spinnerWrap.setGravity(Gravity.CENTER_VERTICAL);
        spinnerWrap.setBackground(Ui.roundedStroke(this, Ui.INPUT_BG, 12, Ui.BORDER, 1));
        spinnerWrap.setPadding(dp(4), dp(2), dp(10), dp(2));

        String[] items = new String[Regions.CODES.length + 1];
        items[0] = "— выберите регион —";
        for (int i = 0; i < Regions.CODES.length; i++) {
            items[i + 1] = Regions.CODES[i] + " — " + Regions.NAMES[i];
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        regionSpinner = new Spinner(this);
        regionSpinner.setAdapter(adapter);
        regionSpinner.setBackground(null);
        regionSpinner.setOnItemSelectedListener(this);
        spinnerWrap.addView(regionSpinner, Ui.lpWeight(1));
        spinnerWrap.addView(Ui.text(this, "▾", 16, Ui.MUTED, false));
        Ui.margin(spinnerWrap, 0, 6, 0, 0);
        card.addView(spinnerWrap);

        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.HORIZONTAL);
        hostEdit = Ui.input(this, "Адрес прокси", InputType.TYPE_CLASS_TEXT);
        hostEdit.setHint("10.0.50.52");
        portEdit = Ui.input(this, "Порт", InputType.TYPE_CLASS_NUMBER);
        portEdit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        portEdit.setHint("3128");
        fields.addView(hostEdit, Ui.lpWeight(2));
        LinearLayout.LayoutParams portLp = Ui.lpWeight(1);
        portLp.setMargins(dp(8), 0, 0, 0);
        fields.addView(portEdit, portLp);
        Ui.margin(fields, 0, 10, 0, 0);
        card.addView(fields);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        btnCheckProxy = Ui.button(this, "Проверить прокси", false, false);
        btnCheckProxy.setOnClickListener(this);
        btnCheckAll = Ui.button(this, "Проверить всё", true, false);
        btnCheckAll.setOnClickListener(this);
        row1.addView(btnCheckProxy, Ui.lpWeight(1));
        LinearLayout.LayoutParams p1 = Ui.lpWeight(1);
        p1.setMargins(dp(8), 0, 0, 0);
        row1.addView(btnCheckAll, p1);
        Ui.margin(row1, 0, 14, 0, 0);
        card.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        btnApplyProxy = Ui.button(this, "Применить (root)", false, true);
        btnApplyProxy.setOnClickListener(this);
        btnOpenSettings = Ui.button(this, "Настройки сети", false, true);
        btnOpenSettings.setOnClickListener(this);
        row2.addView(btnApplyProxy, Ui.lpWeight(1));
        LinearLayout.LayoutParams p2 = Ui.lpWeight(1);
        p2.setMargins(dp(8), 0, 0, 0);
        row2.addView(btnOpenSettings, p2);
        Ui.margin(row2, 0, 8, 0, 0);
        card.addView(row2);

        return card;
    }

    private View buildLogCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "Результат проверки", 15, Ui.TEXT, true));
        logView = Ui.text(this,
                "Нажмите «Проверить всё», чтобы проверить сертификат и подключение.",
                13, Ui.MUTED, false);
        logView.setTextIsSelectable(true);
        logView.setLineSpacing(0, 1.18f);
        Ui.margin(logView, 0, 8, 0, 0);
        card.addView(logView);
        return card;
    }

    private void setLog(String value) {
        logView.setTextColor(Ui.TEXT);
        logView.setText(value);
    }

    private void refresh() {
        boolean installed = NetCheck.isEspdCertInstalled();
        if (installed) {
            Ui.setBadgeState(certBadgeView, "установлен", true, false);
            btnInstallCert.setEnabled(false);
            btnInstallCert.setAlpha(0.55f);
        } else {
            Ui.setBadgeState(certBadgeView, "не установлен", false, false);
            btnInstallCert.setEnabled(true);
            btnInstallCert.setAlpha(1f);
        }
        ProxyInfo pi = getCurrentProxy();
        if (pi != null && pi.getHost() != null && pi.getHost().length() > 0) {
            Ui.setBadgeState(proxyBadgeView, "задан", true, false);
            proxyStatusView.setText("В сети: " + pi.getHost() + ":" + pi.getPort());
        } else {
            Ui.setBadgeState(proxyBadgeView, "не задан", false, true);
            proxyStatusView.setText("В сети: не задан");
        }
    }

    private ProxyInfo getCurrentProxy() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return null;
            Network n = cm.getActiveNetwork();
            if (n == null) return null;
            LinkProperties lp = cm.getLinkProperties(n);
            if (lp == null) return null;
            return lp.getHttpProxy();
        } catch (Exception e) {
            return null;
        }
    }

    private String describeCurrentProxy() {
        ProxyInfo pi = getCurrentProxy();
        if (pi != null && pi.getHost() != null && pi.getHost().length() > 0) {
            return "Прокси в сети: " + pi.getHost() + ":" + pi.getPort();
        }
        return "Прокси в сети: не задан";
    }

    private void prefillFromNetwork() {
        ProxyInfo pi = getCurrentProxy();
        if (pi == null || pi.getHost() == null) return;
        if (hostEdit.getText().length() == 0) {
            hostEdit.setText(pi.getHost());
            portEdit.setText(String.valueOf(pi.getPort()));
        }
        int code = Regions.codeFromProxyHost(pi.getHost());
        if (code > 0) {
            int idx = Regions.indexOfCode(code);
            if (idx >= 0) regionSpinner.setSelection(idx + 1);
        }
    }

    @Override
    public void onClick(View v) {
        if (v == btnInstallCert) {
            installBuiltinCert();
        } else if (v == btnPickCert) {
            pickCertFile();
        } else if (v == btnCheckProxy) {
            startNetCheck(false);
        } else if (v == btnCheckAll) {
            startNetCheck(true);
        } else if (v == btnApplyProxy) {
            tryApplyProxy();
        } else if (v == btnOpenSettings) {
            openSettings();
        }
    }

    @Override
    public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
        if (pos <= 0) return;
        int code = Regions.CODES[pos - 1];
        hostEdit.setText(Regions.proxyHost(code));
        portEdit.setText(String.valueOf(DEFAULT_PORT));
    }

    @Override
    public void onNothingSelected(AdapterView<?> parent) {
    }

    private void startNetCheck(boolean full) {
        fullCheck = full;
        String h = hostEdit.getText().toString().trim();
        String p = portEdit.getText().toString().trim();
        int port = DEFAULT_PORT;
        try {
            if (p.length() > 0) port = Integer.parseInt(p);
        } catch (Exception e) {
            port = -1;
        }
        if (port <= 0 || port > 65535) {
            setLog("Неверный порт: " + p);
            return;
        }
        reqHost = h;
        reqPort = port;
        setLog("Проверка…");
        new Thread(this).start();
    }

    @Override
    public void run() {
        if (Looper.getMainLooper().getThread() == Thread.currentThread()) {
            setLog(bgResult);
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (fullCheck) {
            sb.append(NetCheck.certReport()).append("\n");
            sb.append(describeCurrentProxy()).append("\n");
            ProxyInfo pi = getCurrentProxy();
            String h = reqHost;
            int p = reqPort;
            if (h.length() == 0 && pi != null && pi.getHost() != null) {
                h = pi.getHost();
                p = pi.getPort();
            }
            if (h.length() > 0) {
                sb.append("\nПроверка через прокси ").append(h).append(":").append(p).append("\n");
                sb.append(NetCheck.check(h, p));
            } else {
                sb.append("\nПрокси не указан — проверяю прямое подключение.\n");
                sb.append(NetCheck.check(null, 0));
            }
        } else {
            if (reqHost.length() > 0) {
                sb.append(NetCheck.check(reqHost, reqPort));
            } else {
                sb.append("Адрес прокси не указан — проверяю прямое подключение.\n");
                sb.append(NetCheck.check(null, 0));
            }
        }
        bgResult = sb.toString();
        runOnUiThread(this);
    }

    private byte[] loadCertDer() {
        try {
            InputStream in = getAssets().open(CERT_ASSET);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = in.read(buf)) > 0) {
                bo.write(buf, 0, r);
            }
            in.close();
            return toDer(bo.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] toDer(byte[] data) {
        try {
            String text = new String(data, "US-ASCII");
            int a = text.indexOf("-----BEGIN CERTIFICATE-----");
            int b = text.indexOf("-----END CERTIFICATE-----");
            if (a >= 0 && b > a) {
                String b64 = text.substring(a + 27, b).replaceAll("\\s", "");
                return Base64.decode(b64, Base64.DEFAULT);
            }
            if (data.length > 100 && (data[0] & 0xFF) == 0x30) {
                return data;
            }
        } catch (Exception e) {
            // ignore
        }
        return null;
    }

    private static String shortName(String dn) {
        if (dn == null) return CERT_NAME;
        String[] parts = dn.split(",");
        for (int i = 0; i < parts.length; i++) {
            String t = parts[i].trim();
            if (t.startsWith("CN=") && t.length() > 3) {
                return t.substring(3);
            }
        }
        return dn;
    }

    private void installBuiltinCert() {
        byte[] der = loadCertDer();
        if (der == null) {
            setLog("Ошибка: сертификат не найден внутри APK.");
            return;
        }
        try {
            Intent intent = KeyChain.createInstallIntent();
            intent.putExtra(KeyChain.EXTRA_CERTIFICATE, der);
            intent.putExtra(KeyChain.EXTRA_NAME, CERT_NAME);
            startActivity(intent);
        } catch (Exception e) {
            setLog("Не удалось открыть диалог установки: " + e.getMessage());
        }
    }

    private void pickCertFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_PICK_CERT);
        } catch (Exception e) {
            setLog("Не удалось открыть выбор файла: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_CERT && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) installCertFromUri(uri);
        }
    }

    private void installCertFromUri(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) {
                setLog("Не удалось открыть файл.");
                return;
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) {
                bo.write(buf, 0, r);
                if (bo.size() > 262144) break;
            }
            in.close();
            byte[] der = toDer(bo.toByteArray());
            if (der == null) {
                setLog("В файле не найден сертификат X.509 (PEM или DER).");
                return;
            }
            String name = CERT_NAME;
            try {
                X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(der));
                name = shortName(cert.getSubjectX500Principal().getName());
            } catch (Exception e) {
                // имя по умолчанию
            }
            Intent intent = KeyChain.createInstallIntent();
            intent.putExtra(KeyChain.EXTRA_CERTIFICATE, der);
            intent.putExtra(KeyChain.EXTRA_NAME, name);
            startActivity(intent);
        } catch (Exception e) {
            setLog("Ошибка: " + e.getMessage());
        }
    }

    private void tryApplyProxy() {
        String h = hostEdit.getText().toString().trim();
        String p = portEdit.getText().toString().trim();
        if (h.length() == 0 || p.length() == 0) {
            setLog("Укажите адрес и порт прокси.");
            return;
        }
        String value = h + ":" + p;
        try {
            Process proc = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "settings put global http_proxy " + value});
            int code = proc.waitFor();
            if (code == 0) {
                setLog("Прокси " + value + " применён (глобальный, через root).\n"
                        + "Проверьте кнопкой «Проверить всё». Если не сработало — откройте настройки сети.");
            } else {
                setLog("Root-команда не выполнена (код " + code + ").\n"
                        + "Пропишите прокси вручную в настройках сети: " + value);
            }
        } catch (Exception e) {
            setLog("Не удалось применить прокси (нет root/su).\n"
                    + "Откройте настройки сети и впишите прокси вручную: " + value);
        }
    }

    private void openSettings() {
        try {
            Intent i = new Intent();
            i.setClassName("com.ktc.ktcsettings", "com.ktc.ktcsettings.ui.activity.MainActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        } catch (Exception e) {
            // пробуем стандартные настройки
        }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception e) {
            setLog("Не удалось открыть настройки: " + e.getMessage());
        }
    }

    // ---------- Меню разработчика ----------

    private void showDevSheet() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        MaxHeightScrollView scroll = new MaxHeightScrollView(this,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.88f));
        scroll.setBackground(Ui.topSheet(this));
        scroll.setPadding(dp(20), dp(14), dp(20), dp(20));
        scroll.setClipToPadding(false);
        scroll.setFillViewport(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(Ui.text(this, "Инструменты разработчика", 20, Ui.TEXT, true));
        titles.addView(Ui.text(this, "Режим разработчика и доступ по ADB", 13, Ui.MUTED, false));
        head.addView(titles, Ui.lpWeight(1));
        android.widget.Button close = Ui.iconButton(this, "✕", "Закрыть меню");
        head.addView(close, new LinearLayout.LayoutParams(dp(40), dp(40)));
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(buildDevModeCard(), cardParams(14));
        root.addView(buildUsbCard(), cardParams(10));
        root.addView(buildWifiCard(), cardParams(10));

        permBtn = Ui.button(this, "Разрешить переключать из приложения", false, true);
        permBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPermissionHelp();
            }
        });
        Ui.margin(permBtn, 0, 10, 0, 0);
        root.addView(permBtn);

        View divider = Ui.divider(this);
        Ui.margin(divider, 0, 12, 0, 0);
        root.addView(divider);

        LinearLayout aboutRow = new LinearLayout(this);
        aboutRow.setOrientation(LinearLayout.HORIZONTAL);
        aboutRow.setGravity(Gravity.CENTER_VERTICAL);
        aboutRow.setPadding(dp(14), dp(12), dp(12), dp(12));
        aboutRow.setBackground(Ui.pressable(
                Ui.roundedStroke(this, Ui.INPUT_BG, 14, Ui.BORDER, 1), 0x1F111827));
        LinearLayout aboutTexts = new LinearLayout(this);
        aboutTexts.setOrientation(LinearLayout.VERTICAL);
        aboutTexts.addView(Ui.text(this, "О программе", 15, Ui.TEXT, true));
        aboutTexts.addView(Ui.text(this, "GitHub-репозиторий и ссылка для Obtanium", 12, Ui.MUTED, false));
        aboutRow.addView(aboutTexts, Ui.lpWeight(1));
        aboutRow.addView(Ui.text(this, "›", 20, Ui.MUTED, false));
        aboutRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (devDialog != null) devDialog.dismiss();
                showAboutDialog();
            }
        });
        root.addView(aboutRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (devDialog != null) devDialog.dismiss();
            }
        });

        d.setContentView(scroll, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        styleBottomDialog(d);
        d.show();
        devDialog = d;
        refreshDevUi();
    }

    private View buildDevModeCard() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "Режим разработчика", 15, Ui.TEXT, true), Ui.lpWeight(1));
        devModeBadgeView = Ui.badge(this);
        row.addView(devModeBadgeView);
        card.addView(row);

        TextView desc = Ui.text(this,
                "Скрытые настройки Android для отладки. Если выключен — включите вручную: 7 нажатий на «Номер сборки».",
                13, Ui.MUTED, false);
        Ui.margin(desc, 0, 6, 0, 0);
        card.addView(desc);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        devModeActionBtn = Ui.button(this, "Включить", true, true);
        devModeActionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean target = !DevTools.isDeveloperMode(MainActivity.this);
                boolean ok = DevTools.setGlobalFlag(MainActivity.this,
                        Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, target);
                refreshDevUi();
                if (ok) {
                    Toast.makeText(MainActivity.this,
                            target ? "Режим разработчика включён" : "Режим разработчика выключен",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "Система не разрешила изменить настройку — откройте вручную",
                            Toast.LENGTH_LONG).show();
                    openDeveloperFlow();
                }
            }
        });
        devOpenBtn = Ui.button(this, "Настройки", false, true);
        devOpenBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDeveloperFlow();
            }
        });
        actions.addView(devModeActionBtn, Ui.lpWeight(1));
        LinearLayout.LayoutParams p = Ui.lpWeight(1);
        p.setMargins(dp(8), 0, 0, 0);
        actions.addView(devOpenBtn, p);
        Ui.margin(actions, 0, 12, 0, 0);
        card.addView(actions);
        return card;
    }

    private View buildUsbCard() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "ADB по USB", 15, Ui.TEXT, true), Ui.lpWeight(1));
        usbBadgeView = Ui.badge(this);
        row.addView(usbBadgeView);
        card.addView(row);

        TextView desc = Ui.text(this,
                "Отладка по USB — подключение к компьютеру по кабелю (adb devices).",
                13, Ui.MUTED, false);
        Ui.margin(desc, 0, 6, 0, 0);
        card.addView(desc);

        usbActionBtn = Ui.button(this, "Открыть настройки", false, true);
        usbActionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!DevTools.canWriteSecureSettings(MainActivity.this)) {
                    openDeveloperFlow();
                    return;
                }
                boolean target = !DevTools.isAdbEnabled(MainActivity.this);
                boolean ok = DevTools.setGlobalFlag(MainActivity.this,
                        Settings.Global.ADB_ENABLED, target);
                refreshDevUi();
                if (ok) {
                    Toast.makeText(MainActivity.this,
                            target ? "Отладка по USB включена" : "Отладка по USB выключена",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "Система не разрешила изменить настройку — откройте вручную",
                            Toast.LENGTH_LONG).show();
                    openDeveloperFlow();
                }
            }
        });
        Ui.margin(usbActionBtn, 0, 12, 0, 0);
        card.addView(usbActionBtn);
        return card;
    }

    private View buildWifiCard() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "ADB по сети", 15, Ui.TEXT, true), Ui.lpWeight(1));
        wifiBadgeView = Ui.badge(this);
        row.addView(wifiBadgeView);
        card.addView(row);

        String descText = Build.VERSION.SDK_INT >= 30
                ? "Беспроводная отладка по Wi-Fi без кабеля. Порт и код подключения показывает Android."
                : "На Android 6–10: включите «Отладка по сети» в настройках разработчика.";
        TextView desc = Ui.text(this, descText, 13, Ui.MUTED, false);
        Ui.margin(desc, 0, 6, 0, 0);
        card.addView(desc);

        ipView = Ui.text(this, "IP устройства: —", 13, Ui.TEXT, true);
        Ui.margin(ipView, 0, 10, 0, 0);
        card.addView(ipView);

        LinearLayout cmdRow = new LinearLayout(this);
        cmdRow.setOrientation(LinearLayout.HORIZONTAL);
        cmdRow.setGravity(Gravity.CENTER_VERTICAL);
        cmdView = Ui.text(this, "", 12, Ui.TEXT, false);
        cmdView.setTypeface(Typeface.MONOSPACE);
        cmdView.setBackground(Ui.roundedStroke(this, Ui.INPUT_BG, 10, Ui.BORDER, 1));
        cmdView.setPadding(dp(10), dp(9), dp(10), dp(9));
        cmdView.setTextIsSelectable(true);
        android.widget.Button cmdCopyBtn = Ui.copyButton(this, "Скопировать команду ADB");
        cmdCopyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String cmd = cmdView.getText().toString();
                Ui.copy(MainActivity.this, "ADB", cmd, "Команда скопирована");
            }
        });
        cmdRow.addView(cmdView, Ui.lpWeight(1));
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        copyLp.setMargins(dp(8), 0, 0, 0);
        cmdRow.addView(cmdCopyBtn, copyLp);
        Ui.margin(cmdRow, 0, 8, 0, 0);
        card.addView(cmdRow);

        TextView hint = Ui.text(this, Build.VERSION.SDK_INT >= 30
                        ? "Порт показан на экране «Беспроводная отладка» — подставьте его в команду."
                        : "Обычно используется порт 5555.",
                12, Ui.MUTED, false);
        Ui.margin(hint, 0, 6, 0, 0);
        card.addView(hint);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        wifiOpenBtn = Ui.button(this, Build.VERSION.SDK_INT >= 30
                ? "Открыть экран" : "Настройки", true, true);
        wifiOpenBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWirelessFlow();
            }
        });
        wifiToggleBtn = Ui.button(this, "Включить", false, true);
        wifiToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean target = !DevTools.isWirelessAdbEnabled(MainActivity.this);
                boolean ok = DevTools.setGlobalFlag(MainActivity.this,
                        DevTools.WIRELESS_ADB_KEY, target);
                refreshDevUi();
                if (ok) {
                    Toast.makeText(MainActivity.this,
                            target ? "Беспроводная отладка включена" : "Беспроводная отладка выключена",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "Система не разрешила изменить настройку — откройте вручную",
                            Toast.LENGTH_LONG).show();
                    openWirelessFlow();
                }
            }
        });
        actions.addView(wifiOpenBtn, Ui.lpWeight(1));
        LinearLayout.LayoutParams wp = Ui.lpWeight(1);
        wp.setMargins(dp(8), 0, 0, 0);
        actions.addView(wifiToggleBtn, wp);
        Ui.margin(actions, 0, 12, 0, 0);
        card.addView(actions);
        return card;
    }

    private void refreshDevUi() {
        boolean dev = DevTools.isDeveloperMode(this);
        boolean usb = DevTools.isAdbEnabled(this);
        boolean wifi = DevTools.isWirelessAdbEnabled(this);
        boolean canWrite = DevTools.canWriteSecureSettings(this);

        if (devModeBadgeView != null) {
            Ui.setBadgeState(devModeBadgeView, dev ? "включён" : "выключен", dev, !dev);
        }
        if (usbBadgeView != null) {
            Ui.setBadgeState(usbBadgeView, usb ? "включена" : "выключена", usb, !usb);
        }
        if (wifiBadgeView != null) {
            if (Build.VERSION.SDK_INT < 30) {
                Ui.setBadgeState(wifiBadgeView, "см. настройки", false, true);
            } else {
                Ui.setBadgeState(wifiBadgeView, wifi ? "включена" : "выключена", wifi, !wifi);
            }
        }

        if (devModeActionBtn != null) {
            if (canWrite) {
                devModeActionBtn.setVisibility(View.VISIBLE);
                devModeActionBtn.setText(dev ? "Выключить" : "Включить");
            } else {
                devModeActionBtn.setVisibility(View.GONE);
            }
        }
        if (devOpenBtn != null) {
            devOpenBtn.setText(dev ? "Настройки" : "О телефоне");
        }
        if (usbActionBtn != null) {
            usbActionBtn.setText(canWrite ? (usb ? "Выключить" : "Включить") : "Открыть настройки");
        }
        if (wifiToggleBtn != null) {
            boolean showToggle = Build.VERSION.SDK_INT >= 30 && canWrite;
            wifiToggleBtn.setVisibility(showToggle ? View.VISIBLE : View.GONE);
            wifiToggleBtn.setText(wifi ? "Выключить" : "Включить");
        }
        if (permBtn != null) {
            permBtn.setVisibility(canWrite ? View.GONE : View.VISIBLE);
        }
        if (ipView != null) {
            String ip = DevTools.getIpv4Address(this);
            ipView.setText("IP устройства: " + (ip == null ? "нет сети" : ip));
            String host = ip == null ? "IP" : ip;
            String cmd = Build.VERSION.SDK_INT >= 30
                    ? "adb connect " + host + ":<порт>"
                    : "adb connect " + host + ":5555";
            cmdView.setText(cmd);
        }
    }

    private void openDeveloperFlow() {
        if (!DevTools.isDeveloperMode(this)) {
            Toast.makeText(this,
                    "Включите режим разработчика: 7 нажатий на «Номер сборки»",
                    Toast.LENGTH_LONG).show();
            openSystemScreen(Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS);
        } else {
            openSystemScreen(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_SETTINGS);
        }
    }

    private void openWirelessFlow() {
        if (Build.VERSION.SDK_INT >= 30) {
            openSystemScreen(DevTools.ACTION_WIRELESS_DEBUGGING,
                    Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        } else {
            openDeveloperFlow();
        }
    }

    private void openSystemScreen(String action, String fallbackAction) {
        try {
            Intent i = new Intent(action);
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(fallbackAction));
            } catch (Exception e2) {
                Toast.makeText(this, "Не удалось открыть настройки: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showPermissionHelp() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        card.setBackground(Ui.rounded(this, Ui.CARD, 22));

        card.addView(Ui.text(this, "Управление из приложения", 18, Ui.TEXT, true));
        TextView desc = Ui.text(this,
                "Чтобы включать и выключать режим разработчика и ADB прямо из приложения, один раз разрешите ему запись системных настроек. Подключите устройство по USB с включённой отладкой или по сети и выполните команду на компьютере:",
                13, Ui.MUTED, false);
        Ui.margin(desc, 0, 8, 0, 0);
        card.addView(desc);

        TextView cmd = Ui.text(this, PM_GRANT_CMD, 12, Ui.TEXT, false);
        cmd.setTypeface(Typeface.MONOSPACE);
        cmd.setBackground(Ui.roundedStroke(this, Ui.INPUT_BG, 10, Ui.BORDER, 1));
        cmd.setPadding(dp(10), dp(10), dp(10), dp(10));
        cmd.setTextIsSelectable(true);
        Ui.margin(cmd, 0, 10, 0, 0);
        card.addView(cmd);

        TextView note = Ui.text(this,
                "Разрешение действует до переустановки приложения. После выдачи переключатели станут активными.",
                12, Ui.MUTED, false);
        Ui.margin(note, 0, 8, 0, 0);
        card.addView(note);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button copy = Ui.button(this, "Скопировать", true, true);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.copy(MainActivity.this, "ADB", PM_GRANT_CMD, "Команда скопирована");
            }
        });
        android.widget.Button recheck = Ui.button(this, "Проверить", false, true);
        recheck.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (DevTools.canWriteSecureSettings(MainActivity.this)) {
                    refreshDevUi();
                    Toast.makeText(MainActivity.this, "Разрешение выдано", Toast.LENGTH_SHORT).show();
                    d.dismiss();
                } else {
                    Toast.makeText(MainActivity.this, "Разрешение пока не выдано",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        row.addView(copy, Ui.lpWeight(1));
        LinearLayout.LayoutParams rp = Ui.lpWeight(1);
        rp.setMargins(dp(8), 0, 0, 0);
        row.addView(recheck, rp);
        Ui.margin(row, 0, 12, 0, 0);
        card.addView(row);

        android.widget.Button close = Ui.button(this, "Закрыть", false, true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        Ui.margin(close, 0, 8, 0, 0);
        card.addView(close);

        d.setContentView(card, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        styleCenteredDialog(d);
        d.show();
    }

    private void showAboutDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        card.setBackground(Ui.rounded(this, Ui.CARD, 22));

        TextView logo = Ui.text(this, "ЕСПД", 14, Ui.PRIMARY, true);
        logo.setBackground(Ui.rounded(this, Ui.PRIMARY_SOFT, 12));
        logo.setPadding(dp(10), dp(6), dp(10), dp(6));
        card.addView(logo);

        TextView title = Ui.text(this, "ЕСПД — доступ в интернет", 20, Ui.TEXT, true);
        Ui.margin(title, 0, 12, 0, 0);
        card.addView(title);

        String version = "";
        try {
            version = "Версия " + getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            version = "Версия 2.1";
        }
        TextView ver = Ui.text(this, version, 12, Ui.MUTED, false);
        Ui.margin(ver, 0, 4, 0, 0);
        card.addView(ver);

        TextView desc = Ui.text(this,
                "Установка корневого сертификата, настройка регионального прокси и проверка подключения.",
                13, Ui.MUTED, false);
        Ui.margin(desc, 0, 10, 0, 0);
        card.addView(desc);

        View divider = Ui.divider(this);
        Ui.margin(divider, 0, 14, 0, 4);
        card.addView(divider);

        TextView caption = Ui.text(this, "GitHub-страница проекта", 12, Ui.MUTED, true);
        card.addView(caption);

        LinearLayout linkRow = new LinearLayout(this);
        linkRow.setOrientation(LinearLayout.HORIZONTAL);
        linkRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView link = Ui.text(this, REPO_URL_SHORT, 12, Ui.PRIMARY, false);
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRepoUrl();
            }
        });
        android.widget.Button copyBtn = Ui.copyButton(this, "Скопировать ссылку на GitHub");
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.copy(MainActivity.this, "GitHub", REPO_URL,
                        "Ссылка на GitHub скопирована");
            }
        });
        linkRow.addView(link, Ui.lpWeight(1));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(36), dp(36));
        clp.setMargins(dp(8), 0, 0, 0);
        linkRow.addView(copyBtn, clp);
        Ui.margin(linkRow, 0, 6, 0, 0);
        card.addView(linkRow);

        TextView hint = Ui.text(this,
                "Кнопка копирования — для Obtanium и других менеджеров обновлений.",
                12, Ui.MUTED, false);
        Ui.margin(hint, 0, 8, 0, 0);
        card.addView(hint);

        final Dialog dialog = d;
        android.widget.Button close = Ui.button(this, "Закрыть", true, false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        Ui.margin(close, 0, 16, 0, 0);
        card.addView(close);

        d.setContentView(card, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        styleCenteredDialog(d);
        d.show();
    }

    private void openRepoUrl() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL));
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
        }
    }

    private void styleBottomDialog(Dialog d) {
        Window w = d.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        WindowManager.LayoutParams a = w.getAttributes();
        a.gravity = Gravity.BOTTOM;
        a.width = WindowManager.LayoutParams.MATCH_PARENT;
        a.height = WindowManager.LayoutParams.WRAP_CONTENT;
        a.dimAmount = 0.45f;
        a.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        w.setAttributes(a);
    }

    private void styleCenteredDialog(Dialog d) {
        Window w = d.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        WindowManager.LayoutParams a = w.getAttributes();
        a.gravity = Gravity.CENTER;
        a.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.9f);
        a.height = WindowManager.LayoutParams.WRAP_CONTENT;
        a.dimAmount = 0.45f;
        a.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        w.setAttributes(a);
    }

    private static final class MaxHeightScrollView extends ScrollView {
        private final int maxHeight;

        MaxHeightScrollView(Context context, int maxHeight) {
            super(context);
            this.maxHeight = maxHeight;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int h = heightMeasureSpec;
            int mode = MeasureSpec.getMode(heightMeasureSpec);
            int size = MeasureSpec.getSize(heightMeasureSpec);
            if (mode == MeasureSpec.UNSPECIFIED) {
                h = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST);
            } else {
                h = MeasureSpec.makeMeasureSpec(Math.min(size, maxHeight), mode);
            }
            super.onMeasure(widthMeasureSpec, h);
        }
    }
}
