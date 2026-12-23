# Releasing PulseDeck to Google Play

PulseDeck by Wise Wallet Wares is a workout timer first, with running as an optional mode. This guide covers everything needed to ship the phone app and the Wear OS app.

## 1. One-time setup

### Upload key

Create an upload keystore on your own computer and keep it somewhere safe. Never commit it.

```bash
keytool -genkeypair -v -keystore pulsedeck-upload.jks -alias pulsedeck -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 pulsedeck-upload.jks > pulsedeck-upload.b64   # macOS: base64 -i pulsedeck-upload.jks
```

In GitHub, open the repo, then Settings, Secrets and variables, Actions, and add:

| Secret | Value |
| --- | --- |
| `PULSEDECK_KEYSTORE_BASE64` | Contents of `pulsedeck-upload.b64` |
| `PULSEDECK_KEYSTORE_PASSWORD` | Keystore password |
| `PULSEDECK_KEY_ALIAS` | `pulsedeck` |
| `PULSEDECK_KEY_PASSWORD` | Key password |

Turn on **Play App Signing** when you create the app in Play Console (it's the default). Google keeps the app signing key; your keystore is only the upload key.

### Play Console

1. Create the app: name "PulseDeck: HIIT Interval Timer", category Health & Fitness, free with in-app purchases.
2. **In-app product:** Monetize, Products, In-app products. Create `pulsedeck_pro`, name "PulseDeck Pro", and set the price (suggested: $4.99 US). Activate it.
3. **Privacy policy:** upload `docs/web/privacy-policy.html` and `docs/web/terms.html` to a public URL (for example on the Wise Wallet Wares site) and paste the privacy URL in App content. The repository is private, so a GitHub link won't work. If the site adds analytics or ads to those pages, the site needs its own cookie consent for EU and UK visitors.
4. **Data safety:** see the answers below.
5. **Health Connect:** App content, Health apps declaration. PulseDeck writes exercise, distance and active calories, and reads heart rate. Justification: "Logs the user's interval workouts to Health Connect and shows their average heart rate in the in-app workout log."
6. **Foreground service declaration:** App content, Foreground service permissions. Type `specialUse` (a user-started interval timer that must keep counting and cueing with the screen off) and `location` (only while a user-started outdoor distance workout runs, to measure distance). Attach a short screen recording of starting a workout and turning the screen off.
7. **Location permission:** only used while an outdoor (GPS) distance workout runs; never in the background without a visible notification.
8. **Contact details and trader status:** add a support email you read, because the app, the terms and the privacy policy all send people to it. Declare whether you are a trader. Selling Pro as a business points to yes, and Google then shows your contact details on the store page. For an individual account that includes your address and phone number. Existing accounts must declare by February 1, 2027.
9. **Target audience:** choose 16 and over, to match the privacy policy.
10. **Wear OS:** In Setup, Advanced settings, Form factors, add Wear OS. Upload the wear bundle to the Wear OS track. Screenshots must be round (384×384 or larger).

## 2. Each release

1. Bump `versionName` in `app/build.gradle.kts` and `wear/build.gradle.kts`.
2. In GitHub, open Actions, pick **Release bundles**, and click **Run workflow**.
3. Download the `pulsedeck-release-bundles` artifact. It holds the phone `.aab`, the watch `.aab` and the R8 `mapping.txt`.
4. Upload the phone bundle to the phone track and the watch bundle to the Wear OS track. Upload `mapping.txt` so crash stack traces are readable.
5. Start with **Internal testing**, then closed testing (Play requires 12 testers for 14 days on new personal developer accounts), then production.

Version codes come from the workflow run number. The watch build adds 1,000,000 so the two never clash.

## 3. Crash reporting

PulseDeck uses **Android vitals** in Play Console for crashes and ANRs. It needs no SDK, no Firebase project and no extra data collection, so the privacy policy's "no analytics" promise stays true. Upload `mapping.txt` with every release so traces are readable.

If you later want real-time alerts, Firebase Crashlytics can be added. It needs a Firebase project (`google-services.json`) and changes to the privacy policy and Data safety form.

## 4. Data safety answers

| Question | Answer |
| --- | --- |
| Does the app collect or share user data? | No data is collected or shared, as Google defines those words. Workouts are processed on the device. Phone and watch sync is end-to-end encrypted by Google, and Health Connect, Share and exports happen only when the user starts them. Check this against the current form before you submit. |
| Health and fitness | Processed on device only. Written to or read from Health Connect only when the user turns syncing on. |
| Location | Used on device only, during outdoor distance workouts. Not stored, not sent. |
| Data encrypted in transit | Phone and watch sync is encrypted by Google Play services. PulseDeck sends nothing else itself. |
| Can users request deletion? | Yes: delete one entry or the whole log in the app, or uninstall. |

Play Billing purchases are handled by Google Play, not by PulseDeck.

## 5. Pre-launch checklist

- [ ] A lawyer has reviewed the privacy policy and terms.
- [ ] Your business name, address and support email are added to both documents, if your lawyer says the law where you sell needs them there.
- [ ] The name "PulseDeck" is cleared. A Garmin data field with the same name, for sharing heart rate in gym classes, came out in July 2026.
- [ ] Store screenshots come from the real app.
- [ ] Bluetooth keyboard: reach and use every control on each screen, and check that you can see which one has focus.
- [ ] Settings, Your data, Delete workout log empties the log, and Health Connect too when sync is on.

- [ ] Run a workout with the screen off on a real phone; check the notification controls.
- [ ] Outdoor GPS workout: permission prompt, distance counts, rounds are added.
- [ ] Buy Pro with a license tester account; restore on a second device.
- [ ] Health Connect: turn on sync, finish a workout, check it in Health Connect.
- [ ] Heart rate strap: pair, run a workout, check the average in the log.
- [ ] Watch: install, run Quick Tabata, check it appears in the phone log.
- [ ] TalkBack: start a workout and listen; phase changes are announced, the countdown isn't read every second.
- [ ] Largest font size and display size: home, builder, workout and finish screens all fit.
- [ ] Widget and Quick Settings tile start Quick Tabata.
- [ ] Backup file restores on a fresh install.
