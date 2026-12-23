# Grably for Android

The Grably phone app: paste a TikTok, Instagram, Facebook, X or Pinterest link (or share it to
Grably from that app) and the video is saved to the phone's gallery.

It uses the same Grably server as the website (`server/`, deployed on Cloudflare), so the server
must be running and the app must know its address.

## What's inside

- **Home**: link field with Paste, automatic pick-up of a link you just copied, shortcuts that
  open each app so you can copy a link, and the most recent download.
- **Quality picker**: the video's title and thumbnail with every quality the server offers
  (for example MP4 1080p, MP4 720p, MP3 sound only).
- **Downloads**: All / Complete / Failed tabs grouped by day, with progress, play, share,
  try again, cancel and delete.
- **Share to Grably**: in TikTok, Instagram, X and others, tap Share, then Grably. A small popup
  slides up over that app with a Download button (`ui/quick/`), so you never leave it.
- **Quick Settings tile**: after copying a link, swipe down and tap Grably to download it (Settings
  → Add the Grably tile). Android doesn't let apps notice a copied link by themselves while they're
  in the background, so this tap (or opening Grably) is what lets it read the link.
- Downloads keep going in the background with a progress notification, and files are saved to
  `Movies/Grably` (videos) or `Music/Grably` (sound). No storage permission is needed.
- Light and dark mode in Grably's teal on navy, with the website's fonts (Outfit and Inter).
- **Ads** from Google AdMob (see [Ads](#ads-google-admob)).

Built with Kotlin and Jetpack Compose. Android 10 or newer.

## Server address

The app talks to the live Grably site, https://grably-downloader-server.vercel.app, by default
(set in `app/build.gradle.kts`). To use another server:

- **GitHub build**: in the repository go to Settings → Secrets and variables → Actions →
  Variables, and add `GRABLY_API_URL` with the address. Or run the "Android app" workflow by
  hand and type the address in.
- **On your computer**: put `grably.apiBaseUrl=https://…` in `android/gradle.properties`, or
  pass `-Pgrably.apiBaseUrl=https://…` to Gradle.

## Get the APK

Every push that changes `android/` runs the **Android app** workflow on GitHub Actions. Open
the run and download **grably-debug-apk** under Artifacts. Unzip it and install the `.apk` on a
phone (you'll need to allow installing apps from that source).

## Build it yourself

Needs Android Studio (or JDK 17+ and the Android SDK, platform 37).

```bash
cd android
./gradlew testDebugUnitTest      # tests
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
```

On the emulator, a server running on your computer is reachable at `http://10.0.2.2:8000`
(plain HTTP is allowed for that address in debug builds only).

## Ads (Google AdMob)

From version 1.4.0 the app shows Google AdMob ads (Google's "GMA Next-Gen SDK", code in
`app/src/main/java/.../ads/`):

- A banner as wide as the screen at the bottom of **Home** and **Downloads**. None in the private
  folder, the player, Settings or the welcome screen.
- Now and then a **full-screen ad** after the user starts a download: never the first one after
  the app opens, at most once every three minutes, never right after an automatic download (a
  copied or shared link) and never over the notification question.
- **Consent**: at launch the app asks Google's consent service (UMP) whether a consent message is
  needed, shows it if so (the EEA, the UK, Switzerland…), and requests ads only once consent
  allows. **Settings → Ad privacy choices** appears where the law requires a way to change it.

**The IDs** are in `gradle.properties`: `grably.admobAppId` (`ca-app-pub-…~…`, from AdMob → Apps
→ App settings), `grably.admobBannerId` and `grably.admobInterstitialId` (`ca-app-pub-…/…`, from
Apps → Ad units). They aren't secret: they ship inside the app. While they're empty, the build
uses Google's sample IDs, which only show test ads. **Debug builds always use the test ad
units**, because tapping real ads while testing can get an AdMob account suspended. The Android
release workflow refuses to build with empty or sample IDs. `-Pgrably.ads=off` builds the app
without ads (the device tests, store screenshots and demo video use it).

**In AdMob**, besides the app and its two ad units (one Banner, one Interstitial):

- **Privacy & messaging → European regulations**: create and publish a GDPR message for the
  app, or users in the EEA and the UK get no ads at all. Add **US state regulations** too if you
  want the opt-out message for US states.
- **app-ads.txt**: AdMob checks `https://grably-downloader-server.vercel.app/app-ads.txt` (the
  website in the Play listing). It holds `google.com, pub-…, DIRECT, f08c47fec0942fa0` with your
  publisher ID (`public/app-ads.txt`).
- **Blocking controls**: it's worth setting the maximum ad content rating to T (teen) or lower.

**Ads check**: the **Ads check** workflow runs `AdsTest.kt` on an emulator with Google's test
ads (the banner loads and a full-screen ad shows) and commits the screenshots to `ci/ads-check/`.

## Speed (60 to 120 Hz)

- The app asks for the screen's fastest refresh rate (`util/RefreshRate.kt`): 90 or 120 Hz on
  phones that have it, 60 Hz on the others.
- Lists are sorted and grouped off the main thread, and date labels reuse their formatters, so
  scrolling stays inside the frame budget (8.3 ms for 120 Hz).
- A **Baseline Profile** (`app/src/release/generated/baselineProfiles`) lets Android compile the
  start, Home, Downloads, Settings and the share popup ahead of time, for a faster start and
  smoother first scrolls. The `baselineprofile` module makes it and measures cold start and frame
  times with Macrobenchmark; the **Performance** workflow runs both on an emulator and commits the
  profile and `ci/performance/RESULTS.md`. Run it again from the Actions tab after big UI changes.

What the last run measured on the CI emulator (no graphics card, so it draws in software):

- **Cold start:** 3.4 s without the profile, 1.9 s with it (43% less time).
- **Scrolling:** the app's main thread uses about 5 ms of CPU per frame, inside the 8.3 ms
  budget for 120 Hz. The emulator still shows 80 to 170 ms per frame, because its software
  graphics take that long to draw the screen, and the ad banner's WebView is over half of it.
  Phones draw this on the graphics chip, so check the real frame rate on a phone: turn on
  Developer options → *Show refresh rate*, or run `adb shell dumpsys gfxinfo com.grabbly.downloader`
  after scrolling. After release, Play Console → Android vitals shows slow frames from real users.

## Publish on Google Play

Everything for the store listing (texts, the ads, advertising ID and data safety answers, the
foreground service declaration, icon, feature graphic and 8 screenshots) is in
[`store/`](store/LISTING.md).

### 1. Add the upload key to GitHub (once)

Google Play only accepts app bundles signed with your *upload key*. Add these four repository
secrets (Settings → Secrets and variables → Actions → New repository secret):

| Secret | Value |
|---|---|
| `GRABLY_UPLOAD_KEYSTORE_BASE64` | the keystore file, base64-encoded |
| `GRABLY_UPLOAD_KEYSTORE_PASSWORD` | the keystore password |
| `GRABLY_UPLOAD_KEY_ALIAS` | the key's alias |
| `GRABLY_UPLOAD_KEY_PASSWORD` | the key's password (same as the keystore password for PKCS12 keys) |

The older names from when the app was called Grabbly (`GRABBLY_UPLOAD_…`, as in the
`SECRETS-FOR-GITHUB.txt` that came with the key) work too. The key itself keeps its file name
(`grabbly-upload-key.jks`) and alias (`grabbly-upload`): Google Play knows this key, so it never
changes.

The app's ID, `com.grabbly.downloader`, also keeps the double b: Google Play locks an app's ID
once a bundle has been uploaded.

To make a new key yourself instead:

```bash
keytool -genkeypair -keystore grabbly-upload-key.jks -storetype PKCS12 -alias grabbly-upload -keyalg RSA -keysize 4096 -validity 10000
```

```bash
base64 -w0 grabbly-upload-key.jks > grabbly-upload-key.base64.txt
```

Keep the key and its password somewhere safe and never commit them. With Play App Signing,
Google keeps the real app signing key, so a lost upload key can be reset through Play support.

### 2. Get the bundle

Run the **Android release** workflow from the Actions tab with a version code higher than every
one uploaded to Play so far. It signs the bundle with the upload key, checks the signature
against Google Play's upload certificate (`ci/play-upload-certificate.pem`), and commits
`android/release/Grably-<version>.aab` (for Play) and `public/download/Grably-<version>.apk`
(for the website's download button; the main README has the steps to put it on the page).

If the key file in the secrets is an older copy from before its certificate was renamed
"Grabbly", the workflow puts Play's certificate back on it. A different key is refused.

The **Android app** workflow also builds a bundle on every change (artifact **grably-release**,
version code 100 + the run number), signed when the secrets are there.

### 3. Upload

In [Play Console](https://play.google.com/console), create the app, fill in the store listing
and the App content forms from `store/LISTING.md`, then upload `app-release.aab` to a testing
track first (internal testing is quickest), and to Production when you're happy.

### Store screenshots

`store/screenshots/raw/` are taken from the real app on an emulator by the **Store
screenshots** workflow (`app/src/androidTest/.../ScreenshotTest.kt`); run it again after
changing the app's look. `store/screenshots/phone/` are the same images with captions, made
by `store/make_store_graphics.py`.
