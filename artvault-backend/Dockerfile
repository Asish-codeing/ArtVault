# Build the Spring Boot backend with Java 21
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
# Avoid transient Maven Central rate limits by using Google's Asia-Pacific mirror.
COPY settings.xml /root/.m2/settings.xml
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests clean package

# Run the packaged application
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Render's web services expect the app to listen on PORT (normally 10000).
EXPOSE 10000
ENTRYPOINT ["sh", "-c", "java -Dserver.address=0.0.0.0 -Dserver.port=${PORT:-10000} -jar /app/app.jar"]
