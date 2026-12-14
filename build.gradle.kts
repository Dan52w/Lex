plugins {
    java
    id("org.springframework.boot") version "4.0.4"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"
description = "IusFolio"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.mapstruct:mapstruct:1.6.3")
    implementation ("org.springframework.boot:spring-boot-starter-validation")
    implementation("io.jsonwebtoken:jjwt-api:0.13.0")
    compileOnly("org.projectlombok:lombok")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    implementation("org.postgresql:postgresql")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    // Fase 2A-1: exportación a Excel (.xlsx) y documentos .docx.
    // 5.5.1 (última 5.x en Maven Central, 30-nov-2025): corrige
    // CVE-2025-31672 de poi-ooxml < 5.4.0 (validación de entradas ZIP
    // duplicadas al parsear OOXML). No se salta a 6.0.0 (mayor, oct-2026)
    // sin una revisión aparte. Requiere además `poi` + `commons-io`
    // transitivos, que Gradle resuelve solos.
    implementation("org.apache.poi:poi-ooxml:6.0.0")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")
    annotationProcessor("org.projectlombok:lombok")
    annotationProcessor ("org.mapstruct:mapstruct-processor:1.6.3")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    // A4 (Fase 1B): Testcontainers 2.x, gestionado por el BOM de Spring Boot 4
    // (artefactos renombrados con prefijo `testcontainers-`; el viejo
    // `org.testcontainers:postgresql` ya no tiene versión gestionada).
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    // A4: en Spring Boot 4 `flyway-core` solo ya NO auto-configura Flyway
    // (el auto-config vive en el starter). Fase 3: el starter pasa a
    // `implementation` — el `bootRun` real aplica V1–V10 al arrancar
    // (antes solo lo hacían las A4 en test; en producción Flyway nunca
    // corría y las migraciones se aplicaban a mano en pgAdmin).
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
