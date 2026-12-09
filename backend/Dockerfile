#Etapa 1: Construcción
# Spring Boot 4.1.x necesita Gradle 8.14+ (aquí Gradle 9). Si el tag no existe, usa gradle:8.14-jdk21
FROM gradle:9-jdk21 AS build
WORKDIR /app
COPY . .
RUN gradle build --no-daemon -x test
# Spring Boot genera un "-plain.jar" que no es ejecutable; lo borramos para que solo quede un JAR
RUN rm -f build/libs/*-plain.jar

# Etapa 2: Ejecución
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Usuario sin privilegios + carpeta para archivos subidos
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/uploads && chown -R app:app /app
USER app

COPY --from=build --chown=app:app /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
