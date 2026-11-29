# Etapa 1: compila o front em Angular (TypeScript) para arquivos estáticos.
FROM node:22-alpine AS front
WORKDIR /front
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# Etapa 2: empacota o Spring Boot já com o front dentro de /static.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
# Troca a interface antiga (HTML/JS puro, mantida só para os testes e como reserva) pelo build do Angular.
RUN rm -rf src/main/resources/static/*
COPY --from=front /front/dist/sentinela-pix/browser/ ./src/main/resources/static/
RUN mvn -q -B package -DskipTests

# Etapa 3: imagem final, só com o Java e o jar.
FROM eclipse-temurin:17
WORKDIR /app
COPY --from=build /app/target/pix-seguro-0.1.0.jar app.jar
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
