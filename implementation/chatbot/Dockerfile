# Läuft für linux/amd64 und linux/arm64:
#   docker buildx build --platform linux/amd64,linux/arm64 -t llm-router-chatbot:0.1.0 .
# Der Build der Oberfläche ist plattformunabhängig und läuft nur einmal.
FROM --platform=$BUILDPLATFORM node:24-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY angular.json tsconfig.json tsconfig.app.json tsconfig.spec.json proxy.conf.mjs ./
COPY public ./public
COPY src ./src
RUN npm run build && chmod -R a+rX dist

# nginx ohne Root-Rechte, Port 8080. Die Rechte sind ausdrücklich gesetzt, weil COPY
# sonst jene vom Host übernimmt und nginx die Dateien evtl. nicht lesen darf.
FROM nginxinc/nginx-unprivileged:stable-alpine
COPY --chmod=755 nginx/default.conf.template /etc/nginx/templates/
COPY --chmod=755 nginx/05-check-config.sh /docker-entrypoint.d/
COPY --from=build /src/dist/chatbot/browser /usr/share/nginx/html
ENV ROUTER_URL=http://router:8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -q -O /dev/null http://127.0.0.1:8080/healthz
