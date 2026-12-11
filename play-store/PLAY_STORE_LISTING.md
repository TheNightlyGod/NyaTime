# NyaTime — Google Play Store Release Guide

## Assets Included
- `play-store/ic_launcher-playstore.png` — 512×512 PNG Hi-Res App Icon
- `play-store/PRIVACY_POLICY.md` — Ready-to-host Privacy Policy (host on GitHub Pages / Notion / website and paste URL into Play Console)

## App Listing Copy (English)
- **App Name:** NyaTime — Live Cute Clock Widget
- **Short Description:** Animated Material You clock widgets with 55 cute digit themes & random modes!
- **Full Description:**
  Bring your Android home screen to life with NyaTime! Choose from 55 adorable, retro, pixel, and anime-inspired digit themes — including animated GIF digits and smooth Living Digits motion.

  **Features:**
  - **55 Curated Themes:** From cute cats and pixel art to Nixie tubes and sketch styles.
  - **4 Customization Modes:**
    - Single Theme for the whole clock
    - Per-Digit Mixing — pick a unique theme for every single digit!
    - Global Random — one random theme for all digits
    - Full Random — every digit gets a different random theme!
  - **Live Widget Engine:** Native launcher animations, blinking colon, optional Auto-Shuffle, and an optional Turbo Live Engine with real-time seconds (HH:MM:SS) that sleeps when your screen is off.
  - **Material Design 3 & Material You:** Dynamic colors, Frosted Glass, Transparent, and Dark widget styles.
  - **100% Offline & Private:** Zero ads, zero tracking, zero internet permission.

## App Listing Copy (Русский)
- **Название:** NyaTime — Живые часики-виджет
- **Краткое описание:** Живые анимированные часы-виджет с 55 милыми темами цифр и режимами рандома!
- **Полное описание:**
  Оживите свой рабочий стол с NyaTime! 55 коллекции красивых цифр — от милых котиков и пиксель-арта до ретро-ламп Nixie, включая анимированные GIF-цифры и плавное живое покачивание.

  **Возможности:**
  - **4 режима тем:** одна тема для всех цифр, уникальная тема для каждой цифры отдельно, общий рандом и полный рандом (где каждая цифра разная!).
  - **Живой виджет:** нативная анимация прямо на рабочем столе, мигающее двоеточие, авто-рандом и опциональный турбо-режим с живыми секундами (ЧЧ:ММ:СС).
  - **Material Design 3 и Material You:** динамические цвета, стекло, прозрачный и тёмный стили.
  - **Полностью офлайн:** без рекламы, трекеров и доступа к интернету.

## Before Uploading to Google Play Console
1. Generate your upload keystore once (keep it safe and backed up!):
   ```powershell
   keytool -genkey -v -keystore nyatime-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias nyatime
   ```
2. Copy `keystore.properties.example` to `keystore.properties` and fill in your passwords.
3. Build the signed release App Bundle:
   ```powershell
   .\gradlew.bat :app:bundleRelease
   ```
   Output: `app/build/outputs/bundle/release/app-release.aab`
4. In Play Console → **App Content → Foreground Service Permissions**:
   - Declare `specialUse` as optional user-enabled live clock widget ticking (`LiveClockService` only runs when user enables Live Seconds / Turbo Live Engine and pauses when screen is off).
5. In Play Console → **Data Safety**:
   - Select **No, this app does not collect or share any user data**.
