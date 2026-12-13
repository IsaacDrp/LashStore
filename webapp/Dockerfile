# ── Stage 1: Build SPA con Node 22 ────────────────────────────────
FROM node:22-alpine AS build

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# ── Stage 2: Servidor Nginx + Proxy Reverso /api/ e /img/ ──────────
FROM nginx:1.27-alpine

ENV BACKEND_UPSTREAM=backend:8080
ENV IMGPROXY_UPSTREAM=imgproxy:8080
ENV NGINX_ENVSUBST_FILTER=^(BACKEND_UPSTREAM|IMGPROXY_UPSTREAM)$

COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=15s --timeout=5s --retries=3 --start-period=10s \
  CMD wget --no-verbose --tries=1 --spider http://127.0.0.1/ || exit 1
