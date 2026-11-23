# 프론트엔드 이미지: Node로 빌드 → nginx로 정적 파일 서빙 + /api 프록시
# 단독 실행: docker build -t honest-investigator-frontend .
#            docker run -p 3000:80 -e BACKEND_URL=http://host.docker.internal:8080 honest-investigator-frontend
FROM node:26-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:stable-alpine
ENV BACKEND_URL=http://backend:8080
# /etc/resolv.conf 의 DNS 서버를 NGINX_LOCAL_RESOLVERS 로 내보내게 한다(nginx 이미지 기본 기능)
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
