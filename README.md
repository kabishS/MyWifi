# My Wi-Fi (PWA + Android APK)

Simple, large-text Wi-Fi list for elderly users. React + Vite, plain CSS, data stored in `localStorage`, plus a Capacitor Android wrapper for building an `.apk`.

## Run
```bash
npm install
npm run dev        # http://localhost:5173
npm run build      # outputs dist/
npm run preview    # test the production build + service worker
```

## Deploy on Render
This repository includes [`render.yaml`](./render.yaml) configured as a Render **Static Site**:
- **Build Command:** `npm ci && npm run build`
- **Publish Directory:** `dist`

The website includes a **Download APK** button linked to the latest GitHub Release (`my-wifi.apk`).

## Android APK
GitHub Actions ([`.github/workflows/build-apk.yml`](./.github/workflows/build-apk.yml)) builds `my-wifi.apk` on pushes to `main` and publishes it to GitHub Releases. To sync web changes into Android locally:
```bash
npm run build
npx cap sync android
```

## Notes
- **Inside the Android APK:** **Connect** calls Android's native Wi-Fi plugin (`WifiNetworkSuggestion` on Android 10+, `WifiConfiguration` on Android 8–9).
- **On the website / PWA:** **Connect** marks the room as **Connected** in `localStorage`, copies the password, and shows a scannable Wi-Fi QR code.
- Passwords are stored as plain text in this device’s `localStorage`. Use only on a personal device.
- Colors, spacing and type live in `src/styles/tokens.css`.
