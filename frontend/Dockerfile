# syntax=docker/dockerfile:1.7
# Imagen de cualquiera de los dos frontends (APP=cinema-client o cinema-frontend):
#   docker build --build-arg APP=cinema-client -t cinema/web-clientes frontend

FROM node:22-alpine AS build
ARG APP
WORKDIR /app
COPY ${APP}/package.json ${APP}/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY ${APP}/ ./
RUN npx ng build --configuration production

FROM nginx:1.27-alpine
ARG APP
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/${APP}/browser /usr/share/nginx/html
EXPOSE 80
