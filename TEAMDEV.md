# TEAMDEV.md – Project Conventions

## Project
- Name: My Wi-Fi
- Type: mobile-web PWA
- Stack: React 18 + Vite, plain CSS, LocalStorage (no backend)
- Run: `npm run dev`   Build: `npm run build`   Preview: `npm run preview`

## Design
- Source of truth: `src/styles/tokens.css`
- Primary color: `#2563EB`   Font: `Inter` (system fallback)   Radius: `xl (16px)` cards, `lg (12px)` controls   Icons: Lucide-style inline SVG (`components/ui/icons.jsx`)
- Dark mode: no
- Notes: pure white, 1px grey borders, no gradients or animation, large touch targets (56px) for elderly users

## Code conventions
- Reusable primitives live in: `src/components/ui/` (Button, Field, Modal, icons)
- Feature components live in: `src/components/wifi/`
- Storage key: `mywifi.networks`

## Decisions log
- Card title is auto-numbered "Room N"; the "Room Name" field is the description line (e.g. Living Room).
- "Connect" opens a dialog with SSID, password and Copy, because browsers cannot join Wi-Fi networks.
