FROM gradle:jdk21 AS build
WORKDIR /app
COPY . .
RUN gradle buildFatJar --no-daemon -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/finance-ai.jar app.jar
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k"
EXPOSE 8080
USER 1000
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
