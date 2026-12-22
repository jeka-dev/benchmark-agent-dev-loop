# One image per build tool: `--target jeka|maven|gradle`. Nothing else is installed, and no cache is warmed.
ARG JAVA_VERSION=21
FROM eclipse-temurin:${JAVA_VERSION}-jdk AS jdk

FROM node:22-bookworm-slim AS base
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl git unzip procps \
 && rm -rf /var/lib/apt/lists/*
ARG CLAUDE_CODE_VERSION
RUN npm install -g @anthropic-ai/claude-code@${CLAUDE_CODE_VERSION} && npm cache clean --force
ENV DISABLE_AUTOUPDATER=1 CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1 LANG=C.UTF-8
RUN mkdir /work && chown node:node /work
USER node
WORKDIR /work

# JeKa fetches the JDK by itself: none is installed.
FROM base AS jeka
ARG TOOL_VERSION
USER root
RUN curl -fsSL -o /tmp/jeka.zip https://github.com/jeka-dev/jeka/releases/download/${TOOL_VERSION}/distrib.zip \
 && mkdir /opt/jeka && unzip -q /tmp/jeka.zip -d /opt/jeka && rm /tmp/jeka.zip \
 && chmod +x /opt/jeka/bin/jeka
# not a symbolic link: the launcher looks for its jar next to the path it is called by
ENV PATH=/opt/jeka/bin:$PATH
USER node

FROM base AS with-jdk
COPY --from=jdk /opt/java/openjdk /opt/java/openjdk
ENV JAVA_HOME=/opt/java/openjdk PATH=/opt/java/openjdk/bin:$PATH

FROM with-jdk AS maven
ARG TOOL_VERSION
USER root
RUN curl -fsSL https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${TOOL_VERSION}/apache-maven-${TOOL_VERSION}-bin.tar.gz \
  | tar xz -C /opt && ln -s /opt/apache-maven-${TOOL_VERSION}/bin/mvn /usr/local/bin/mvn
USER node

FROM with-jdk AS gradle
ARG TOOL_VERSION
USER root
RUN curl -fsSL -o /tmp/g.zip https://services.gradle.org/distributions/gradle-${TOOL_VERSION}-bin.zip \
 && unzip -q /tmp/g.zip -d /opt && rm /tmp/g.zip && ln -s /opt/gradle-${TOOL_VERSION}/bin/gradle /usr/local/bin/gradle
USER node

# Runs the jar produced by the agent, for the acceptance test.
FROM jdk AS eval
WORKDIR /app

FROM python:3.13-slim AS gateway
COPY gateway.py /gateway.py
ENTRYPOINT ["python3", "-u", "/gateway.py"]
