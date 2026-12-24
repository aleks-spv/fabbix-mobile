<img src="screenshots/logo.svg" width="112" alt="Fabbix Mobile logo">

# Fabbix Mobile

Free and open-source Android client for [Zabbix](https://www.zabbix.com/) monitoring servers. A mobile-friendly alternative to IntelliTrend Mobile for Zabbix and Tabbix.

## Features

- **Multi-server support** — add and switch between multiple Zabbix servers
- **Secure credential storage** — passwords stored via Android Keystore (EncryptedSharedPreferences), never in plain text
- **Per-server SSL bypass** — toggle SSL certificate verification for each server independently
- **Overview dashboard** — summary of problems by severity and host availability at a glance
- **Works on a bad connection** — every screen opens from a local cache, and fresh data replaces it when it arrives
- **Problems** — severity color-coding and filter, search, pull-to-refresh, problem details, acknowledging
- **Hosts** — availability, interfaces (IP/DNS), templates, macros and proxy; tap any line to copy it
- **Auto-refresh** — every 30s / 1m / 5m while the app is open, about every 15 minutes in the background
- **DISASTER notifications** — alerts for unacknowledged Disaster-level problems, also when the app is closed
- **Update notifications** — once a day the app asks GitHub for the latest release and tells you about each new version once
- **Server export/import** — backup and restore server configurations (passwords excluded for security)
- **Dark & Light themes** — Material 3 Expressive, with optional colors from the wallpaper
- **Animated splash screen**
- **English and Russian** — follows the phone, or pick one in Settings on Android 13 and newer
- **Localization** — English and Russian

## Screenshots

<p>
  <img src="screenshots/01_overview.png" width="200" alt="Overview: problems by severity and host availability">
  <img src="screenshots/02_problems.png" width="200" alt="Problem list with search and severity filter">
  <img src="screenshots/03_host.png" width="200" alt="Host details with addresses and templates">
  <img src="screenshots/04_overview_dark.png" width="200" alt="Overview in the dark theme">
</p>

## Tech Stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 Expressive |
| Navigation | Navigation 3 |
| DI | Hilt |
| Networking | Retrofit + OkHttp + kotlinx.serialization |
| Local DB and cache | Room |
| Preferences | DataStore + EncryptedSharedPreferences |
| Background work | WorkManager |
| Min SDK | 26 (Android 8.0) |
| Target SDK | 36 |

## Building

```bash
git clone https://github.com/aleks-spv/fabbix-mobile.git
cd fabbix-mobile
./gradlew assembleDebug
```

Needs JDK 21 and the Android SDK. The APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

Run the tests with `./gradlew testDebugUnitTest`.

## Releases

Signed APKs are on the [Releases](https://github.com/aleks-spv/fabbix-mobile/releases) page. A newer one installs over the older one and keeps your servers.

Version 1.0.0 was signed with a debug key, so it has to be removed once before installing 1.1.0 or later. Export your servers first.

To publish a version, push a tag:

```bash
git tag v1.2.0
git push origin v1.2.0
```

GitHub Actions runs the tests and lint, builds and signs the APK with the version from the tag, and publishes the release. It needs two repository secrets: `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.

## Architecture

Screens read only the Room cache. A sync downloads from Zabbix into the cache, and the screens update from there.

```text
com.fabbixmb.app/
├── data/
│   ├── local/          # Room DB with the cache, SecurePreferences, AppPreferences
│   ├── remote/         # ZabbixRemote (API calls, re-login), ZabbixApiClientFactory
│   ├── repository/     # ZabbixRepositoryImpl, ServerRepositoryImpl
│   └── worker/         # SyncWorker (background sync, alerts), UpdateWorker (new versions)
├── di/                 # Hilt module
├── domain/
│   ├── model/          # Problem, Host, Severity
│   └── repository/     # Repository interfaces
├── navigation/         # AppNavigation
├── presentation/
│   ├── common/         # SyncedContent, CopyRow and other shared parts
│   ├── hosts/          # HostsScreen, HostsViewModel
│   ├── login/          # LoginScreen, LoginViewModel
│   ├── main/           # MainScreen (tabs, server switcher), MainViewModel
│   ├── overview/       # OverviewScreen, OverviewViewModel
│   ├── problems/       # ProblemsScreen, ProblemsViewModel
│   ├── servers/        # ServerListScreen, EditServerScreen
│   └── settings/       # SettingsScreen, SettingsViewModel
└── theme/              # Color, ColorSchemes, Theme
```

## Zabbix API Compatibility
The app uses the Zabbix JSON-RPC API (`/api_jsonrpc.php`) and adapts its requests to the server version. Supported: Zabbix 6.0 LTS and newer.

The server address must use `https://`. For a self-signed certificate turn on "Ignore SSL" for that server.

## License
This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
