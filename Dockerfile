# =====================================================================
# EventoITCH - imagen Linux con Java 17 (la versión que declara el pom)
# =====================================================================

# ---- Etapa 1: compilar con Maven (JDK 17) -------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Primero solo el pom: Docker reutiliza las dependencias descargadas si no cambian
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---- Etapa 2: ejecutar con solo el JRE 17 (imagen más ligera) -----------
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# Usuario sin privilegios y carpeta de datos EXTERNA al código (se monta desde tu PC)
RUN groupadd --system app && useradd --system --gid app --home /app app \
    && mkdir -p /data/uploads /data/constancias \
    && chown -R app:app /data /app

COPY --from=build /app/target/eventoitch.jar app.jar

ENV TZ=America/Mexico_City \
    UPLOAD_DIR=/data/uploads \
    CONSTANCIAS_DIR=/data/constancias \
    JAVA_OPTS="-Xms256m -Xmx512m"

VOLUME ["/data"]
USER app
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
