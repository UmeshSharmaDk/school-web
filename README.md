# School Website + Android App

No database and no `npm install`. All content lives in `data.json`; photos go into `public/uploads/`.

## First-time setup
- Rename `env.example` → `.env` and change `ADMIN_PASS` in it.

## Run the website
1. Install Node.js 18 or newer.
2. Make sure `.env` exists (see above).
3. In this folder run `node server.js`, then open http://localhost:3000

| Page | URL |
|---|---|
| Home / About / Gallery / Staff / Enrollments | `/#home`, `/#about`, `/#gallery`, `/#staff`, `/#enrollments` |
| Admin panel | `/admin` |

In the admin panel, edit any tab, then click **Save changes**. Saving writes `data.json`, and the site updates immediately.
You can also edit `data.json` directly in a text editor. Restart is not needed.

**Back up `data.json` and `public/uploads/`.** They hold everything the admin panel saves.

## Hosting
Any host that runs Node.js works (a VPS, Hostinger Node.js hosting, Render, Railway). The host needs a persistent disk, because the admin panel writes files.
Upload the whole folder (except `android/`), create `.env` on the server, and start it with `node server.js`.

## Android app (native)
`android/` is a native Kotlin + Jetpack Compose app with the same five pages and a full admin panel (lock icon, top right).
It reads and saves the same data through the school server, so a change made in the app shows on the website and the other way round.

- **Server address:** set the default in `android/app/src/main/res/values/strings.xml` (`site_url`), or change it in the app under Admin > Server.
  On the same Wi-Fi as your PC: `http://YOUR-PC-IP:3000`.
- **Building:** every push to `main` that touches `android/` runs the **Android APK** workflow. Download the APK from the workflow run's artifacts.
- **Signed builds and self-update:** add the same secrets your other apps use (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, optional `ANDROID_KEY_PASSWORD`, variable `ANDROID_KEY_ALIAS`) under Settings > Secrets and variables > Actions.
  Signed builds from `main` are published to the `android-app` release, and installed apps offer the update themselves.
  Without the secrets the workflow builds a debug APK for testing; uninstall it before installing a signed build.
