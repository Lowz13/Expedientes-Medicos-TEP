# ============================================================================
# MediSync: frontend (React) y backend (Spring Boot) en una sola imagen.
# El frontend compilado se guarda dentro del backend y Spring Boot lo sirve
# junto con la API, en la misma URL.
# ============================================================================

# Etapa 1: compilar el frontend
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Etapa 2: compilar el backend con el frontend incluido
# Spring Boot 4.1.x necesita Gradle 8.14 o superior
FROM gradle:9-jdk21 AS backend
WORKDIR /app
COPY backend/ ./
COPY --from=frontend /frontend/dist/ ./src/main/resources/static/
RUN gradle build --no-daemon -x test \
    && rm -f build/libs/*-plain.jar

# Etapa 3: imagen final, solo con Java para ejecutar
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Usuario sin privilegios y carpeta para los archivos clínicos subidos
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/uploads && chown -R app:app /app
USER app

COPY --from=backend --chown=app:app /app/build/libs/*.jar app.jar

# Ajustes de Java para trabajar con poca memoria (límite de 256 MB)
ENV JAVA_OPTS="-XX:MaxRAMPercentage=45 -XX:MaxMetaspaceSize=128m -XX:ReservedCodeCacheSize=32m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1"

# El puerto lo define la plataforma con la variable PORT (8080 si no existe)
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
