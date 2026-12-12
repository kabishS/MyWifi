# My Wi-Fi (PWA)

Simple, large-text Wi-Fi list for elderly users. React + Vite, plain CSS, data stored in LocalStorage.

## Run
```bash
npm install
npm run dev        # http://localhost:5173
npm run build      # outputs dist/
npm run preview    # test the production build + service worker
```

## Install as an app
Deploy the `dist/` folder over **HTTPS** (Netlify, Vercel, GitHub Pages, Firebase Hosting…).
Then open it on the phone and choose **Add to Home Screen** (iOS Safari) or **Install app** (Chrome).
Service workers and clipboard copy only work on HTTPS or `localhost`.

## Notes
- **Connect** shows the Wi-Fi name and password and copies the password. Web apps cannot join a Wi-Fi network by themselves.
- Passwords are stored as plain text in this device’s browser storage. Use only on a personal device.
- Colors, spacing and type live in `src/styles/tokens.css`.
