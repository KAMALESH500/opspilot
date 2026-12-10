# ---- build stage ----
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests \
 && find target -maxdepth 1 -name '*.jar' ! -name '*.original' -exec cp {} /workspace/app.jar \;

# ---- runtime stage ----
FROM eclipse-temurin:25-jre
RUN groupadd --system opspilot && useradd --system --gid opspilot --no-create-home opspilot
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
USER opspilot
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
