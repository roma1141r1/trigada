**English** · [Русский](README.ru.md)

# Trigada · Тригада

**Crew work log for Android 12+ · 0.31 · Java · MIT**

[Website](https://roma1141r1.github.io/trigada/index-en.html) · [User guide](docs/guide.md) · [Privacy](https://roma1141r1.github.io/trigada/privacy-en.html) · [Terms](https://roma1141r1.github.io/trigada/terms-en.html)

Trigada keeps a shared work log at sites with unreliable internet. Each crew member records jobs on their phone. Nearby phones exchange updates over Bluetooth, including records relayed by teammates.

**Languages** — Russian and English. Trigada starts in Russian on Russian-language phones and in English elsewhere. Switch at sign-in or under **Settings → Language**. Crew members can use different languages in the same log. Job descriptions stay in the language used to enter them.

## Features

- Run multiple timers, pause or finish jobs and dictate job titles.
- Assign teammates and let participants edit and resume shared jobs.
- Track rotations, breaks and night work. Review a shift on a timeline.
- Record site visits by well pad number.
- Optionally sync an encrypted copy of the log to a personal Google Drive account.

**Before installing**, use an emulator or a spare device for testing. A local build uses a different signing key. Keep your working installation intact. A Drive copy alone cannot restore access after you lose the device keys.

## Build

Open the repository root in Android Studio. Install JDK 17 and Android SDK Platform 35. The first build needs Google Maven and Maven Central. The wrapper downloads Gradle 8.9 and checks its pinned checksum.

~~~bash
./gradlew :app:assembleDebug
~~~

On Windows run `gradlew.bat :app:assembleDebug`. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`. If Android Studio cannot locate the SDK, set its path in `local.properties`.

Bluetooth works independently of Drive. For cloud sync, enable Google Drive API and register an Android OAuth client for `ru.brigada.field` with your own certificate SHA-1 from `./gradlew :app:signingReport`. The app uses the `drive.appdata` scope. See [Google authorization](https://developer.android.com/identity/authorization).

## Run tests

~~~bash
bash test.sh
~~~

On Linux or WSL, install JDK 17, Bash, curl and sha256sum. The script verifies the JSON library checksum and runs 23 JVM test programs with assertions enabled. The transfer test uses the debug APK if present or generates a temporary fixture. Pass an APK path as the first argument to test another build.

Tests cover language switching, timers, schedules, sync, migration, signatures and cloud data. Local sockets simulate device links and Drive responses are mocked. See the [two-phone checks](docs/guide.md).

## Project layout

| Path | Contents |
| --- | --- |
| [Java sources](app/src/main/java/ru/brigada/work) | UI, translations, log, scheduling and sync |
| [Resources](app/src/main/res) | Icons, app labels, styles and widget |
| [Tests](tests) | JVM tests and Drive API fixtures |
| [Docs](docs) | User guide and architecture |
| [Security](SECURITY.md) | Limitations and private reporting |

## Public build and license

The project code is available under the [MIT license](LICENSE). Retain the copyright and license notices when redistributing. The Gradle Wrapper has its own [Apache 2.0 license](gradle/LICENSE) and [notice](gradle/NOTICE). Dependencies retain their licenses. Third-party trademark rights are excluded.

The public build uses the project icon, an empty crew name and a sample employee ID. Signing keys, credentials and real logs are excluded.
