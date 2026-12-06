# Stage 1: Build React + TypeScript + Vite frontend
FROM node:22.17.1-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Stage 2: Build Spring Boot backend with embedded static frontend assets
FROM maven:3.9.11-eclipse-temurin-21 AS backend-build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY --from=frontend-build /app/frontend/dist ./src/main/resources/static
RUN mvn -B -DskipTests package

# Stage 3: Lightweight Java 21 runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S voxguard && adduser -S voxguard -G voxguard
RUN mkdir -p /app/data && chown -R voxguard:voxguard /app
COPY --from=backend-build /app/target/voxguard-1.0.0.jar app.jar
USER voxguard
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD wget -qO- http://localhost:8080/api/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
