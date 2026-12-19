# Frontend

React 19 + Vite + TypeScript, served from its own origin (`https://url-app.sanzero.me`; locally `http://localhost:5173`). It calls the API cross-origin, so the backend's CORS allow-list must name this origin.

## Requirements

- Node 26 (`.node-version`)
- pnpm 12, pinned by `packageManager` in `package.json`. An installed pnpm 11 or 12 switches to that exact version by itself.

## Commands

```bash
pnpm install --frozen-lockfile   # what CI runs: fails if package.json and pnpm-lock.yaml disagree
pnpm dev                         # http://localhost:5173; stops if the port is taken (strictPort)
pnpm lint                        # oxlint, warnings fail too
pnpm format                      # oxfmt, rewrites files in place (CI runs pnpm format:check)
pnpm build                       # type-check (tsc -b), then bundle into dist/
```

pnpm does not run dependencies' install scripts (`postinstall` and friends) unless the package is listed under `allowBuilds` in `pnpm-workspace.yaml`. A new dependency that wants one makes `pnpm install` fail until someone decides: approve it only after reading what the script does.

## Layout

```
src/
  api/          shared API client: tokens, refresh, errors (P5-04)
  features/     one folder per feature: its pages and its thin api.ts (P5-05)
  main.tsx      entry point
```

Dependencies point one way: `features/` may import `api/`, never the reverse, and `api/` imports neither React nor `features/`. `.oxlintrc.json` enforces it, so `pnpm lint` fails on a violation.
