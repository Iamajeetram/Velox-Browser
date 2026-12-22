# Velox Browser (Android)

A lightweight, customizable, low-RAM Android web browser written in Kotlin with a multi-threaded HTTP file downloader, privacy/tracker host blocker, custom New Tab wallpaper, Developer Mode, and GitHub Actions CI (`build.yml`).

## Key Features
- **Direct Toolbar Controls**: One-tap **Incognito/Private Tab** button in the top bar and a direct **Fast Downloads** button right in the bottom navigation bar.
- **Full Browser Customization (`CustomizeActivity`)**:
  - Pick any image from your gallery as the **New Tab background wallpaper** (with reset option).
  - Customize **Accent Color** (6 themes), **Dark Mode**, **Lite / Data Saver Mode**, **Text Zoom (75%–150%)**, **Search Engine** (Google, DuckDuckGo, Bing, Brave), **Custom Homepage URL**, and **Download Threads (1–8)**.
- **Developer Mode (`DevToolsBottomSheet`)**:
  - Toggleable Developer Mode with live **JS Console** (captures `console.log`/`warn`/`error` and runs custom JavaScript on the active page), **View HTML Source**, **Cookies & User-Agent Inspector**, **Custom User-Agent**, **JavaScript Toggle**, and `WebView.setWebContentsDebuggingEnabled`.
- **Multi-Threaded Fast Downloader**: Probes direct file URLs with `HEAD` for `Accept-Ranges: bytes` and downloads up to 8 parallel chunks using HTTP `Range` headers via Kotlin Coroutines, with pause/resume, direct URL add dialog, and foreground notifications.
- **Low-RAM Engine & Privacy Blocker**: Background tab pausing, `onTrimMemory()` tab suspension, and fast domain-level ad/tracker host filtering (`assets/adblock_hosts.txt`).
- **GitHub Actions CI**: Includes `.github/workflows/build.yml` to automatically build and upload `VeloxBrowser-debug-apk` on push or manual trigger.

## Build & Run
1. Extract `VeloxBrowser_Android.zip` and open `VeloxBrowser` in Android Studio (JDK 17, API 24+), or push directly to GitHub to trigger the `Android CI Build` workflow.
