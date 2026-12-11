plugins {
    java
    checkstyle
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.openapi.generator") version "7.28.0"
}

group = "de.akaflieg_freiburg.enroute"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://artifacts.unidata.ucar.edu/repository/unidata-all/")
        content { includeGroup("edu.ucar") }
    }
}

val netcdfVersion = "5.11.1"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("io.micrometer:micrometer-registry-prometheus")
    implementation("org.webjars:swagger-ui:5.36.0")
    implementation("org.webjars:webjars-locator-lite")
    implementation("edu.ucar:grib:$netcdfVersion")
    implementation("edu.ucar:cdm-core:$netcdfVersion")
    runtimeOnly("edu.ucar:libaec-native:5.9.1")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.wiremock.integrations.testcontainers:wiremock-testcontainers-module:1.0-alpha-15")
    testImplementation("com.atlassian.oai:openapi-request-validator-core:3.0.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val generatedDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName = "spring"
    inputSpec = layout.projectDirectory.file("src/main/resources/openapi/weather-api.yaml")
    outputDir = generatedDir
    cleanupOutput = true
    apiPackage = "de.akaflieg_freiburg.enroute.backend.weather.api"
    modelPackage = "de.akaflieg_freiburg.enroute.backend.weather.api.model"
    configOptions = mapOf(
        "interfaceOnly" to "true",
        "skipDefaultInterface" to "true",
        "useSpringBoot4" to "true",
        "useJspecify" to "true",
        "useJakartaEe" to "true",
        "useTags" to "true",
        "openApiNullable" to "false",
        "documentationProvider" to "none",
        "annotationLibrary" to "none",
        "dateLibrary" to "java8",
        "sourceFolder" to "src/main/java",
        "hideGenerationTimestamp" to "true",
    )
    globalProperties = mapOf("apis" to "", "models" to "", "supportingFiles" to "false")
}

sourceSets {
    main {
        java.srcDir(generatedDir.map { it.dir("src/main/java") })
    }
}

tasks.compileJava {
    dependsOn(tasks.openApiGenerate)
}

checkstyle {
    toolVersion = "14.5.0"
    // Warnings would be ignored; every rule in the config is meant to be followed.
    maxWarnings = 0
}

// Only our own code: the generated API classes are not ours to fix.
tasks.checkstyleMain {
    source = fileTree("src/main/java")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
