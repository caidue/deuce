# 0025: The UI in the cluster

- Status: accepted
- Date: 2026-11-27

## Context

The local cluster (ADR 0024) runs every service, but the UI only ran from the Angular dev server on port 4200, which proxies `/lab` to lab-service. The UI is static files once built (1.8 MB). It calls `/lab/...` on its own origin and has no client-side routes.

## Options

1. **nginx.** The usual choice: compression and cache headers. It means one more image to download (the unprivileged variant, to run as non-root).
2. **Serve the files from a Quarkus service** (for example the gateway). That needs no new image, but the UI would ship and be released with a backend service.
3. **jwebserver**, the JDK's simple file server. It is part of `eclipse-temurin:25-jre`, the base of every service image (ADR 0023), so no download is needed. The JDK calls it a tool for testing and prototyping: it has no compression and no cache headers, and it serves only GET and HEAD.

## Decision

Option 3 for the local cluster, which is dev grade anyway (ADR 0024). Staging gets nginx (option 1).

- **Image:** `frontend/Dockerfile` copies `dist/frontend/browser` onto `eclipse-temurin:25-jre` and runs `jwebserver` as user 185 on port 8080. `npm run image` runs `ng build` and then `docker build`, producing `deuce/frontend:0.1.0-SNAPSHOT`. `.dockerignore` sends only the build output to Docker.
- **Chart:** `infra/k8s/deuce` has a `frontend` Deployment and Service with the same pod hardening as the services. Its probes check `/index.html`, and it requests 96 Mi of memory with a 192 Mi limit.
- **One origin:** the Ingress sends the gateway's path prefixes (`ingress.gatewayPaths`, the same list as `deuce.gateway.backends.*.paths`) to the gateway and everything else to the UI. So `http://localhost:9080` is the UI, and its `/lab/...` calls go through the gateway as every other client does (ADR 0014).

**Found on the way:**
- **CORS.** lab-service allows CORS only from the dev server's origin (`http://localhost:4200`). Browsers send an `Origin` header with a POST, so lab-service answered the UI's `POST /lab/runs` with 403. curl sends no `Origin`, so the API checks had not caught it. In the cluster the UI and the API share one origin, so the chart sets `QUARKUS_HTTP_CORS_ENABLED=false` for lab-service.
- **Event stream.** The lab's event stream reaches the browser live through Traefik and the gateway, also with `Accept-Encoding: gzip`. Nothing buffers it.
- **Headless screenshots.** A headless Chromium that only sleeps between screenshots returned old frames, both here and on the dev server. Reading the page every 500 ms keeps it rendering. That is a quirk of the screenshot tool, not of the UI.

**Checked:**
- Replays play, and runs started with START play live, both doubles (BANK_UNREACHABLE with Epic) and lessons (LESSON_CANCELLED_LATE).
- The page runs at 60 fps.
- Every file is served with a usable content type: JavaScript as `text/javascript`, fonts and the icon as `application/octet-stream`.

## Consequences

- `http://localhost:9080` is the whole of Deuce: the UI, and the API behind the gateway.
- No compression: the 1.4 MB Phaser chunk goes out uncompressed, which is fine on localhost.
- A new gateway route also needs an entry in `ingress.gatewayPaths`, or the Ingress sends it to the UI.
- The image is 355 MB, almost all of it the JRE layer the services share.
