<p align="center">
  <img src="docs/images/icon.svg" width="128" height="128" alt="ЕСПД — доступ в интернет">
</p>

<h1 align="center">ЕСПД — доступ в интернет</h1>

<p align="center">
  <b>Одно приложение: сертификат, прокси, интернет.</b><br>
  Android-приложение для школьных интерактивных панелей и планшетов: ставит корневой сертификат ЕСПД, подсказывает региональный прокси и проверяет подключение.
</p>

<p align="center"><a href="README.md">English</a> · <b>Русский</b></p>

<p align="center">
  <a href="https://github.com/otetswoo/espd-cert-installer/releases/latest"><img src="https://img.shields.io/github/v/release/otetswoo/espd-cert-installer?style=flat-square&label=release" alt="Последний релиз"></a>
  <a href="https://github.com/otetswoo/espd-cert-installer/releases"><img src="https://img.shields.io/github/downloads/otetswoo/espd-cert-installer/total?style=flat-square&label=downloads" alt="Загрузки"></a>
  <a href="https://github.com/otetswoo/espd-cert-installer/actions"><img src="https://img.shields.io/badge/CI-not%20configured-555?style=flat-square" alt="CI: not configured"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 6.0+">
  <img src="https://img.shields.io/badge/API-23--28-555?style=flat-square" alt="API 23–28">
  <img src="https://img.shields.io/badge/APK-32%20KB-555?style=flat-square" alt="APK около 32 КБ">
</p>

## Загрузка

<p align="center">
  <a href="https://github.com/otetswoo/espd-cert-installer/releases/latest"><img src="https://img.shields.io/badge/Скачать%20APK-ff9a3c?style=for-the-badge&logo=android&logoColor=white" alt="Скачать APK"></a>
</p>

Последний релиз — [v2.1](https://github.com/otetswoo/espd-cert-installer/releases/tag/v2.1). В нём обновлённый интерфейс, меню разработчика (режим разработчика, ADB по USB и по сети) и раздел «О программе» со ссылкой на GitHub.

- [espd-cert-installer.apk](https://github.com/otetswoo/espd-cert-installer/releases/download/v2.1/espd-cert-installer.apk)
- [SHA256](https://github.com/otetswoo/espd-cert-installer/releases/tag/v2.1): `32b9c476b6a46e0c407180c384fe268dd1aa814cad72c2bd27acacea811c1426`

> [!NOTE]
> v2.1 подписана новым ключом. Если установлена v2.0, перед установкой v2.1 удалите старую версию.

Установка через ADB:

```sh
adb install -r espd-cert-installer.apk
```

Или скопируйте APK на панель и откройте. Затем запустите **«ЕСПД — доступ в интернет»**:

1. Убедитесь, что сертификат ЕСПД установлен. Если нет — нажмите **«Установить сертификат ЕСПД»** и подтвердите в системном окне.
2. Выберите регион (или введите адрес прокси вручную), проверьте прокси и при необходимости впишите его в настройках сети.
3. Нажмите **«Проверить всё»**.

Root и ADB для установки сертификата не нужны: Android всегда показывает своё окно подтверждения, поэтому достаточно двух касаний на экране.

## Что умеет

**🔐 Сертификат**
- Проверяет, установлен ли корневой CA ЕСПД: ищет среди доверенных сертификаты «Social Objects» / «Rostelecom», а не по жёстко зашитому хешу.
- Кнопкой открывает штатный системный диалог установки с уже подставленным сертификатом (`ESPD Root Rostelecom`, `assets/ca.root.crt`).
- **«Установить сертификат из файла…»** — выбрать любой `.crt / .pem / .cer / .der` (PEM или DER) и установить так же.
- Показывает найденные доверенные CA ЕСПД и общее число доверенных CA.

**🌐 Прокси**
- Показывает текущий HTTP-прокси сети (`10.0.50.52:3128` и т. п.).
- Справочник регионов: 85 субъектов РФ; выбор региона подставляет `10.0.<код>.52:3128`; регион определяется автоматически по текущему прокси.
- Ручной ввод адреса и порта.

**🩺 Диагностика**
- **«Проверить прокси»**: TCP-соединение с прокси → `CONNECT ya.ru:443` → TLS-рукопожатие → разбор цепочки (`ya.ru ← Proxy Social Objects ← CA Root Social Objects`) → проверка, есть ли корневой CA в доверенных → тестовый HTTP-запрос и строка ответа.
- **«Проверить всё»**: сертификат + прокси сети + проверка подключения одним нажатием.
- При ошибке пишет понятную причину, а не общее сообщение.

**⚙️ Помощники настройки**
- **«Применить прокси (если есть root)»** — на панелях с root/su выполняет `settings put global http_proxy host:port`; если root нет — подсказывает, какое значение вписать вручную.
- **«Открыть настройки сети / Android»** — открывает настройки KTC-оболочки (`com.ktc.ktcsettings`), а при её отсутствии — системные настройки Android.

**🧰 Меню разработчика**
- Кнопка «Меню ⋮» вверху экрана открывает панель со статусами и управлением: режим разработчика, ADB по USB, ADB по сети.
- Если приложению выдано `WRITE_SECURE_SETTINGS` (`adb shell pm grant ru.school.espdcert android.permission.WRITE_SECURE_SETTINGS`), переключатели меняют системные настройки прямо из приложения; без разрешения открываются соответствующие экраны настроек Android. Команда для выдачи разрешения копируется из панели.
- Для ADB по сети показывается IP-адрес устройства и готовая команда `adb connect ...` с кнопкой копирования.

**ℹ️ О программе**
- В меню «О программе» — мелкая ссылка на GitHub-страницу проекта и кнопка копирования ссылки (удобно для Obtanium).

**💻 Платформа**
- Android 6.0+ (API 23), targetSdk 28, рассчитано на интерактивные панели (проверено на NextPanel / Nextouch, Android 9).
- Без сторонних библиотек; root не требуется.
- Без root приложение не может само изменить системный прокси — Android это запрещает; прокси вписывается в настройках сети (Ethernet/Wi-Fi), а приложение подсказывает адрес и проверяет результат.
- Адреса прокси по регионам — справочные (`10.0.<код>.52:3128`); актуальные настройки уточняйте у Ростелекома (8-800-301-32-31, espd_ce@rt.ru).

## Скриншоты

<p align="center">
  <img src="docs/images/main.png" width="440" alt="ЕСПД — доступ в интернет: статус сертификата, выбор региона и поля прокси">
  <img src="docs/images/check.png" width="440" alt="ЕСПД — доступ в интернет: результат проверки с TLS-цепочкой, доверенным CA и HTTP 200">
</p>

## Сборка

Нужны Android build-tools (`aapt2`, `d8`, `zipalign`, `apksigner`), `android.jar` платформы API 28 и JDK.

```sh
BT=/path/to/build-tools/android-14 \
AJ=/path/to/platforms/android-9/android.jar \
./build.sh
```

Скрипт собирает, упаковывает и подписывает `espd-cert-installer.apk`. Keystore и его пароль задаются переменными `KS`, `KS_PASS`, `KS_ALIAS` (по умолчанию `espd.keystore`, `android`, `espd`). Для обновления поверх предыдущего выпуска используйте тот же ключ подписи. На JDK 21+ скрипт передаёт `javac` флаг `-parameters`, иначе `d8` падает на синтетических конструкторах анонимных классов.

## Документация

- [README на английском](README.md)
- [Релизы](https://github.com/otetswoo/espd-cert-installer/releases) — APK и контрольная сумма SHA-256
- Исходники: `src/ru/school/espdcert/` — `MainActivity.java`, `Ui.java`, `DevTools.java`, `NetCheck.java`, `Regions.java`, `AcceptAllTrustManager.java`; сертификат: `assets/ca.root.crt`

## Участие и благодарности

Ошибки и предложения: [issues](https://github.com/otetswoo/espd-cert-installer/issues). Автор и сопровождающий: Владимир Калюжин ([otetswoo](https://github.com/otetswoo)).

Сертификат принадлежит ПАО «Ростелеком» и включён в приложение для настройки доступа к ЕСПД на устройствах, которым это нужно.
