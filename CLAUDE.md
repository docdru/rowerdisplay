# Working on Rower Display

Read this before changing anything. The owner builds this app with AI only and reviews on a phone.

## Rules of the workflow

- **CI is the only builder.** AI sessions may not be able to reach Google's Maven repository, so do not assume a local Gradle build works. Push and read the CI results instead.
- **One milestone or fix = one branch = one pull request.** Never push to `main` directly.
- A pull request is ready only when CI is green. Read the failing step's log, fix, push again.
- Every pull request description says what changed, what the owner should look at (screenshots, APK) and anything to test on the real rower.
- Keep the app simple. When unsure whether a feature is wanted, ask the owner rather than adding it.

## Milestones

| | Scope |
|---|---|
| M0 | Skeleton, CI, licence, this file |
| M1 | Rower data model, metric list, FTMS parser with tests from recorded bytes, simulated rower |
| M2 | Real screen with simulated data: goal disc and bar (incl. past-goal state), two value slots, graph band; phone and tablet screenshots |
| M3 | Bluetooth: scan, connect, auto-reconnect, auto start and pause, keep screen on, sound and vibration at the goal |
| M4 | Start screen (time or distance goal) and settings (slot values, target bands) |
| UX 1 | Wall-clock disc, fixed graph range, narrow thousands gap, resistance level, session summary |
| M5 | Signed release APK on GitHub Releases from a version tag |
| M6 | Heart rate |
| M7 | Recorded sessions, compare against a past session in the graph, export/share from the summary |
| Later | F-Droid |

## Product decisions (do not change without asking)

- Landscape only, phone and tablet. Dark theme only.
- Fullscreen: status and navigation bars are hidden on every screen (a swipe from the edge shows them briefly). Content keeps clear of the camera cutout. Every screen other than the rowing screen has its own back button, since the system one is hidden.
- Top two thirds: goal element (left), momentary value (middle), accumulated value (right). Bottom third: graph of the middle value with its target band shaded. No overlapping elements.
- Time goal: a 60-minute disc aligned with the real clock (one hour of the minute dial, no labels). Rowed time is faint, breaks stay empty, the time still to row is a solid wedge from now to the expected end, so breaks push the end later. No clock hand, no minute labels, no start tick and no tick for the planned end: the plain wedges are clearer (owner, 1 Dec 2026). Pauses under 10 s are not breaks. Under the disc: the time left and "start → end" in wall-clock time. Only the next 60 minutes fit; longer must not break but needs no polish. Distance goal: a vertical bar whose remaining part shrinks toward the top.
- At the goal: keep counting, one sound and one vibration. The time over grows clockwise on the disc and the bar fills from the bottom, both in the `goalPassed` colour.
- Graph range is fixed: the target band plus a margin per value (settings only; defaults pace ±10 s, power ±30 W, stroke rate ±4 spm). Values outside sit on the edge with a small marker where each stretch outside begins.
- Big numbers draw the thousands gap ("1 720") at about a tenth of the font size.
- The status line on the rowing screen shows the rower's resistance level.
- End (confirmed) opens a static summary: header with resistance (most used, range if it changed), date, start–end, goal reached, breaks; eight tiles (rowing time, distance, average pace, power and stroke rate, strokes, calories, share of time in the target band); the whole graph with a dashed average line, switched by tapping the pace, power or rate tile. "Continue rowing" goes back to the session, "Done" to the start screen; no timeout. Export and share come with M7.
- Middle slot choices are momentary values (pace, power, stroke rate, later heart rate). Right slot choices are accumulated values (distance, elapsed time, calories, stroke count).
- Big numbers never wrap; their font scales down to fit.
- The app name must never contain "Domyos" or "Decathlon".
- No proprietary dependencies (Google Play services, analytics, crash reporting), so F-Droid stays possible.

## Technical conventions

- Kotlin, Jetpack Compose, single `app` module, versions only in `gradle/libs.versions.toml`.
- Package `io.github.docdru.rowerdisplay`. minSdk 26, target and compile SDK 35, JDK 17.
- Custom drawing (disc, bar, graph) with Compose Canvas; no chart libraries. Material 3 is used for controls (buttons, chips, menus, dialogs, switches) only.
- Settings live in `settings/` (`AppSettings`, `SettingsStore` on SharedPreferences). Navigation is a `Screen` enum in `AppViewModel`; no navigation library.
- Colours live in `ui/theme/Theme.kt` (`RowerColors`). Do not hard-code colours elsewhere.
- Planned layers: `ble` (real and simulated rower sources behind one interface), `session` (goal, smoothing, state), `ui`, later `data` (Room).
- Formatting: ktlint (Android Studio style, trailing commas). Composable functions are PascalCase.

## Rower facts (Domyos Woodrower, checked with nRF Connect)

- Advertises as `Domyos-ROW-xxxx` (mixed case; nRF Connect's tab shows it upper-case), Fitness Machine service 0x1826. Match the name case-insensitively.
- Rower Data 0x2AD1 (notify): stroke rate, stroke count, average stroke rate, total distance, instantaneous pace, instantaneous power, resistance level, energy (total, per hour, per minute), heart rate, elapsed time.
- Fitness Machine Feature 0x2ACC (read). Training Status 0x2AD3 (notify, read).
- FTMS may split fields across notifications: always parse by the flags field.
- From a real log (17 Nov 2026, `app/src/test/resources/woodrower-2026-11-17.txt`, tested in `RecordedWoodrowerTest`):
  - Every packet is 23 bytes with flags `0x0BAE`; no split packets seen.
  - About 4 notifications per second, but the values change only once per second; most packets are repeats.
  - The rower's elapsed time and distance stop when rowing stops; pace, stroke rate and power drop to 0. The app therefore takes session time from the rower's own clock.
  - Stroke rate is in half strokes per minute (consistent with the stroke count); power matches 2.8 / (s/m)³.
  - Resistance level changed while standing still (15 → 13 → 7 → 3 → 9). The owner confirmed it is the resistance (difficulty) setting; the app shows it as sent. Still to check on the real rower: that the number matches the rower's own setting.
  - Heart rate is 0 without a strap paired to the rower.

## CI

`.github/workflows/ci.yml` runs on every pull request and push to `main`:

1. Gradle wrapper validation
2. `ktlintCheck lintDebug`
3. `testDebugUnitTest -Proborazzi.test.record=true` (unit tests, and screenshots rendered with Roborazzi/Robolectric)
4. `assembleDebug assembleRelease` (the release APK is unsigned here; it only checks that the release build works)

Artifacts: `screenshots` (PNG per screen and device size), `rowerdisplay-debug-apk`, and `reports` on failure.

On pull requests, CI also pushes the screenshots to the `ci-screenshots` branch (`pr-<number>/<short sha>/<name>.png`) and keeps one PR comment that shows them inline. AI sessions usually cannot download Actions artifacts, but they can fetch `https://raw.githubusercontent.com/docdru/rowerdisplay/ci-screenshots/pr-<number>/<short sha>/<name>.png` to look at the result. Never merge `ci-screenshots` into `main`.

`.github/workflows/ai-review.yml` posts an AI review (Mistral, via the `docdru/ai-review` action) as one PR comment, updated on every push. It is advisory, not a required check: verify its findings, fix real ones, and say in the PR when a finding is wrong. Its instructions and checklists are in `.github/ai-review.toml` (read from `main`); update it when this file's rules change. Setting the repository variable `AI_REVIEW_AUTO` to `off` stops automatic reviews (unset means on); adding the label `ai-review` to a pull request starts one either way. Dependabot keeps the action's pinned commit current.

## Releases

`.github/workflows/release.yml` runs either from the Actions tab (**Release → Run workflow** on `main`, with a version like `1.2.3`; the workflow creates the tag `v1.2.3` after a successful build) or when a tag `vX.Y.Z` is pushed. AI sessions cannot push tags or create them through the API, so they ask the owner to press Run workflow. It runs lint and unit tests, a signed release APK (`versionName` from the tag, `versionCode` = the workflow's run number), a signature check, then a GitHub Release with `rowerdisplay-vX.Y.Z.apk` and generated notes. Create releases only when the owner asks, always from `main`. If a release was made by hand on GitHub for the tag, the workflow attaches the APK to it.

Signing uses four repository secrets (Settings → Secrets and variables → Actions): `RELEASE_KEYSTORE_BASE64` (the `.jks` file, base64), `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. The workflow stops with a clear error if one is missing. Never commit a keystore or print a secret. The owner keeps a backup of the keystore: without it, later versions cannot be installed over the existing app. Debug APKs from CI use a different key, so switching between a debug and a release build needs an uninstall.

Screenshot tests live in `app/src/test/.../ScreenshotTest.kt`. Add a test for every new screen state, at phone (`w844dp-h390dp-land-xxhdpi`) and tablet (`w1280dp-h800dp-land-mdpi`) size.
