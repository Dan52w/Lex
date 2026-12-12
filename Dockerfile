# Etapa 1: Compilar con Gradle usando Java 25
FROM eclipse-temurin:25-jdk-jammy AS build
WORKDIR /app

# Copiamos archivos de configuración
COPY gradlew .
COPY gradle gradle
COPY build.gradle.kts .
COPY settings.gradle.kts .

# Permisos y descarga de dependencias
RUN chmod +x gradlew
RUN ./gradlew dependencies --no-daemon

# Copiamos código y construimos
COPY src src
# Fase 3 — la config real (application.properties, con secretos) NUNCA entra
# en la imagen: .dockerignore la excluye del contexto y aquí se usa la
# plantilla repo-segura, que solo tiene placeholders resueltos por variables
# de entorno en tiempo de ejecución (ver render.yaml). Sin este paso, el
# `COPY src src` de arriba horneaba las credenciales reales en el jar.
RUN cp src/main/resources/application.properties.example src/main/resources/application.properties
RUN ./gradlew build -x test --no-daemon

# Etapa 2: Imagen de ejecución — JRE (sin compilador ni herramientas del JDK:
# menos disco y menos memoria nativa residente que el JDK completo)
FROM eclipse-temurin:25-jre-jammy
WORKDIR /app
# OWASP: la aplicación corre como usuario sin privilegios, no como
# root: si el proceso Java se ve comprometido, no tiene escritura
# fuera de /app ni puede tocar el resto del contenedor.
RUN groupadd --system app && useradd --system --gid app --home-dir /app app \
    && chown -R app:app /app
# Copiamos el jar generado
COPY --from=build --chown=app:app /app/build/libs/*.jar app.jar
USER app:app
EXPOSE 8080
# Render free = 512 MB totales de contenedor. El heap no es todo: metaspace,
# code cache, stacks de hilos y memoria directa/nativa también cuentan, y con
# solo -Xmx300m la instancia murió por OOM (2026-12-11). Límites completos:
# heap 256 + metaspace 128 + code cache 64 + directa 64 + stacks 512k/hilo,
# SerialGC (menos hilos y overhead que G1 en contenedores pequeños) y
# MALLOC_ARENA_MAX=2 para que glibc no multiplique arenas por hilo.
ENV MALLOC_ARENA_MAX=2
ENTRYPOINT ["java", "-Xms64m", "-Xmx256m", "-XX:MaxMetaspaceSize=128m", "-XX:ReservedCodeCacheSize=64m", "-Xss512k", "-XX:+UseSerialGC", "-XX:MaxDirectMemorySize=64m", "-jar", "app.jar"]