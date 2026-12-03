# Lumière Astrale: a imagem traz a Swiss Ephemeris compilada do codigo oficial, os
# arquivos de efemerides de 1800 a 2399, as cidades do GeoNames e o codigo-fonte
# deste servico (servido em /codigo-fonte, como a AGPL pede).

# ---- a Swiss Ephemeris ----
FROM debian:bookworm-slim AS swisseph
ARG SWISSEPH_COMMIT=6cf69dd97018c810f7bcc0f130cc87ea55ac836f
RUN apt-get update && apt-get install -y --no-install-recommends gcc libc6-dev make git ca-certificates && rm -rf /var/lib/apt/lists/*
# so' o commit fixado, sem o historico inteiro (que e' grande)
RUN git init -q /src && cd /src && git remote add origin https://github.com/aloistr/swisseph.git \
 && git fetch -q --depth 1 origin ${SWISSEPH_COMMIT} && git checkout -q FETCH_HEAD \
 && make -s libswe.so \
 && mkdir -p /out/ephe && cp libswe.so LICENSE /out/ \
 && cp ephe/sepl_18.se1 ephe/semo_18.se1 ephe/seas_18.se1 /out/ephe/

# ---- as cidades ----
FROM debian:bookworm-slim AS geonames
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip ca-certificates && rm -rf /var/lib/apt/lists/*
RUN mkdir -p /out && cd /out \
 && curl -fsSLO https://download.geonames.org/export/dump/cities1000.zip \
 && curl -fsSLO https://download.geonames.org/export/dump/admin1CodesASCII.txt \
 && unzip -q cities1000.zip && rm cities1000.zip

# ---- o programa ----
FROM maven:3.9-eclipse-temurin-25 AS programa
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline -DskipTests
COPY src src
RUN mvn -q -DskipTests package
COPY LICENSE README.md Dockerfile docker-compose.yml .gitignore ./
RUN tar czf /app/lumiere-astrale-fonte.tar.gz --transform 's,^,lumiere-astrale/,' \
      pom.xml src LICENSE README.md Dockerfile docker-compose.yml .gitignore

# ---- a imagem ----
FROM eclipse-temurin:25-jre
RUN apt-get update && apt-get install -y --no-install-recommends fontconfig && rm -rf /var/lib/apt/lists/* \
 && useradd --system --home /opt/astrale astrale && mkdir -p /dados && chown astrale /dados
COPY --from=swisseph /out /opt/astrale/swisseph
COPY --from=geonames /out /opt/astrale/geonames
COPY --from=programa /app/target/lumiere-astrale.jar /opt/astrale/lumiere-astrale.jar
COPY --from=programa /app/lumiere-astrale-fonte.tar.gz /opt/astrale/lumiere-astrale-fonte.tar.gz
ENV ASTRALE_BANCO=/dados/astrale.db ASTRALE_COPIAS=/dados/copias
USER astrale
EXPOSE 8300
VOLUME /dados
ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true", "-XX:MaxRAMPercentage=70", "-jar", "/opt/astrale/lumiere-astrale.jar"]
