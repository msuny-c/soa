FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY services/mule-esb/ ./
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -DskipAST=true package

FROM eclipse-temurin:17-jdk-noble
ARG MULE_VERSION=4.12.0
ARG MULE_MD5=e5ac9b600256480a67cdb753ea62f156
RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get upgrade -y \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && curl -fsSL "https://repository.mulesoft.org/nexus/service/local/repositories/releases/content/org/mule/distributions/mule-standalone/${MULE_VERSION}/mule-standalone-${MULE_VERSION}.tar.gz" -o /tmp/mule.tar.gz \
    && printf '%s  %s\n' "$MULE_MD5" /tmp/mule.tar.gz | md5sum -c - \
    && mkdir -p /opt/mule \
    && tar -xzf /tmp/mule.tar.gz -C /opt/mule --strip-components=1 \
    && rm /tmp/mule.tar.gz \
    && sed -i -e 's/^wrapper.java.initmemory=.*/wrapper.java.initmemory=128/' \
              -e 's/^wrapper.java.maxmemory=.*/wrapper.java.maxmemory=512/' /opt/mule/conf/wrapper.conf
COPY --from=build /src/target/*-mule-application.jar /opt/mule/apps/
WORKDIR /opt/mule
ENTRYPOINT ["bin/mule", "console"]
