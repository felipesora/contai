# ---------- Estágio 1: build ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copia primeiro só o que define as dependências: se o pom.xml não mudar,
# o Docker reaproveita esta camada e não baixa tudo de novo
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src/ src/

# O cache do ~/.m2 sobrevive entre builds (BuildKit); testes já rodam no CI
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B package -DskipTests \
 && cp target/*.jar app.jar

# ---------- Estágio 2: runtime ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Usuário sem privilégios: se alguém explorar a aplicação, não vira root no container
RUN groupadd --system app && useradd --system --gid app --no-create-home app

COPY --from=build /app/app.jar app.jar

USER app

# A imagem declara o próprio perfil, sem depender só do spring.profiles.default
ENV SPRING_PROFILES_ACTIVE=prod

EXPOSE 8080

# MaxRAMPercentage: a JVM usa até 75% do limite de memória do container
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]