# syntax=docker/dockerfile:1

# base image 只寫 tag（同 backend/Dockerfile）：每次 build 都會拿到最新的 Node 修補。不要加 @sha256:，
# Dependabot 可能不開「tag 沒變、只有 digest 變」的 PR，Node 會默默停在舊版。主版本跟著 .node-version
FROM node:26-alpine AS build
WORKDIR /workspace
# 先只複製依賴清單：原始碼改了，下面的 install 照樣用快取，不會重新下載所有套件
COPY package.json pnpm-lock.yaml ./
# Node 25 起官方 image 不附 corepack，改用 npm 裝 pnpm。版本讀 package.json 的 packageManager（pnpm@x.y.z），
# 不在這裡寫第二份。npm 會警告 pnpm 的 install script 沒執行：pnpm 不需要它也能跑
# --frozen-lockfile：lockfile 和 package.json 不一致就失敗，不會偷偷改版本（同 CI）
RUN npm install -g "$(node -p 'require("./package.json").packageManager')" \
      && pnpm install --frozen-lockfile
COPY . .
# production 模式讀 .env.production：後端網址 VITE_API_BASE_URL 在這一步寫進 JS，之後改不了
RUN pnpm build

# 同上只寫 tag：1.30 會跟著每個新的 patch 版前進（雙數＝stable）
FROM nginx:1.30-alpine
COPY nginx.conf /etc/nginx/nginx.conf
# 不加 --chown：檔案屬於 root，nginx 只能讀、不能改
COPY --from=build /workspace/dist /usr/share/nginx/html
# 整個容器不用 root，master 和 worker 都是 nginx（nginx.conf 的 pid 和暫存目錄是為了這行）
USER nginx
EXPOSE 8080
