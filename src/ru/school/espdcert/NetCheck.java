package ru.school.espdcert;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Enumeration;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;

/**
 * Проверка доступа в интернет: напрямую или через HTTP-прокси (CONNECT + TLS).
 * Доверие к сертификату не проверяется (AcceptAllTrustManager) — только
 * читается цепочка, а наличие корня ищется в AndroidCAStore.
 */
public final class NetCheck {

    public static final String TEST_HOST = "ya.ru";
    public static final int TEST_PORT = 443;

    private NetCheck() {
    }

    /**
     * @param proxyHost адрес прокси или null/"" — проверка напрямую
     * @param proxyPort порт прокси
     */
    public static String check(String proxyHost, int proxyPort) {
        StringBuilder sb = new StringBuilder();
        Socket raw = null;
        SSLSocket ssl = null;

        try {
            Socket s = new Socket();
            boolean useProxy = proxyHost != null && proxyHost.length() > 0;

            if (useProxy) {
                s.connect(new InetSocketAddress(proxyHost, proxyPort), 5000);
                sb.append("Прокси ").append(proxyHost).append(":").append(proxyPort).append(" — доступен.\n");

                OutputStream os = s.getOutputStream();
                String req = "CONNECT " + TEST_HOST + ":" + TEST_PORT + " HTTP/1.1\r\nHost: "
                        + TEST_HOST + ":" + TEST_PORT + "\r\n\r\n";
                os.write(req.getBytes("US-ASCII"));
                os.flush();

                BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "US-ASCII"));
                String status = br.readLine();
                sb.append("CONNECT: ").append(status == null ? "нет ответа" : status).append("\n");
                if (status == null || !status.contains(" 200")) {
                    sb.append("ИТОГ: прокси не разрешил туннель до ").append(TEST_HOST).append(":443.\n");
                    return sb.toString();
                }
            } else {
                s.connect(new InetSocketAddress(TEST_HOST, TEST_PORT), 5000);
                sb.append("Прямое подключение к ").append(TEST_HOST).append(":443 установлено.\n");
            }
            raw = s;

            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, new TrustManager[]{new AcceptAllTrustManager()}, null);
            ssl = (SSLSocket) sc.getSocketFactory().createSocket(raw, TEST_HOST, TEST_PORT, true);
            ssl.setSoTimeout(7000);
            ssl.startHandshake();
            sb.append("TLS-рукопожатие выполнено.\n");

            Certificate[] chain = ssl.getSession().getPeerCertificates();
            if (chain.length > 0 && chain[0] instanceof X509Certificate) {
                X509Certificate leaf = (X509Certificate) chain[0];
                sb.append("Сертификат сайта: ").append(leaf.getSubjectDN().getName()).append("\n");
                sb.append("Издатель: ").append(leaf.getIssuerDN().getName()).append("\n");
                StringBuilder ch = new StringBuilder();
                for (int i = 0; i < chain.length; i++) {
                    if (chain[i] instanceof X509Certificate) {
                        if (i > 0) ch.append(" <- ");
                        ch.append(cnOf((X509Certificate) chain[i]));
                    }
                }
                sb.append("Цепочка: ").append(ch).append("\n");
                String anchor = trustedAnchor(chain);
                if (anchor != null) {
                    sb.append("Корневой CA есть в доверенных: ДА (").append(anchor).append(")\n");
                } else {
                    sb.append("Корневой CA есть в доверенных: НЕТ\n");
                }
            }

            OutputStream os2 = ssl.getOutputStream();
            os2.write(("GET / HTTP/1.1\r\nHost: " + TEST_HOST + "\r\nConnection: close\r\n\r\n")
                    .getBytes("US-ASCII"));
            os2.flush();
            BufferedReader br2 = new BufferedReader(new InputStreamReader(ssl.getInputStream(), "US-ASCII"));
            String line = br2.readLine();
            if (line != null) {
                sb.append("Ответ сервера: ").append(line).append("\n");
            }
            sb.append("ИТОГ: интернет работает.\n");
        } catch (Exception e) {
            sb.append("ОШИБКА: ").append(e.getClass().getSimpleName());
            if (e.getMessage() != null) sb.append(": ").append(e.getMessage());
            sb.append("\nИТОГ: соединение не работает.\n");
        } finally {
            try {
                if (ssl != null) ssl.close();
            } catch (Exception e) {
            }
            try {
                if (raw != null) raw.close();
            } catch (Exception e) {
            }
        }
        return sb.toString();
    }

    /** Короткое имя сертификата (CN). */
    private static String cnOf(X509Certificate x) {
        String dn = x.getSubjectDN().getName();
        String[] parts = dn.split(",");
        for (int i = 0; i < parts.length; i++) {
            String t = parts[i].trim();
            if (t.startsWith("CN=")) return t.substring(3);
        }
        return dn;
    }

    /** Доверенные CA из AndroidCAStore: subject DN -> alias. */
    private static java.util.Map<String, String> trustedSubjects() {
        java.util.Map<String, String> map = new java.util.HashMap<String, String>();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            Enumeration<String> en = ks.aliases();
            while (en.hasMoreElements()) {
                String a = en.nextElement();
                Certificate c = ks.getCertificate(a);
                if (c instanceof X509Certificate) {
                    X509Certificate x = (X509Certificate) c;
                    map.put(x.getSubjectX500Principal().getName(), a);
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return map;
    }

    /**
     * Ищет в цепочке (от корня к листу) сертификат, который есть среди доверенных CA.
     * Возвращает описание найденного доверенного CA или null.
     */
    private static String trustedAnchor(Certificate[] chain) {
        java.util.Map<String, String> trusted = trustedSubjects();
        for (int i = chain.length - 1; i >= 0; i--) {
            if (!(chain[i] instanceof X509Certificate)) continue;
            X509Certificate x = (X509Certificate) chain[i];
            String subj = x.getSubjectX500Principal().getName();
            if (trusted.containsKey(subj)) {
                return subj + " [" + trusted.get(subj) + "]";
            }
            String iss = x.getIssuerX500Principal().getName();
            if (trusted.containsKey(iss)) {
                return iss + " [" + trusted.get(iss) + "]";
            }
        }
        return null;
    }

    /** Ищет в доверенных CA сертификаты ЕСПД (Ростелеком / Social Objects). */
    public static String certReport() {
        StringBuilder sb = new StringBuilder();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            Enumeration<String> en = ks.aliases();
            int total = 0;
            int espd = 0;
            StringBuilder names = new StringBuilder();
            while (en.hasMoreElements()) {
                String a = en.nextElement();
                Certificate c = ks.getCertificate(a);
                if (!(c instanceof X509Certificate)) continue;
                total++;
                X509Certificate x = (X509Certificate) c;
                String subj = x.getSubjectX500Principal().getName();
                if (subj.contains("Social Objects") || subj.contains("Rostelecom")) {
                    espd++;
                    names.append("  ").append(a).append(" — ").append(subj).append("\n");
                }
            }
            if (espd > 0) {
                sb.append("Сертификат ЕСПД (Ростелеком): УСТАНОВЛЕН\n");
                sb.append(names);
            } else {
                sb.append("Сертификат ЕСПД (Ростелеком): НЕ УСТАНОВЛЕН\n");
            }
            sb.append("Всего доверенных CA: ").append(total).append("\n");
        } catch (Exception e) {
            sb.append("Не удалось прочитать хранилище CA: ").append(e).append("\n");
        }
        return sb.toString();
    }

    /** Короткий статус: установлен ли сертификат ЕСПД. */
    public static boolean isEspdCertInstalled() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            Enumeration<String> en = ks.aliases();
            while (en.hasMoreElements()) {
                String a = en.nextElement();
                Certificate c = ks.getCertificate(a);
                if (c instanceof X509Certificate) {
                    String subj = ((X509Certificate) c).getSubjectX500Principal().getName();
                    if (subj.contains("Social Objects") || subj.contains("Rostelecom")) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return false;
    }
}
