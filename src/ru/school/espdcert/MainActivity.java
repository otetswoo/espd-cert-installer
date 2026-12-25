package ru.school.espdcert;

import android.app.Activity;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.ProxyInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.security.KeyChain;
import android.util.Base64;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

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

    private TextView certStatusView;
    private TextView proxyStatusView;
    private TextView logView;
    private Spinner regionSpinner;
    private EditText hostEdit;
    private EditText portEdit;
    private Button btnInstallCert;
    private Button btnPickCert;
    private Button btnCheckProxy;
    private Button btnCheckAll;
    private Button btnApplyProxy;
    private Button btnOpenSettings;

    private volatile String bgResult = "";
    private volatile String reqHost = "";
    private volatile int reqPort = DEFAULT_PORT;
    private volatile boolean fullCheck = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (24 * d);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setTextSize(26);
        title.setText("ЕСПД — доступ в интернет");
        root.addView(title);

        certStatusView = new TextView(this);
        certStatusView.setTextSize(19);
        root.addView(certStatusView);

        btnInstallCert = new Button(this);
        btnInstallCert.setText("Установить сертификат ЕСПД");
        btnInstallCert.setOnClickListener(this);
        root.addView(btnInstallCert);

        btnPickCert = new Button(this);
        btnPickCert.setText("Установить сертификат из файла…");
        btnPickCert.setOnClickListener(this);
        root.addView(btnPickCert);

        proxyStatusView = new TextView(this);
        proxyStatusView.setTextSize(19);
        root.addView(proxyStatusView);

        TextView regionLabel = new TextView(this);
        regionLabel.setTextSize(16);
        regionLabel.setText("Регион (код субъекта РФ → адрес прокси 10.0.<код>.52):");
        root.addView(regionLabel);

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
        regionSpinner.setOnItemSelectedListener(this);
        root.addView(regionSpinner);

        hostEdit = new EditText(this);
        hostEdit.setHint("Адрес прокси, например 10.0.50.52");
        hostEdit.setTextSize(18);
        root.addView(hostEdit);

        portEdit = new EditText(this);
        portEdit.setHint("Порт, например 3128");
        portEdit.setTextSize(18);
        root.addView(portEdit);

        btnCheckProxy = new Button(this);
        btnCheckProxy.setText("Проверить прокси");
        btnCheckProxy.setOnClickListener(this);
        root.addView(btnCheckProxy);

        btnCheckAll = new Button(this);
        btnCheckAll.setText("Проверить всё");
        btnCheckAll.setOnClickListener(this);
        root.addView(btnCheckAll);

        btnApplyProxy = new Button(this);
        btnApplyProxy.setText("Применить прокси (если есть root)");
        btnApplyProxy.setOnClickListener(this);
        root.addView(btnApplyProxy);

        btnOpenSettings = new Button(this);
        btnOpenSettings.setText("Открыть настройки сети / Android");
        btnOpenSettings.setOnClickListener(this);
        root.addView(btnOpenSettings);

        logView = new TextView(this);
        logView.setTextSize(15);
        logView.setTextIsSelectable(true);
        root.addView(logView);

        setContentView(scroll);

        prefillFromNetwork();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean installed = NetCheck.isEspdCertInstalled();
        if (installed) {
            certStatusView.setText("Сертификат ЕСПД (Ростелеком): УСТАНОВЛЕН");
            btnInstallCert.setEnabled(false);
        } else {
            certStatusView.setText("Сертификат ЕСПД (Ростелеком): НЕ УСТАНОВЛЕН");
            btnInstallCert.setEnabled(true);
        }
        proxyStatusView.setText(describeCurrentProxy());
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
            logView.setText("Неверный порт: " + p);
            return;
        }
        reqHost = h;
        reqPort = port;
        logView.setText("Проверка…");
        new Thread(this).start();
    }

    @Override
    public void run() {
        if (Looper.getMainLooper().getThread() == Thread.currentThread()) {
            logView.setText(bgResult);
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
            logView.setText("Ошибка: сертификат не найден внутри APK.");
            return;
        }
        try {
            Intent intent = KeyChain.createInstallIntent();
            intent.putExtra(KeyChain.EXTRA_CERTIFICATE, der);
            intent.putExtra(KeyChain.EXTRA_NAME, CERT_NAME);
            startActivity(intent);
        } catch (Exception e) {
            logView.setText("Не удалось открыть диалог установки: " + e.getMessage());
        }
    }

    private void pickCertFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_PICK_CERT);
        } catch (Exception e) {
            logView.setText("Не удалось открыть выбор файла: " + e.getMessage());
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
                logView.setText("Не удалось открыть файл.");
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
                logView.setText("В файле не найден сертификат X.509 (PEM или DER).");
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
            logView.setText("Ошибка: " + e.getMessage());
        }
    }

    private void tryApplyProxy() {
        String h = hostEdit.getText().toString().trim();
        String p = portEdit.getText().toString().trim();
        if (h.length() == 0 || p.length() == 0) {
            logView.setText("Укажите адрес и порт прокси.");
            return;
        }
        String value = h + ":" + p;
        try {
            Process proc = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "settings put global http_proxy " + value});
            int code = proc.waitFor();
            if (code == 0) {
                logView.setText("Прокси " + value + " применён (глобальный, через root).\n"
                        + "Проверьте кнопкой «Проверить всё». Если не сработало — откройте настройки сети.");
            } else {
                logView.setText("Root-команда не выполнена (код " + code + ").\n"
                        + "Пропишите прокси вручную в настройках сети: " + value);
            }
        } catch (Exception e) {
            logView.setText("Не удалось применить прокси (нет root/su).\n"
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
            logView.setText("Не удалось открыть настройки: " + e.getMessage());
        }
    }
}
