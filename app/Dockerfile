# ==========================================
# STAGE 1: BUILD
# Compila el backend Spring Boot con Maven Wrapper (Java 21)
# ==========================================
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /app

# Copiar wrapper y descriptor Maven para aprovechar caché de dependencias
COPY mvnw pom.xml ./
COPY .mvn ./.mvn

# Descargar dependencias en capa cacheada (no falla si alguna meta-dependencia requiere código fuente)
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline || true

# Copiar código fuente y empaquetar JAR ejecutable
COPY src ./src
RUN ./mvnw -B package -DskipTests

# ==========================================
# STAGE 2: RUNTIME
# Imagen final ligera con JRE 21 y usuario no-root
# ==========================================
FROM eclipse-temurin:21-jre-alpine

RUN apk add --no-cache tzdata wget

ENV TZ=America/Mexico_City

WORKDIR /app

RUN addgroup -S appuser && adduser -S -G appuser appuser

COPY --from=builder --chown=appuser:appuser /app/target/*.jar /app/app.jar

USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-Duser.timezone=America/Mexico_City", "-jar", "app.jar"]
