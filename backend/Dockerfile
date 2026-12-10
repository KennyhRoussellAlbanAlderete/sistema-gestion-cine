# syntax=docker/dockerfile:1.7
# Una sola imagen para todo el backend: Maven compila los 11 módulos una vez
# y cada contenedor arranca el microservicio indicado en la variable SERVICE.
#   docker build -t cinesystem/backend backend
#   docker run -e SERVICE=eureka-server -p 8761:8761 cinesystem/backend

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q package -DskipTests \
 && mkdir /out \
 && for modulo in */; do \
      modulo=${modulo%/}; \
      [ "$modulo" = "cinema-common" ] && continue; \
      jar=$(ls "$modulo"/target/"$modulo"-*.jar 2>/dev/null | head -n 1); \
      [ -n "$jar" ] && cp "$jar" "/out/$modulo.jar"; \
    done \
 && ls /out

FROM eclipse-temurin:21-jre
RUN groupadd --system cine && useradd --system --gid cine cine
WORKDIR /app
COPY --from=build /out/ /app/
USER cine
# Memoria acotada: son 10 JVM en una sola máquina.
ENV JAVA_OPTS="-Xms64m -Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" \
    SERVICE=""
ENTRYPOINT ["sh", "-c", "if [ -z \"$SERVICE\" ]; then echo 'Indique SERVICE (por ejemplo auth-service)'; exit 1; fi; exec java $JAVA_OPTS -jar /app/$SERVICE.jar"]
