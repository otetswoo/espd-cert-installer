package ru.school.espdcert;

import java.security.cert.X509Certificate;

import javax.net.ssl.X509TrustManager;

/** Доверяет любому сертификату — нужен только для чтения цепочки прокси-сервера при диагностике. */
class AcceptAllTrustManager implements X509TrustManager {

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) {
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return new X509Certificate[0];
    }
}
