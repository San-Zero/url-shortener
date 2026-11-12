# syntax=docker/dockerfile:1

# base image 只寫 tag（P4.5-04）：每次 build 都會拿到最新的 JRE 修補。不要加 @sha256:，
# Dependabot 可能不開「tag 沒變、只有 digest 變」的 PR，JRE 會默默停在舊版
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts lombok.config ./
COPY gradle gradle
COPY src src
# 只能用 bootJar：assemble/build 會多產生 -plain.jar，下面的 *.jar 會展開成兩個檔案
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
# 不加 --chown：程式檔屬於 root，app 只能讀、不能改
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
USER app
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
