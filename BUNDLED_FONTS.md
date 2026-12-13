# Bundled fonts and licences

The SDK ships these fonts in `assets/fonts/`. They are used only for a few native labels (such as the "Powered by Tap" back label); the card form itself is a web page and does not use them.

| Font | Licence | Licence file in the AAR |
|---|---|---|
| Lato | SIL Open Font License 1.1 | `assets/fonts/licenses/OFL-Lato.txt` |
| Roboto | Apache License 2.0 | `assets/fonts/licenses/LICENSE-Roboto-Apache-2.0.txt` |
| Tajawal | SIL Open Font License 1.1 | `assets/fonts/licenses/OFL-Tajawal.txt` |

You can leave the fonts out of your app. The SDK then uses the system font for those labels; nothing else changes. In your app module:
```groovy
android {
    androidResources {
        // Setting a pattern replaces AGP's default list, so the defaults are repeated after "!*.ttf".
        ignoreAssetsPattern "!*.ttf:!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }
}
```
This removes every `.ttf` file under your app's `assets/`, including your own; check your APK afterwards. Patterns with a wildcard in the middle, such as `Lato-*.ttf`, are not supported and remove nothing.
