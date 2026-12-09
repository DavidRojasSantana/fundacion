# Etapa 1: Compilacion con Maven y JDK 21 (sin requerir Java/Maven en el host)
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

# Etapa 2: Imagen ligera de ejecucion JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S fundacion && adduser -S fundacion -G fundacion \
    && mkdir -p /app/uploads/ia /app/uploads/portadas /app/uploads/comprobantes /app/uploads/adjuntos \
    && chown -R fundacion:fundacion /app && chmod -R 0777 /app/uploads
USER fundacion
COPY --from=build /workspace/target/fundacion-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
