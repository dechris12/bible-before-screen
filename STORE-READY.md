# Store checklist — Bible Before Screen

## Builds (made automatically on every push)
- `BibleBeforeScreen.apk` — signed APK for Uptodown / direct download (has in-app updater + optional Accessibility).
- `BibleBeforeScreen-play.aab` — signed bundle for Google Play (no self-updater, no Accessibility, no install permission).
Both target Android 16 (API 36), the current Play requirement for new apps.

## Google Play Console — declarations to fill in
- Privacy policy URL: https://github.com/dechris12/bible-before-screen/blob/main/PRIVACY.md
- Data safety: no data collected or shared; no ads; data not sold.
- Permissions declaration: PACKAGE_USAGE_STATS and SYSTEM_ALERT_WINDOW — core feature is a "digital wellbeing / app lock until you read" tool. Foreground service type "special use": keeps the lock active.
- Provide a short screen-recording showing the in-app disclosure (first-run screen) and each permission explanation.
- Content rating: Everyone. Category: Books & Reference or Lifestyle.
- Pick a unique 'applicationId' you're happy with BEFORE first upload (cannot be changed later): com.havenovax.biblebeforescreen

## Uptodown
- Upload `BibleBeforeScreen.apk`. Keep the same signing key (in the `keys` folder) for every update.

## Malware-safety measures built in
No obfuscation, ads, trackers, dynamic code loading or hidden permissions; minimal permission set; open source; consistent signing key; SHA-256 printed in each GitHub release. Before submitting, upload the APK to virustotal.com — apps that use Usage access + overlay can trigger false positives from some scanners; if so, use each vendor's false-positive form.

## Strict mode and the "official website" notice
- Strict mode (on by default): no emergency unlock, must scroll to the end of the passage, Settings/installer blocked and the lock settings hidden while it's time to read. Direct build also offers Uninstall protection (device administrator).
- The Play build shows a "Get the full version" card linking to the official website release page. Google Play policy discourages steering users to install the app outside Play, so this can cause a rejection or removal. To remove it, delete the `if (!BuildConfig.DIRECT) item { ... }` card in MainActivity.kt.

## Offline Bibles and licensing
KJV and Basic English are bundled into the app at build time; other translations download on demand from the open "thiagobodruk/bible" project (CC BY-NC). The KJV is public domain in most countries, but that data set is non-commercial: if you ever sell the app or run ads, replace it with fully public-domain or licensed text before publishing to stores.
