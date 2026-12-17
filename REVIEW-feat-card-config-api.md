# Review: `feat/card-config-api` vs `main`

Date: 17 Dec 2026. Branch cut from `main` at `8adff90` (PR #9). PR: #10.
Build and unit tests: **pass**, 40 of 40 (main's 17, including the security and copy-guard tests,
plus 23 new ones for the config api and the passkey). `:tapcardformkit:assembleRelease` and the
example app (debug and release) build.

It ports Card-iOS PR #16 to Android. The passkey part follows Pay-Button-Android.

---

## 1. Verdict in one look

| Question                                    | Answer                                                   |
| ------------------------------------------- | -------------------------------------------------------- |
| Is the branch on top of the latest `main`?  | Yes. Nothing on `main` is missing.                       |
| Does it break the public API for merchants? | No. Only new, optional callbacks. See 3.4 for one corner |
| Did main's fixes (PR #4 → #9) survive?      | Yes.                                                     |
| Security risks left?                        | 1 low (3.3). The low-medium one (3.2) is fixed.          |
| Release blockers?                           | The dev URLs (3.1).                                      |

---

## 2. Did main's latest changes survive?

What each `main` PR did, and whether the branch still has it.

| `main` PR | What it did (in plain words)                                                      | On the branch?                                                                                                     |
| --------- | --------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------ |
| #4        | Card loads faster: the CDN lookups and the IP lookup run alongside, not in a row  | ✅ The IP lookup still starts with the view and is never waited for. The CDN lookups are gone (replaced by the config api), so there is nothing left to wait for |
| #5        | CVV no longer squished (no software layer on the card web view)                   | ✅ No `LAYER_TYPE_SOFTWARE` on the card view                                                                         |
| #5        | Fonts ship with their licences; Circe removed                                     | ✅ Not touched                                                                                                      |
| #7        | Never continue past a TLS certificate error                                       | ✅ `handleSSlError` cancels, on the card view and the 3DS view                                                      |
| #7        | Values sent into the page are JSON, not script source                             | ✅ `jsLiteral` kept. The passkey's answer goes through `generateTapAuthenticate`, which uses it                    |
| #7        | `setIP` only for a plain IPv4 / IPv6 address                                      | ✅ Kept                                                                                                             |
| #7        | Page addresses from outside the SDK only if https on `tap.company`; keys always from the SDK | ✅ The CDN files are gone. The config api's `redirect_url` gets the same `tap.company` check, and fails with `onCardError` (the fix iOS still had open as 3.2). Keys still come from `R.string.enryptkey` / `prodenryptkey` |
| #7        | File and content access off; main-frame navigation outside `tap.company` refused  | ✅ Kept on both web views                                                                                           |
| #7        | Console messages consumed, so nothing reaches logcat                              | ✅ `QuietWebChromeClient` kept on both web views                                                                    |
| #7        | 3DS: malformed data or a non-https address → `onCardError`, no crash              | ✅ Kept, and the https check runs **before** the new passkey path                                                   |
| #7        | Card height parsed safely                                                         | ✅ Kept                                                                                                             |
| #7        | No card data, configuration or URLs in logcat                                     | ✅ The new logs (`tapLog`) run in debug builds of the SDK only, name steps, and never print a response. The config api call has no logging interceptor |
| #8        | Block copy / cut in the card fields (`disableCopyAndCut`, on by default)          | ✅ Not touched; tests pass                                                                                          |
| #8        | `implementation` dependencies listed in the published POM                        | ✅ Kept. The only new dependency is `testImplementation 'org.json:json'`, which the POM does not list, on purpose  |
| #9        | README contents list                                                              | ✅ Kept. The new "Passkey 3DS" section sits under Advanced Integration, which the list already links               |

---

## 3. Open issues

### 3.1 LOW / release blocker: development URLs

Known and intentional until the api is deployed, but they must change before release. Both are
marked `TODO`:

- Config api: `https://mw-sdk.dev.tap.company/v2/button/config` (`CardConfigApi.CHECKOUT_MW_BASE_URL`)
- Passkey fallback return page: `https://sdk.dev.tap.company/` (`PasskeyRedirect.FALLBACK_RETURN_URL`),
  used only when the card form sends no `redirectUrl`

### 3.2 LOW-MEDIUM, FIXED: the passkey's return link accepted any http(s) address

- `ThreeDSPasskeyRedirectActivity` is exported, because the browser has to open it. Any app on the
  phone can open `tapcardwebsdk://onpasskeyredirect?data=<url>` too.
- While a passkey is running, the SDK hands the `data` url to the card form's
  `window.loadAuthentication` as it is. On iOS this can't happen: `ASWebAuthenticationSession`
  only takes the link from the browser it opened.
- The damage is limited: it only works while a passkey is open, the value is JSON-escaped, and the
  card form decides what to do with it. Pay-Button-Android has the same gap.
- **Fixed on this branch:** `PasskeyRedirect.isTrustedReturnUrl` accepts a `data` url only when it
  is https on `tap.company` or a subdomain, or has the same scheme, host and port as the
  `redirectUrl` the card form sent. Anything else falls back to the return page rebuilt from the
  keyword and the id, which the SDK builds itself. Tested with look-alike hosts, a backslash
  trick, http and `javascript:` addresses, and a different port.

### 3.3 LOW: shared passkey link with Pay-Button-Android

- Card and Pay-Button both declare `tapcardwebsdk://onpasskeyredirect`. Chosen on purpose, to match
  Pay-Button.
- In an app that has both SDKs, Android shows an "open with" chooser when a passkey returns.
  Pay-Button-Android also declares it on two of its own screens, which already gives the chooser.
- **Fix, later and on both SDKs with the backend:** a link per app, built from its package name.

### 3.4 LOW: the new callbacks and code compiled against the old SDK

- Kotlin 1.9 compiles interface default methods as `DefaultImpls`, not as Java default methods.
- A Kotlin class that implements `TapCardStatusDelegate` and is compiled from source against this
  version is fine. That covers merchants, and the React Native and Flutter plugins, which build from
  source.
- A class compiled against an older version and shipped as a binary (a prebuilt AAR) has no
  `onCanceled`. When the SDK calls it, the app crashes with `AbstractMethodError`.
- A Java class that implements the interface has to add the three methods to compile. That was
  already true for `onCardReady`, `onHeightChange` and the others.
- **Fix if it matters:** compile with `-Xjvm-default=all-compatibility`.

### 3.5 LOW: how a passkey cancel is detected

Android doesn't say when the browser closes, so a cancel is read from the card's screen:

- The card's screen comes back to the front, and no answer arrives within 1 s: that is a cancel.
  The form reloads, then `onCanceled`, then `onCardError("User canceled 3ds")`.
- Coming back through the app switcher while the passkey is still open also counts as a cancel. An
  answer that arrives after that is ignored, and the payer starts again.
- If the card's screen is destroyed (for example, rotated) during a passkey, the passkey is dropped
  without an event.

### 3.6 Not the SDK: the web form cuts off the scan icon on narrow phones

- At 324 px with scan and NFC both on (the example app on a 360 dp phone), the scan icon runs past
  the card's right edge.
- `button.dev.tap.company` does the same in a plain browser at that width, and fits at 360 px. The
  web form has to shrink its row.

---

## 4. What the branch changes vs `main` (short)

**How the card loads**
- **Before:** the SDK downloaded `base_url.json` (cached between launches) and a url prefix from the
  CDN, then put the whole config in the page address (`…/card/wrapper?configurations=…`).
- **Now:**
  - There are no CDN downloads.
  - The config is **POSTed** to the config api, which answers with a `redirect_url` to load. The
    config no longer travels inside a url. Same as Card-iOS.
  - The request adds `paymentMethod: "card"`, `platform: "mobile"` and `sdkVersion`, and carries
    the `mdn` / `application` headers in the body and on the request.
  - A failed call, or a page outside `tap.company`, reaches the merchant as `onCardError` with valid
    JSON (`{"error": "…"}`).
  - Language and theme were already read from the configuration that was sent, so nothing changed
    there.

**New, optional callbacks on `TapCardStatusDelegate` (not breaking, see 3.4)**
- `onCanceled()`: the payer backed out of 3DS, or came back without finishing a passkey
- `onScannerClick()`: the payer tapped "scan card"
- `onThreeDSRedirect(data)`: a 3DS page is about to show, with its details as JSON

`onCardError("User canceled 3ds")` still fires after `onCanceled`, with the same text as before, so
existing merchants see no change.

**3DS**
- `main`'s bottom sheet, unchanged. Back now reloads the **same** form address (as iOS does) instead
  of calling the config api again.
- **Passkey 3DS** (the url contains `passkey`, keyword `auth_payer`) opens in the payer's browser,
  as Pay-Button-Android does. It comes back through `tapcardwebsdk://onpasskeyredirect`, and the
  answer goes to `window.loadAuthentication`. Base64 and plain answers are both read. An answer that
  is missing, or is not a Tap or return-page address (3.2), falls back to the return page rebuilt
  from the keyword and the id.

**Scanner**
- One at a time. Closed by `teardown()` when the card is set up again, together with a running
  passkey.

**Other**
- Debug-only logs of each step (`TapCard`, `ThreeDSPasskeySession`).
- README: the new callbacks and a "Passkey 3DS" section.
- Example app (`app/` only, not shipped in the SDK): logs the new events; defaults to the sandbox
  key the Card-iOS example uses (`pk_test_YhUjg9…`), in code and in `preferences.xml`, and replaces
  a `REPLACE_WITH_YOUR_KEY` an older install already saved.
- Left over and unused, harmless: `RetrofitClient.getClient()`, `ApiService.BASE_URL`, `Pref`, and
  the old cached page address in the preferences of apps that ran an older version.

---

## 5. What was tested

| What                                                                     | Result                              |
| ------------------------------------------------------------------------ | ----------------------------------- |
| Unit tests (`:tapcardformkit:testDebugUnitTest`)                          | ✅ 40 of 40                          |
| Redmi 8 (Android 10), debug build: the form loads through the config api  | ✅ `onCardReady`                     |
| Redmi 8: the example app keeps the sandbox key after a full restart       | ✅                                   |
| Release build (R8) on a device                                            | ⬜ Built, not run. `consumer-rules.pro` keeps `company.tap.tapcardformkit.**`, so R8 should not rename the 3DS model |
| Scan → `onScannerClick`                                                   | ⬜                                   |
| 3DS Back → `onThreeDSRedirect`, `onCanceled`, `onCardError`, form reloads | ⬜ Reloading the same address worked on iOS, not yet checked here |
| Generate Token with the 3DS test card → `onCardSuccess`                   | ⬜                                   |
| Passkey 3DS through the browser                                           | ⬜ No test card                      |
| The config api on production                                              | ⬜ Not deployed yet                  |

---

## 6. What is left

| # | What                                                                  | When                         |
| - | --------------------------------------------------------------------- | ---------------------------- |
| 1 | Run the unticked device checks in section 5                            | Before merging               |
| 2 | Switch the dev URLs to production (3.1)                                | Before release               |
| 3 | Fix the narrow card row in the web form (3.6)                          | Web team                     |
| 4 | Card-React-Native's Android bridge: pass on the three new events       | Separate change in that repo |
| 5 | Pay-Button-Android has the same open passkey link as 3.2 had           | Separate change in that repo |
| 6 | One passkey link per app, with Pay-Button and the backend (3.3)        | Later                        |
| 7 | Rebase `feat/card-scanner-cardlens` onto this branch                   | Once this is merged          |
