plugins {
    java
    id("org.springframework.boot") version "3.5.11"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.9.0"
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
    // 暫時措施，等 P2.5-06 落地後可刪：目前 .gitattributes 沒有 *.java 規則，
    // spotless 預設的 GIT_ATTRIBUTES 會在 Windows（autocrlf=true）與 WSL2
    // 解出不同行尾，讓 pre-commit hook 每次都把整包 Java 檔的行尾翻一次面。
    // PRESERVE = 完全不動行尾，只做格式化。
    lineEndings = com.diffplug.spotless.LineEnding.PRESERVE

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
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")

    developmentOnly("org.springframework.boot:spring-boot-devtools")

    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    implementation("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")

    implementation("com.bucket4j:bucket4j_jdk17-core:8.14.0")}

tasks.withType<Test> {
    useJUnitPlatform()
}

val installGitHooks by tasks.registering(Exec::class) {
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
