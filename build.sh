#!/bin/bash
# Сборка APK «Сертификат ЕСПД» (ru.school.espdcert).
#
# Требуется:
#   - Android build-tools (aapt2, d8, zipalign, apksigner)
#   - android.jar платформы API 28
#   - JDK (javac, keytool)
#
# Переменные окружения:
#   BT       каталог build-tools (например .../build-tools/android-14)
#   AJ       путь к android.jar (например .../platforms/android-9/android.jar)
#   KS       путь к keystore (по умолчанию espd.keystore в корне репозитория)
#   KS_PASS  пароль keystore (по умолчанию android)
#   KS_ALIAS псевдоним ключа (по умолчанию espd)
set -e
BT="${BT:?укажите каталог build-tools (BT=...)}"
AJ="${AJ:?укажите путь к android.jar (AJ=...)}"
KS="${KS:-espd.keystore}"
KS_PASS="${KS_PASS:-android}"
KS_ALIAS="${KS_ALIAS:-espd}"
cd "$(dirname "$0")"

rm -rf gen classes dex base.apk unsigned.apk aligned.apk espd-cert-installer.apk
mkdir -p gen classes dex

"$BT/aapt2" link -o base.apk -I "$AJ" --manifest AndroidManifest.xml -A assets --java gen
# -parameters обязателен: иначе javac 21 пишет в синтетические конструкторы
# анонимных классов MethodParameters без имени, и d8 падает с NPE.
javac -source 8 -target 8 -parameters -g:none -bootclasspath "$AJ" -d classes \
    gen/ru/school/espdcert/R.java src/ru/school/espdcert/*.java
"$BT/d8" --lib "$AJ" --min-api 23 --output dex classes/ru/school/espdcert/*.class

cp base.apk unsigned.apk
(cd dex && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 unsigned.apk aligned.apk

if [ ! -f "$KS" ]; then
    keytool -genkeypair -keystore "$KS" -alias "$KS_ALIAS" -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass "$KS_PASS" -keypass "$KS_PASS" \
        -dname "CN=ESPD School, O=School, C=RU"
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
    --out espd-cert-installer.apk aligned.apk
"$BT/apksigner" verify --verbose espd-cert-installer.apk
echo "Готово: $(pwd)/espd-cert-installer.apk"
