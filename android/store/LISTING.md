# Google Play store listing for Grably

Everything Play Console asks for, ready to paste. Graphics are in this folder:

| What Play Console asks for | File | Size |
|---|---|---|
| App icon | `graphics/icon-512.png` | 512 × 512 PNG |
| Promo video (upload to YouTube, paste the link) | `promo/grably-promo.mp4` | 1920 × 1080, 15 s |
| Feature graphic | `graphics/feature-graphic.png` | 1024 × 500 PNG, no transparency |
| Phone screenshots (13 to choose from) | `screenshots/phone/01-…13-….png` | 1080 × 1920 PNG |
| Plain screenshots, if you prefer them without captions | `screenshots/raw/` | 1080 × 1920 PNG |

Play shows 2 to 8 phone screenshots. There are 13 here; the 8 marked ★ below are the recommended set, in this order.

The app's ID on Google Play is `com.grabbly.downloader`, from when the app was called Grabbly.
Play locks an app's ID after the first upload, so it keeps the double b. Nobody sees it except in
the store's web address (play.google.com/store/apps/details?id=com.grabbly.downloader).

## Release notes ("What's new")

For version 1.4.0 (share popup, 120 Hz, ads), 500 characters max:

```
Download without leaving the app, and a smoother Grably:
• Share → Grably now pops up a small Download button over TikTok, Instagram and the rest
• New Quick Settings tile: copy a link, swipe down, tap Grably
• Smoother scrolling at 90 and 120 Hz on phones that have it, and a faster start
• Grably stays free thanks to ads from Google: a small banner, and now and then a full-screen ad after a download
• In the EEA and the UK, choose how Google may use your data in Settings → Ad privacy choices
```

For version 1.3.1 (the rename back to Grably):

```
Grabbly is now Grably! Same app, new name.
• New downloads are saved in the Grably folders: Movies/Grably, Pictures/Grably and Music/Grably
• Your earlier downloads, private folder and settings are all kept
```

## Main store listing

**App name** (30 characters max)

```
Grably: Video Saver
```

**Short description** (80 characters max)

```
Save videos and photos from your favorite apps. Free, fast and no sign-up.
```

**Full description** (4,000 characters max)

```
Grably saves videos and photos to your phone in a couple of taps. Copy a post's link, open Grably, and pick the quality you want. It lands in your gallery, ready to watch offline or share.

HOW IT WORKS
• In TikTok, Instagram or another app, tap Share and pick Grably: a small Download button pops up right there, so you never leave the app
• Or copy the link and open Grably, or tap the Grably tile in Quick Settings
• Grably finds the video and shows the qualities available
• Choose MP4 in up to 1080p, or save just the sound as MP3
• Save photos and whole albums too
• Paste several links at once and Grably downloads them one after another
• Find everything in Downloads, or in your phone's Gallery

WHY GRABLY
• Free, with no account and no sign-up
• Built-in player: watch videos and view photos right in the app
• Private folder: hide downloads from your gallery, opened with your fingerprint or phone PIN
• Copy a post's caption and hashtags in one tap
• Set your favorite quality once, or download copied links automatically
• Downloads keep going in the background, with a progress notification
• Saved straight to your gallery: Movies/Grably (videos), Pictures/Grably (photos) and Music/Grably (sound)
• Your download list stays on your phone
• Smooth on fast screens: scrolls at 90 and 120 Hz where your phone has it
• Light and dark mode
• No storage permission needed

SUPPORTED LINKS
Videos: public links from TikTok, Instagram, Facebook, X, Pinterest, Twitch (clips and past streams) and Tumblr.
Photos and albums: public posts from Instagram and X.

PLEASE NOTE
Only download videos and photos you own or have permission to save, and respect the rights of creators. Private posts and posts that need a login can't be downloaded.

Grably is an independent app and isn't affiliated with, endorsed by or sponsored by any of the sites it works with. All trademarks belong to their owners.
```

**Screenshot captions** (already on the framed screenshots; ★ = recommended 8)

1. ★ Save videos from your favorite apps (01-welcome)
2. ★ Paste a link. That's it. (02-home)
3. Links are recognised instantly (03-link-found)
4. ★ Pick the quality you want (04-quality)
5. ★ Save photos and whole albums (05-album)
6. ★ All your downloads in one place (06-downloads)
7. ★ Watch and view right in the app (07-player)
8. Paste many links at once (08-batch)
9. Set your quality once (09-settings)
10. Easy on the eyes in dark mode (10-home-dark)
11. Or save just the sound as MP3 (11-quality-dark)
12. ★ Hide videos in a private folder (12-private-dark)
13. ★ Share a link. Download in one tap. (13-share-popup)

## Store settings

- **App category:** Video Players & Editors (or Tools)
- **Contact email:** your support email (required)
- **Website:** https://grably-downloader-server.vercel.app
- **Privacy policy:** https://grably-downloader-server.vercel.app/privacy

## App content (Policy section in Play Console)

- **Ads:** **Yes, my app contains ads** (from version 1.4.0, Google AdMob). Play then shows
  "Contains ads" on the listing.
- **Advertising ID:** **Yes**, the app uses an advertising ID (the AdMob SDK adds the
  `com.google.android.gms.permission.AD_ID` permission). Purposes: tick **Advertising or
  marketing**, **Analytics** and **Fraud prevention, security, and compliance**. Play blocks the
  release if this answer is still No.
- **App access:** All functionality is available without special access (no login).
- **Content rating:** fill in the questionnaire as a utility app. No violence, sexual content,
  gambling or user-to-user communication. Users can't share content with each other in the app.
- **Target audience:** 18 and over is the safest choice (13 and over also works). Don't include
  children: a downloader app for under-13s brings extra Families policy requirements.
- **News app:** No.
- **Government app:** No.
- **Financial features:** None.
- **Health:** None.

### Data safety form

The app has no analytics of its own and no account. What leaves the phone is the video link the
user enters (sent to the Grably server to look up and download the video) and, from version 1.4.0,
what Google's ads SDK (AdMob) collects. Google lists the SDK's data in "Google Mobile Ads SDK:
Google Play data disclosure" (developers.google.com/admob/android/privacy/play-data-disclosure);
the answers below follow it. Update the form before sending 1.4.0 for review.

- Does your app collect or share any of the required user data types? **Yes**
- Is all of the user data collected by your app encrypted in transit? **Yes** (HTTPS and TLS)
- Do you provide a way for users to request that their data is deleted? **No** (the Grably server
  keeps no user records, only short-lived error logs; the download list is only on the phone and can be cleared in the
  app; the advertising ID can be reset or deleted in the phone's settings)

| Data type | Collected | Shared | Processed ephemerally | Required? | Purposes |
|---|---|---|---|---|---|
| App activity → **Other user-generated content** (the video links) | Yes | No | No | Required | App functionality |
| Location → **Approximate location** (from the IP address, by the ads SDK) | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security, and compliance |
| App activity → **App interactions** (ad views and taps, app launches, by the ads SDK) | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security, and compliance |
| App info and performance → **Crash logs** and **Diagnostics** (by the ads SDK) | Yes | Yes | No | Required | Analytics; Fraud prevention, security, and compliance |
| Device or other IDs → **Device or other IDs** (advertising ID, app set ID) | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security, and compliance |

"Shared" is Yes for the ads data because it goes to Google as a third party for advertising.
The video links aren't "processed ephemerally": when a lookup or download fails, the server writes the
link to its error log (the privacy policy says so too).

### Foreground service declaration

Play Console blocks a release with "You must let us know whether your app uses any Foreground
Service permissions" until this is filled in (**App content → Foreground service permissions**,
or **Go to declaration** on the release page). The app uses a foreground service of type
**dataSync** so downloads continue when the user leaves the app.

- Under **Data sync → Network processing**, tick **Other** (the form has no "download" option;
  the other choices are backing up/restoring, media transcoding and importing/exporting).
- Description of the task:

```
User-initiated file download: when the user taps Download, the app downloads the video or photo they chose from our server and saves it to the gallery, with a progress notification. It stops as soon as the file is saved.
```

- What happens if the task is deferred or interrupted, if asked:

```
The user would not get the file they asked for and would have to start the download again.
```

- Video link (the form asks only for this once **Other** is ticked):

```
https://grably-downloader-server.vercel.app/download/grably-background-download.mp4
```

  It is a captioned recording of the real app on an emulator: the user pastes a link, picks a
  quality, leaves the app, and the progress notification runs until the file is saved. To make
  it again, run the "Demo video" workflow, then `store/promo/background_download_video.py`.
  If the form doesn't accept this address, upload the same file to YouTube as Unlisted and
  paste that link.

Play Console also warns that the bundle "contains native code, and you've not uploaded debug
symbols". That is about libandroidx.graphics.path.so, a small library from Google's Compose
toolkit that ships without symbols; `debugSymbolLevel` has nothing to extract from it. The
warning doesn't block a release and can be ignored.

### Permissions the app uses

| Permission | Why |
|---|---|
| Internet, network state | Look up and download videos |
| Notifications | Download progress and "saved" messages (asked on the first download) |
| Foreground service (data sync) | Keep a download going in the background |
| Wake lock, run at startup | Added by Android's WorkManager library, so queued downloads resume after a restart |
| Advertising ID (`AD_ID`) | Added by Google's ads SDK (AdMob) to choose and measure ads; users can reset or delete the ID in the phone's settings |
| Basic phone state (`READ_BASIC_PHONE_STATE`) | Added by Google's ads SDK; a normal permission with no prompt (no phone number or call access) |
| Biometric (fingerprint or face) | Opens the private folder with the phone's own screen lock; Grably never sees it |

No storage, camera, location, contacts or "all apps" permissions.

## Before you submit: policy risk

Google Play removes apps that help people download content without the owner's permission,
and video downloaders for social apps are often rejected or later suspended, especially if
the listing uses other companies' names or logos prominently. To lower the risk:

- Keep platform names out of the app name, short description and graphics (as above).
- Keep the "only download videos you own or have permission to save" notice (it's in the app
  and the description).
- Have a plan B: you can also offer the APK on your website, or use another store (for example
  Samsung Galaxy Store, Amazon Appstore or APKPure).
