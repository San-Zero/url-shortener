plugins {
    java
    jacoco
    id("org.springframework.boot") version "4.1.4"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.12.0"
}

group = "com.urlshortener"
version = "0.0.1-SNAPSHOT"
description = "backend"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

spotless {
    java {
        target("src/*/java/**/*.java")
        palantirJavaFormat("2.97.0")

        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
        toggleOffOn()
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
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.1.1")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")

    developmentOnly("org.springframework.boot:spring-boot-devtools")

    runtimeOnly("org.postgresql:postgresql")

    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    implementation("io.jsonwebtoken:jjwt-api:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")

    implementation("com.bucket4j:bucket4j_jdk17-core:8.23.0")
    implementation("com.bucket4j:bucket4j_jdk17-caffeine:8.23.0")
    implementation("com.github.ben-manes.caffeine:caffeine")
    implementation("com.google.guava:guava:33.8.0-jre")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// 開發中快速檢查用：不跑 integration package，不需要 Docker。完整驗證仍是 check
tasks.register<Test>("unitTest") {
    description = "Runs all tests except the integration tests (no Docker needed)."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    filter { excludeTestsMatching("com.urlshortener.backend.integration.*") }
}

// 每次跑完 test 自動產生覆蓋率報告：build/reports/jacoco/test/html/index.html
tasks.test {
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
    }
}

// 行覆蓋率低於 80% 時讓 check / build 失敗（對應 analysis.md 的 Success Metrics）
tasks.jacocoTestCoverageVerification {
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

val installGitHooks = tasks.register<Exec>("installGitHooks") {
    description = "Set Git hooks directory to .githooks"
    group = "git hooks"
    commandLine("git", "config", "core.hooksPath", ".githooks")
    // 若非 Git 專案環境（如 CI/CD 容器打包）則略過
    onlyIf { file("../.git").exists() && System.getenv("CI") == null }
}

// 綁定到編譯任務，任何人執行 build 或 compileJava 都會自動設定
tasks.named("compileJava") {
    dependsOn(installGitHooks)
}
