# My Wi-Fi (PWA)

Simple, large-text Wi-Fi list for elderly users. React + Vite, plain CSS, data stored in `localStorage`.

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

## Notes
- **Connect** saves the selected room in `localStorage`, copies the Wi-Fi password to the clipboard, marks the card as **Connected**, and displays a scannable Wi-Fi QR code (`WIFI:T:WPA;...`). Web apps cannot switch a device's OS Wi-Fi network directly.
- Passwords are stored as plain text in this device’s browser `localStorage`. Use only on a personal device.
- Colors, spacing and type live in `src/styles/tokens.css`.
