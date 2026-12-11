[Português](README.md) | **English**

# B.O.A.D.

B.O.A.D. is an Android app for people who want to block adult websites on their phones. It combines domain filtering with a 20-minute waiting period before you can turn protection off. When it’s time to decide, the app shows the message and photos you chose to remind yourself why you enabled protection.

## How it works

- **On-device filtering.** B.O.A.D. uses a local Android VPN to filter DNS queries. It blocks domains and subdomains on the list included in the APK. Google SafeSearch is enabled by default.
- **A pause before turning protection off.** The filter stays active during the waiting period. Afterward, you can keep protection on or turn it off until a date you choose or until you turn it back on manually.
- **Automatic reconnection.** The app tries to restore the filter after a reboot or update if protection was active and Android’s VPN authorization is still valid. It respects any pause you’ve set.

Coverage depends on the included list and which DNS queries reach the filter. Apps that use their own DNS resolver or encrypted DNS can fall outside that coverage. [StevenBlack/hosts list license](app/src/main/assets/licenses/stevenblack.txt)

## Privacy

**Filtering runs on your phone without a B.O.A.D. VPN server.** Your message, up to three photos you choose, and your preferences stay in the app’s local storage. You can use protection without creating an account or sending your browsing history to B.O.A.D.

Allowed DNS queries go to the resolver for your Wi-Fi or mobile connection, which receives the domain names being looked up. Other connections follow the phone’s usual network route. The app contacts GitHub to check for updates and download the APK. You confirm the installation in Android.

## Install on Android

1. Download the APK from the latest stable release. The app requires Android 6.0 or later. [B.O.A.D. releases](https://github.com/B-O-A-D/BOAD-code/releases/latest)
2. Open the APK and confirm the installation. If Android prompts you, allow the source that opened the file to install apps.
3. Open B.O.A.D., write your message, optionally select photos, and turn on protection. Confirm Android’s VPN permission request.

To update from the app, open Settings and tap **Buscar atualização** (Check for updates). The installed version appears at the bottom of the home screen.

## For developers

Forks are welcome. Use **Fork** on GitHub to make your own copy, explore the code, or develop changes on a branch. The app uses Kotlin, Android Views defined in XML, and Android’s native `VpnService`.

Clone your fork and open the project directory.

```text
git clone https://github.com/YOUR-USERNAME/BOAD-code.git
cd BOAD-code
```

Install Git, JDK 17, Android SDK 36, and `platform-tools`. Set `JAVA_HOME` and `ANDROID_HOME`, and add `adb` to your `PATH`. To set the SDK path for this checkout, add `sdk.dir` to a local `local.properties` file.

Build the app and run the unit tests from the checkout root. On Windows, run the command below.

```powershell
.\gradlew.bat test assembleDebug
```

On Linux or macOS, run `bash ./gradlew test assembleDebug`. Start an emulator or connect a test device that has authorized `adb`, then install and open the app.

```text
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ba.protector/.MainActivity
```

If more than one device is connected, select the target with `adb -s SERIAL`. Updating an existing installation requires both APKs to be signed with the same key. If you already use the official release on your phone, test the debug APK on an emulator.

The [VPN recovery test](tests/android/Test-VpnAfterUpdate.ps1) checks that the VPN reconnects in the background and that the internet remains reachable during the update.

João 8:36
