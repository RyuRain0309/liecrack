# 프론트엔드 이미지: Node로 빌드 → nginx로 정적 파일 서빙 + /api 프록시
# 단독 실행(저장소 루트에서): docker build -f frontend/Dockerfile -t honest-investigator-frontend .
#            docker run -p 3000:80 -e BACKEND_URL=http://host.docker.internal:8080 honest-investigator-frontend
FROM node:26-alpine AS build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
# frontend/와 (있으면) assets/. 에셋은 src/world/assets.ts가 가리키는 파일만 dist로 복사된다.
# 폴더가 없으면 화면은 색 사각형으로 대신 그린다.
COPY . /app
RUN npm run build

FROM nginx:stable-alpine
ENV BACKEND_URL=http://backend:8080
# /etc/resolv.conf 의 DNS 서버를 NGINX_LOCAL_RESOLVERS 로 내보내게 한다(nginx 이미지 기본 기능)
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY frontend/nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/frontend/dist /usr/share/nginx/html
EXPOSE 80
