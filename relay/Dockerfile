# Aqua relay: passes sealed messages and calls between Aqua players. Nothing is written to disk.
# Build from the root of the repository:  docker build -f relay/Dockerfile -t aqua-relay .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY src/main/java/dev/aqua/relay dev/aqua/relay
RUN javac -d /out dev/aqua/relay/*.java

FROM eclipse-temurin:21-jre
COPY --from=build /out /app
USER 1000
ENV PORT=8787
EXPOSE 8787
# Hosts with their own address for each app (Fly, Render, Railway, ...) set PORT and add the TLS (wss://).
CMD ["sh", "-c", "exec java -Xmx256m -cp /app dev.aqua.relay.RelayServer --port $PORT --behind-proxy true"]
