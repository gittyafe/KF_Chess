FROM maven:3.9-eclipse-temurin-22 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -DskipTests compile dependency:copy-dependencies -DincludeScope=runtime

FROM eclipse-temurin:22-jre
WORKDIR /app
COPY --from=build /src/target/classes ./classes
COPY --from=build /src/target/dependency ./lib
EXPOSE 8080
ENTRYPOINT ["java", "-cp", "classes:lib/*", "org.example.network.server.connection.ServerApplication"]
