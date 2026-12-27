# Releasing Spindle

## Every release

1. Raise `versionCode` (by 1) and `versionName` in `app/build.gradle.kts`.
2. Run the checks: `./gradlew testDebugUnitTest`, plus a run on a phone.
3. Build the bundle: `./gradlew bundleRelease`.
   The output is `app/build/outputs/bundle/release/app-release.aab`.
4. Upload it in the Play Console (start with internal testing), with
   release notes.

## The signing key

`bundleRelease` signs with the release key named in
`~/.gradle/gradle.properties` (`sonora.storeFile`, `sonora.storePassword`,
`sonora.keyAlias`, `sonora.keyPassword`). The keystore and its passwords
never go in this repository. Without them the build falls back to the debug
key, which Play will refuse.

Use **Play App Signing**: Google keeps the app signing key, and the key above
becomes the upload key. A lost upload key can then be reset through Play
support. A lost key on a sideloaded build cannot: phones refuse an update
signed by anything else. So back up the keystore and its passwords somewhere
safe that isn't this computer.

## Policy checklist

- Target SDK must meet Play's yearly minimum (now API 36).
- Native libraries must be 16 KB aligned (they are; recheck after adding any).
- The privacy policy URL must point to `PRIVACY.md` on GitHub.
- Android Auto: Google reviews media apps for Auto before they show up
  in cars. Sideloaded builds appear in Auto only after you turn on
  "Unknown sources" in Android Auto's developer settings.
