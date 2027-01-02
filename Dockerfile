FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir out && javac -d out src/Main.java src/core/*.java src/games/*.java src/web/*.java src/db/*.java src/net/*.java

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY lib ./lib
COPY public ./public
EXPOSE 8080
CMD ["java", "-cp", "out:lib/h2.jar", "net.WebSocketServer"]
