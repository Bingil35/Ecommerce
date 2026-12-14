FROM eclipse-temurin:25-jre
WORKDIR /app
RUN mkdir uploads && chown 10001:10001 uploads
COPY target/backend-*.jar app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
