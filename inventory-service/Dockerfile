# Das JAR wird vorher mit ./mvnw package gebaut und hier nur hineinkopiert.
# So braucht der Image-Bau kein Internet und läuft auch offline schnell.
FROM eclipse-temurin:17-jre

WORKDIR /app
COPY target/inventory-service-0.0.1-SNAPSHOT.jar app.jar

# Nicht als root laufen lassen.
RUN useradd --system --create-home shop
USER shop

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
