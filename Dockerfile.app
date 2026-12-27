FROM eclipse-temurin:17-jre-alpine

# adding user and group without root privelege
RUN addgroup -g 1000 -S spring \
    && adduser -u 1000 -S spring -G spring

WORKDIR /app
COPY --chown=1000:1000 target/social-media-post-app-0.0.1-SNAPSHOT.jar /app/app.jar

USER 1000:1000
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]