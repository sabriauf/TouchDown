# TouchDown: Google Play update report (updated 2026-11-29)

All changes are in the Android project, `mobile/android`. Nothing is committed or pushed.

## 1. What Google Play requires now
These come from the official docs at developer.android.com and the Play Console Help.

| Requirement | Status for TouchDown |
|---|---|
| **Target API 36** for new apps and app updates since 31 Aug 2026. The extension ran until 1 Nov 2026. | The app targeted 33. **Now 36.** |
| **16 KB memory page size**: updates are blocked from 1 Feb 2027 if they don't support it. | The only native library in the bundle (`libdatastore_shared_counter.so`, from Firebase/AndroidX) is 16 KB aligned for all ABIs. I checked it in the built AAB. ✅ |
| **Edge-to-edge** is enforced at 35, and the opt-out is ignored at 36. | Handled with `EdgeToEdgeHelper`. ✅ |
| **Predictive back** is on by default at 36. | The app doesn't override `onBackPressed`. ✅ |
| **Large screens**: orientation and resizability locks are ignored. | The app sets no orientation locks. ✅ |
| **Advertising ID declaration**: any app whose manifest has the `AD_ID` permission must declare ad-ID use. | New Firebase versions add it automatically. **I removed it** because the app shows no ads (see 2b). ✅ |
| Billing, photo/video permissions, foreground-service types, exact alarms | Not used by the app. |

## 2. Changes made

### a) Build
- **Build tools:**
  - **AGP** 3.5.3 → **8.13.2**.
  - **Gradle** 5.4.1 → **8.14.3**. I regenerated the wrapper.
  - The build is now Java 17 with the `plugins {}` DSL.
  - Repositories moved to `settings.gradle`, and the dead jcenter and Fabric repositories are gone.
- **SDK levels:** `compileSdk 36`, `targetSdk 36`. **`minSdk` 16 → 23**, because current Firebase and AndroidX require it. Android 5.x devices keep getting the old version from Play.
- **Version:** 47 (1.2.19) is released without shrinking. **48 (1.2.20)** turns on R8 code shrinking and obfuscation (not uploaded yet).
- **AGP 8 requirements:** `namespace`, `buildConfig`/`resValues` build features, flavor `dimension`, `base.archivesName`. Jetifier is off.
- **Dependencies:**
  - **Firebase:** BoM 34.4.0 (messaging, analytics, crashlytics). The Crashlytics plugin is 3.0.6, and google-services is 4.4.4.
  - **Crashlytics:** the old **Fabric Crashlytics SDK is replaced** by Firebase Crashlytics. Fabric shut down in 2020.
  - **Removed:**
    - `easypermissions` 0.2.1: it returns 404 on Maven Central, so the build failed.
    - Unused: `google-api-client`, `google-api-services-calendar`, `play-services-auth`, `firebase-core`.
    - **The YouTube Android Player API jar** (see 2b).
    - **The Facebook SDK** (see 2b).
  - **Updated:**
    - SmartTabLayout 1.7.0 → **2.0.0** (AndroidX).
    - **AndroidX:** appcompat 1.7.1, activity 1.10.1, core 1.16.0, material 1.13.0, constraintlayout 2.2.1, recyclerview 1.4.0.
    - **Others:** Glide 4.16.0, Gson 2.13.2, JUnit 4.13.2.
- **Release signing:**
  - The build reads your upload key from `mobile/android/keystore.properties`, or from the `TOUCHDOWN_UPLOAD_*` environment variables.
  - The template is `keystore.properties.example`.
  - `keystore.properties`, `*.jks` and `*.keystore` are added to `.gitignore`.
  - Without a key, the bundle builds unsigned.

### b) Code
| Fix | Files |
|---|---|
| **Edge-to-edge:** pads screens by the system-bar and cutout insets, and colours the bar areas `colorPrimaryDark` as before. | new `utils/EdgeToEdgeHelper.java`; Main, MatchSummary, ImageView and Splash activities |
| **Menu IDs:** `switch` on `R.id.*` is now `if/else`. Resource IDs aren't constants under AGP 8, so it didn't compile. | `MainActivity` |
| **Notification opened the wrong tab.** Every notification shared PendingIntent request code 0 without `FLAG_UPDATE_CURRENT`. Each now uses its own `data.id` with `FLAG_UPDATE_CURRENT \| FLAG_IMMUTABLE`. | `TouchDownMessagingService` |
| **Tapping a notification while the app was open did nothing**, because `onNewIntent` read the old intent. It now uses `setIntent(intent)` and reads the new extras. | `MainActivity` |
| **Crash when a "sync" or "live" push arrived while the app was closed**, because the static `mHandler` was null. Messages now go through `MainActivity.sendToMainActivity(...)`, which null-checks. The handler is private, uses the main Looper, and is cleared in `onDestroy` (this also fixes the Activity leak). | `MainActivity`, `TouchDownMessagingService`, `ReadSyncJson` |
| **Notifications ignored the Android 13+ permission.** `notify()` is now skipped when notifications are disabled, and a `SecurityException` is caught. | `TouchDownMessagingService` |
| **Push payloads could open any activity or URI scheme.** Now only http(s) URLs and this app's own activities are allowed; anything else opens `MainActivity`. | `TouchDownMessagingService.createIntent` |
| **YouTube player is discontinued.** I removed `PlayerActivity`, its layout and `YouTubeAndroidPlayerApi.jar`. The live icon now opens the stream in the YouTube app, or the browser if YouTube isn't installed. The hard-coded YouTube API key is removed from the code. | `MainActivity`, manifest, `AppConfig`, `strings.xml` |
| **Unencrypted traffic.** The API is now `https://touchdownroyal.com`. I tested that the server returns the same data over HTTPS with a valid certificate, and all image URLs it serves are already https. Cleartext traffic is now blocked app-wide. Facebook and imgur image links are https too. | `app/build.gradle`, `network_security_config.xml`, `AppConfig`, `ImageFragment`, `ImageViewActivity` |
| **Database and network work on the main thread.** The deprecated `AsyncTask` is replaced by an executor that delivers results on the main thread. The sync database lookup and the years query now run off the UI thread. Sync holds the application context, not an Activity. | `SynchronizeData`, `AppHandler`, `MainActivity` |
| **Cursor column lookups:** all DAOs now use `getColumnIndexOrThrow`. This clears 73 lint errors and gives a clear error message instead of a crash at column -1. | `data/*DAO.java` |
| **Ad ID permission:** `AD_ID` and the ad-services permissions are removed with `tools:node="remove"`, and Analytics ad-ID collection is turned off. | `AndroidManifest.xml` |
| **Player positions weren't saved.** When a player's position changed for a match, the change was lost (UNIQUE-constraint errors in the log; team sheets could show stale positions). It's now an insert-or-replace on the table's (player, match) key. Found while testing on a Pixel. | `PlayerPositionDAO` |
| **Release builds logged user data.** Full server requests and responses, including the login POST with email and birthday, and the Facebook profile went to logcat. That logging now runs only in debug builds. | `DownloadManager`, `LoginActivity` |
| **Facebook login removed** (version 46). Logging in sent each user's Facebook ID, name, email, birthday, gender and hometown to the server, which created an account, and that triggers Play's account-deletion requirements. I removed the Profile/login screen, the in-app Facebook gallery and image viewer, the Facebook SDK and its manifest entry. The match summary's 4th tab is now **Photos**, with a button that opens the match's Facebook album in the Facebook app or browser. On upgrade, the app deletes the Facebook user ID and name earlier versions saved, and the old SDK's stored token. | new `MatchPhotosFragment` and `fragment_match_photos.xml`; `MatchSummaryActivity`, `MainActivity`, `TouchDownApplication`, menu, strings, manifest; deleted `LoginActivity`, `ImageFragment`, `ImageViewActivity`, `ImageDAO`, `FBImage` and 7 layouts |
| **Lint errors:** `LinearLayout` orientation set to horizontal, which keeps the same behaviour. The zoom image views extend `AppCompatImageView`. I removed the dead toolbar lookup in MatchSummary and the unneeded `tools:replace` on the Facebook meta-data. | `activity_splash.xml`, `fragment_live.xml`, `ImageViewZoomed`, `ImageViewFullZoomed`, `MatchSummaryActivity`, manifest |

**Checked and found not to be a bug:** the sync timestamp units. The server compares `last_updated` in **milliseconds**, which I tested: a seconds value returns everything, and the current time in ms returns nothing new. The ms value the app saves is therefore correct. The default seconds value just means "sync everything".

## 3. Build and test results
| Task | Result |
|---|---|
| `bundleProductionRelease` and `bundleStagingRelease` | ✅ Pass. **Output: `mobile/android/app/build/outputs/bundle/productionRelease/TouchDown-48-production-release.aab` (signed with the `touchdown` upload key)** |
| `assembleProductionDebug` | ✅ Pass |
| Unit tests in both flavors | ✅ 1/1 pass, but the only test is the template `ExampleUnitTest`. |
| Full `lintProductionRelease` | ✅ **0 errors** (was 80). 154 warnings remain, mostly accessibility labels, RTL and unused resources. |
| Merged manifest | targetSdk 36, minSdk 23, versionCode 48, no `AD_ID`, no Facebook SDK, cleartext blocked |
| 16 KB alignment | ✅ All ABIs |

**On-device test (Pixel 9 Pro XL, Android 17):**
- The signed release APK **installed over the Play Store version 43**, which confirms the `touchdown` key is the app's signing key.
- The app launched without crashes, and sync over HTTPS worked.
- Edge-to-edge looks correct: the blue bars sit behind the status and navigation bars, and no content is covered.
- The notification permission is granted.
- Version 46 (Facebook removed) installed and started without crashes. I couldn't tap through the screens because the phone was locked.

**Still to check by hand on the phone:**
- Edge-to-edge layout on every screen.
- Push notifications and the permission prompt.
- The live-stream button, which now opens YouTube.
- The match summary **Photos** tab, and its "View photos on Facebook" button.
- That the ⋮ menu no longer shows Profile.
- Layout on a tablet.

## 4. Steps you need to do
1. **Sign the bundle with your upload key.** Copy `keystore.properties.example` to `keystore.properties`, fill in the keystore path, alias and passwords, then run this from `mobile/android`:
   `./gradlew bundleProductionRelease`
   Or use Android Studio's *Build → Generate Signed Bundle*. If you've lost the upload key, request an upload key reset in Play Console under *Setup → App signing*.
2. **Play Console declarations:**
   - **Ad ID:** answer "No" (the permission is removed).
   - **Account creation:** "My app does not allow users to create an account", then **No** for logging in with accounts created outside the app.
   - **Data safety:** the app sends a device ID (ANDROID_ID) to your server, and Firebase collects crash and analytics data. It's encrypted in transit. No name, email or other profile data is collected any more.
3. **Restrict or rotate the old YouTube API key.** It's no longer in the code but is still in the public git history. Do this in Google Cloud Console.

## 5. Remaining recommendations (not fixed)
1. **Existing Facebook user records on the server.** Older versions saved users' Facebook ID, name, email, birthday, gender and hometown through `addUsers`. Delete that data on the server, or keep a contact address for deletion requests, since the app no longer uses it.
2. **Dead links.** `www.bradbyexpress.com` (the server's `redirect_url`) and `www.MurcLive.com` (the live-fragment button) don't resolve anymore. Update them in `AppConfig` or on the server, or hide the MurcLive button.
3. **Add real tests.** Cover `ReadSyncJson`, `TimeFormatter` and `AppHandler.getResultString`. The only existing test is the template.
4. **Lint warnings:** 32 images lack content descriptions (accessibility), and there are hard-coded strings and unused resources.

## 6. Version 48: R8 code shrinking (Play warning "DEX code optimization below threshold", fix by Feb 2027)
- `minifyEnabled true` and `shrinkResources true` for release builds.
- New keep rules in `app/proguard-rules.pro`:
  - Gson maps server JSON by field name, so `models.**`, `ReadSyncJson$MetaData` and `SynchronizeData$JsonStatus` keep their names.
  - Enum constants keep their names.
  - Line numbers are kept so Crashlytics traces stay readable.
- Removed outdated Glide/DexGuard rules; Glide, Gson and Firebase ship their own.
- The push-payload activity check now uses the fixed package `lk.rc07.ten_years.touchdown.activities.` instead of reading `R.class`'s package at run time.
- **Result:**
  - The bundle shrank from 9.7 MB to 6.8 MB.
  - 3660 of 3849 classes are obfuscated.
  - The mapping file is inside the AAB, so Play picks it up automatically.
- **Test before release:**
  - sync
  - the match list, match summary tabs and team sheets
  - push notifications

## 7. Version 48: daily trivia push
**How it works:**
- A data push with `"type": "trivia"` still shows the usual text notification (title and message, no picture).
- The app saves the trivia and downloads its picture straight away.
- The next time the app opens, or immediately if it's already open, a popup shows the picture, title and message. It's shown once.
- **Share** opens the Android share sheet with:
  - the picture;
  - the notification title and message;
  - "Get the TouchDown app: <Play Store link>", which is clickable.
- If several trivia arrive before the app is opened, only the newest is shown.

**Payload (data-only push, no `notification` block):**
```json
{
  "type": "trivia",
  "id": "1203",
  "title": "Rugby Trivia",
  "message": "Which year did Royal College first win the Bradby Shield?",
  "image": "https://touchdownroyal.com/trivia/2026-12-03.jpg"
}
```
- `image` must be https.
- Don't use `cover`, because that puts the picture in the notification.
- `id` must be a number. Use a different one each day so notifications don't replace each other.

**Files:**
- New: `utils/TriviaStore`, `utils/TriviaDialog`, `res/layout/dialog_trivia.xml`, `res/xml/file_paths.xml`, `TriviaShareTextTest`.
- Changed: `TouchDownMessagingService`, `MainActivity`, the manifest (FileProvider) and `strings.xml`.

**Not tested yet:** a real trivia push on the phone. adb can't fake an FCM message, so a test push has to be sent from the server.
