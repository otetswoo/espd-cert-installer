package ru.school.espdcert;

import android.app.Activity;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.ProxyInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.security.KeyChain;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.util.Enumeration;

/**
 * Установщик корневого сертификата ЕСПД (Ростелеком) в пользовательское хранилище CA.
 * Сертификат лежит в assets/ca.root.crt. Установка идёт штатным диалогом Android
 * (KeyChain.createInstallIntent) — пользователь подтверждает его на экране.
 */
public class MainActivity extends Activity implements View.OnClickListener {

    private static final String CERT_ASSET = "ca.root.crt";
    private static final String CERT_NAME = "ESPD Root Rostelecom";
    private static final String CERT_HASH = "487c0fcf";

    private TextView statusView;
    private TextView proxyView;
    private Button installButton;
    private Button settingsButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (24 * d);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setTextSize(26);
        title.setText("Сертификат ЕСПД");
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(18);
        root.addView(statusView);

        proxyView = new TextView(this);
        proxyView.setTextSize(16);
        root.addView(proxyView);

        installButton = new Button(this);
        installButton.setText("Установить сертификат ЕСПД");
        installButton.setOnClickListener(this);
        root.addView(installButton);

        settingsButton = new Button(this);
        settingsButton.setText("Открыть настройки Android");
        settingsButton.setOnClickListener(this);
        root.addView(settingsButton);

        setContentView(root);
    }

    @Override
    public void onClick(View v) {
        if (v == installButton) {
            installCert();
        } else if (v == settingsButton) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception e) {
                proxyView.setText("Настройки не открылись: " + e.getMessage());
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private boolean isInstalled() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                String a = aliases.nextElement();
                if (a != null && a.toLowerCase().contains(CERT_HASH)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return false;
    }

    private void refresh() {
        boolean ok = isInstalled();
        if (ok) {
            statusView.setText("Сертификат ЕСПД установлен.");
            installButton.setEnabled(false);
        } else {
            statusView.setText("Сертификат ЕСПД НЕ установлен.\nНажмите кнопку и подтвердите установку в системном окне.");
            installButton.setEnabled(true);
        }
        proxyView.setText(describeProxy());
    }

    private String describeProxy() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network n = cm.getActiveNetwork();
                if (n != null) {
                    LinkProperties lp = cm.getLinkProperties(n);
                    if (lp != null) {
                        ProxyInfo pi = lp.getHttpProxy();
                        if (pi != null) {
                            return "Прокси: " + pi.getHost() + ":" + pi.getPort();
                        }
                        return "Прокси: не задан";
                    }
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return "";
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
            String pem = new String(bo.toByteArray(), "US-ASCII");
            int a = pem.indexOf("-----BEGIN CERTIFICATE-----");
            int b = pem.indexOf("-----END CERTIFICATE-----");
            if (a < 0 || b < 0) return null;
            String b64 = pem.substring(a + 27, b).replaceAll("\\s", "");
            return Base64.decode(b64, Base64.DEFAULT);
        } catch (Exception e) {
            return null;
        }
    }

    private void installCert() {
        byte[] der = loadCertDer();
        if (der == null) {
            statusView.setText("Ошибка: сертификат не найден внутри APK.");
            return;
        }
        try {
            Intent intent = KeyChain.createInstallIntent();
            intent.putExtra(KeyChain.EXTRA_CERTIFICATE, der);
            intent.putExtra(KeyChain.EXTRA_NAME, CERT_NAME);
            startActivity(intent);
        } catch (Exception e) {
            statusView.setText("Не удалось открыть диалог установки: " + e.getMessage());
        }
    }
}
