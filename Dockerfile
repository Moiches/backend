# Imagen de la aplicación en dos etapas: compila con el JDK 21 y corre en el JRE 21.

# Etapa 1: compilación con Maven Wrapper. Las pruebas y los chequeos de calidad corren en CI.
FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml checkstyle-suppressions.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 \
    sh ./mvnw -B -ntp package -DskipTests -Dcheckstyle.skip -Djacoco.skip
# Separa el jar en capas, de la que menos cambia a la que más, para aprovechar la caché.
RUN cp target/*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# Etapa 2: ejecución con un usuario sin privilegios.
FROM eclipse-temurin:21.0.13.1_2-jre-noble
RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "application.jar"]
