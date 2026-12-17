FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:1-alpine
RUN apk upgrade --no-cache --repository=https://dl-cdn.alpinelinux.org/alpine/v3.25/main busybox busybox-binsh ssl_client
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
