# ---- Build stage: build the React/Vite app ----
FROM node:20-alpine AS build
WORKDIR /app

# The frontend talks to the backend through the nginx proxy,
# so requests stay same-origin ("/api" base URL).
ARG VITE_API_BASE_URL=/api

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# Vite only reads VITE_* variables from .env files (and .env.* files),
# so persist the build arg there.
RUN echo "VITE_API_BASE_URL=${VITE_API_BASE_URL}" > .env
RUN npm run build

# ---- Runtime stage: nginx serving the static build ----
FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
