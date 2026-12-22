# ---------- Stage 1: build bằng Node + pnpm ----------
FROM node:22-alpine AS build
WORKDIR /repo
RUN corepack enable

# Copy file khai báo trước để cache lớp cài thư viện
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY packages/shared/package.json packages/shared/
COPY apps/web/package.json apps/web/
COPY apps/mobile/package.json apps/mobile/
RUN pnpm install --frozen-lockfile --filter "web..."

COPY packages/shared packages/shared
COPY apps/web apps/web

# Rỗng = gọi API cùng origin qua nginx
ARG VITE_API_URL=""
ENV VITE_API_URL=$VITE_API_URL
RUN pnpm --filter "web..." run build

# ---------- Stage 2: nginx phục vụ file tĩnh ----------
FROM nginx:1.27-alpine
COPY apps/web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /repo/apps/web/dist /usr/share/nginx/html
EXPOSE 80