<p align="center">
  <img src="docs/images/icon.svg" width="128" height="128" alt="ESPD — Internet Access">
</p>

<h1 align="center">ESPD — Internet Access</h1>

<p align="center">
  <b>One app. Certificate, proxy, internet.</b><br>
  Android app for school interactive panels and tablets: installs the ESPD root certificate, suggests the regional proxy and checks the connection.
</p>

<p align="center"><b>English</b> · <a href="README.ru.md">Русский</a></p>

<p align="center">
  <a href="https://github.com/otetswoo/espd-cert-installer/releases/latest"><img src="https://img.shields.io/github/v/release/otetswoo/espd-cert-installer?style=flat-square&label=release" alt="Latest release"></a>
  <a href="https://github.com/otetswoo/espd-cert-installer/releases"><img src="https://img.shields.io/github/downloads/otetswoo/espd-cert-installer/total?style=flat-square&label=downloads" alt="Downloads"></a>
  <a href="https://github.com/otetswoo/espd-cert-installer/actions"><img src="https://img.shields.io/badge/CI-not%20configured-555?style=flat-square" alt="CI: not configured"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 6.0+">
  <img src="https://img.shields.io/badge/API-23--28-555?style=flat-square" alt="API 23–28">
  <img src="https://img.shields.io/badge/APK-32%20KB-555?style=flat-square" alt="APK about 32 KB">
</p>

## Download

<p align="center">
  <a href="https://github.com/otetswoo/espd-cert-installer/releases/latest"><img src="https://img.shields.io/badge/Download%20APK-ff9a3c?style=for-the-badge&logo=android&logoColor=white" alt="Download APK"></a>
</p>

The latest release is [v2.1](https://github.com/otetswoo/espd-cert-installer/releases/tag/v2.1). It brings a refreshed interface, a developer menu (Developer options, ADB over USB and network) and an About dialog with a GitHub link.

- [espd-cert-installer.apk](https://github.com/otetswoo/espd-cert-installer/releases/download/v2.1/espd-cert-installer.apk)
- [SHA256](https://github.com/otetswoo/espd-cert-installer/releases/tag/v2.1): `32b9c476b6a46e0c407180c384fe268dd1aa814cad72c2bd27acacea811c1426`

> [!NOTE]
> v2.1 is signed with a new key. If v2.0 is installed, uninstall it before installing v2.1.

Install over ADB:

```sh
adb install -r espd-cert-installer.apk
```

Or copy the APK to the panel and open it. Then launch **ESPD — Internet Access**:

1. Make sure the ESPD certificate is installed. If it is not, press **Install ESPD certificate** and confirm in the system dialog.
2. Pick a region (or type the proxy address manually), check the proxy and, if needed, enter it in the network settings.
3. Press **Check everything**.

Root and ADB are not required to install the certificate: Android always shows its own confirmation dialog, so two taps on screen are enough.

## What it can do

**🔐 Certificate**
- Checks whether the ESPD root CA is installed by looking for “Social Objects” / “Rostelecom” among trusted CAs, not by a hard-coded hash.
- One button opens the standard Android CA install dialog with the built-in certificate (`ESPD Root Rostelecom`, `assets/ca.root.crt`).
- **Install certificate from file…** — pick any `.crt / .pem / .cer / .der` (PEM or DER) and install it the same way.
- Shows the found ESPD certificates and the total number of trusted CAs.

**🌐 Proxy**
- Shows the current HTTP proxy of the network (`10.0.50.52:3128`, etc.).
- Region reference: 85 subjects of the Russian Federation; choosing a region fills in `10.0.<code>.52:3128`; the region is detected automatically from the current proxy.
- Manual address and port input.

**🩺 Diagnostics**
- **Check proxy**: TCP connect to the proxy → `CONNECT ya.ru:443` → TLS handshake → chain analysis (`ya.ru ← Proxy Social Objects ← CA Root Social Objects`) → checks whether the root CA is in trusted anchors → test HTTP request and response line.
- **Check everything**: certificate + network proxy + connection check in one tap.
- Shows why a check failed in plain text instead of a generic error.

**⚙️ Setup helpers**
- **Apply proxy (if root)** — runs `settings put global http_proxy host:port` through `su` on rooted panels; otherwise tells which value to enter manually.
- **Open network / Android settings** — opens the KTC panel shell settings (`com.ktc.ktcsettings`), or Android Settings as a fallback.

**🧰 Developer menu**
- The **Menu ⋮** button at the top opens a panel with statuses and controls for Developer options, ADB over USB and ADB over network.
- With `WRITE_SECURE_SETTINGS` granted (`adb shell pm grant ru.school.espdcert android.permission.WRITE_SECURE_SETTINGS`), the switches change system settings directly from the app; without it, the matching Android settings screens open. The grant command can be copied from the panel.
- For ADB over network the device IP and a ready-to-copy `adb connect ...` command are shown.

**ℹ️ About**
- The **About** menu contains a small GitHub project link and a copy button for the link (handy for Obtanium).

**💻 Platform**
- Android 6.0+ (API 23), targetSdk 28, built for interactive panels (tested on NextPanel / Nextouch, Android 9).
- No third-party libraries and no root required.
- Without root an app cannot change the system proxy — Android forbids that; the proxy is entered in the network settings (Ethernet/Wi-Fi), while the app suggests the address and verifies the result.
- Regional proxy addresses are reference data (`10.0.<code>.52:3128`); confirm the current settings with Rostelecom (8-800-301-32-31, espd_ce@rt.ru).

## Screenshots

<p align="center">
  <img src="docs/images/main.png" width="440" alt="ESPD — Internet Access: certificate status, region selection and proxy fields">
  <img src="docs/images/check.png" width="440" alt="ESPD — Internet Access: check result with the TLS chain, trusted CA and HTTP 200">
</p>

## Building

Requirements: Android build-tools (`aapt2`, `d8`, `zipalign`, `apksigner`), `android.jar` of API 28 and a JDK.

```sh
BT=/path/to/build-tools/android-14 \
AJ=/path/to/platforms/android-9/android.jar \
./build.sh
```

The script compiles, packages and signs `espd-cert-installer.apk`. The keystore and its password are set by `KS`, `KS_PASS`, `KS_ALIAS` (defaults: `espd.keystore`, `android`, `espd`). For an update that installs over a previous release, keep the same signing key. On JDK 21+ the script passes `-parameters` to `javac`; without it `d8` fails on synthetic constructors of anonymous classes.

## Documentation

- [README in Russian](README.ru.md)
- [Releases](https://github.com/otetswoo/espd-cert-installer/releases) — APK and SHA-256 checksum
- Sources: `src/ru/school/espdcert/` — `MainActivity.java`, `Ui.java`, `DevTools.java`, `NetCheck.java`, `Regions.java`, `AcceptAllTrustManager.java`; certificate: `assets/ca.root.crt`

## Contributing & thanks

Bugs and ideas: [issues](https://github.com/otetswoo/espd-cert-installer/issues). Author and maintainer: Vladimir Kalyuzhin ([otetswoo](https://github.com/otetswoo)).

The certificate belongs to PJSC Rostelecom and is included for installing ESPD access on devices that need it.
