FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY src src
# Cache Maven partagé entre tous les services : les dépendances ne sont téléchargées qu'une fois
RUN --mount=type=cache,id=smartfaculty-m2,target=/root/.m2,sharing=locked mvn -q -B package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app && mkdir /app/cles && chown app /app/cles
USER app
COPY --from=build /src/target/app.jar app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
