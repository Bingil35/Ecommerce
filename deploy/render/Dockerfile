FROM node:24-bookworm-slim AS frontend
WORKDIR /build
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN VITE_API_BASE_URL=/api npm run build

FROM eclipse-temurin:25-jdk-noble AS backend
WORKDIR /build
COPY backend/.mvn ./.mvn
COPY backend/mvnw backend/pom.xml ./
COPY backend/src ./src
RUN bash mvnw -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends nginx postgresql-client \
    && rm -rf /var/lib/apt/lists/* \
    && install -d -o 10001 -g 10001 /app/uploads
WORKDIR /app
COPY --from=backend /build/target/backend-*.jar ./app.jar
COPY --from=frontend /build/dist ./public
COPY deploy/db ./db
COPY backend/src/main/resources/db/product-review-likes.sql ./db/13-product-review-likes.sql
COPY deploy/render/start.sh deploy/render/bootstrap.sql deploy/render/nginx.conf.template ./
USER 10001:10001
EXPOSE 10000
ENTRYPOINT ["bash", "/app/start.sh"]
