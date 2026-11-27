# Deuce frontend

Angular 22 lab UI. The system map is isometric SVG drawn by `src/app/stage` (no game engine); the panels are Angular
components around the `SagaLab` store in `src/app/lab`. See `docs/VISUAL_DESIGN.md` and ADR 0026.

```bash
nvm use          # Node 24 (see .nvmrc)
npm ci
npm start        # http://localhost:4200, proxies /lab to lab-service on 8107
npm test         # Vitest
npm run build
npm run image    # build and package as deuce/frontend:0.1.0-SNAPSHOT (ADR 0025)
```
