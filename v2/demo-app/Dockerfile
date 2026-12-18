# Imagen del estándar para servicios Java: JRE (no JDK), usuario sin root, versión como etiqueta.
FROM eclipse-temurin:21-jre
ARG VERSION=dev
LABEL org.opencontainers.image.version=$VERSION \
      org.opencontainers.image.source="https://github.com/CHANGE_ME/demo-app"
WORKDIR /app
COPY target/*.jar app.jar
USER 1001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
