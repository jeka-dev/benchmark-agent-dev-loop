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

# JeKa built from its sources, at a commit, as the release TOOL_VERSION would be: to measure what is not released yet.
FROM with-jdk AS jeka-build
ARG TOOL_VERSION
ARG JEKA_REF
USER root
ENV JEKA_USER_HOME=/tmp/jeka-home JEKA_JDK_HOME=/opt/java/openjdk
RUN apt-get update && apt-get install -y --no-install-recommends zip
RUN git init -q /src && cd /src && git remote add origin https://github.com/jeka-dev/jeka \
 && git fetch -q --depth 1 origin ${JEKA_REF} && git checkout -q FETCH_HEAD && git tag ${TOOL_VERSION} \
 && bash bootstrap.sh project: pack maven: publishLocal \
 && test -s core/jeka-output/distrib/doc/llms-full.txt

# As a released version: its plugins are found, and 'jeka.version' can name it. No JDK, no other cache.
FROM base AS jeka-source
ARG TOOL_VERSION
COPY --from=jeka-build /src/core/jeka-output/distrib /opt/jeka
COPY --from=jeka-build --chown=node:node /tmp/jeka-home/maven-publish-dir /home/node/.jeka/maven-publish-dir
COPY --from=jeka-build --chown=node:node /src/core/jeka-output/distrib /home/node/.jeka/cache/distributions/${TOOL_VERSION}
USER root
# Else the scaffold writes the last version released on Maven Central in jeka.properties
RUN echo "@project.scaffold.jekaVersion=${TOOL_VERSION}" > /home/node/.jeka/global.properties \
 && chown node:node /home/node/.jeka /home/node/.jeka/global.properties /home/node/.jeka/cache /home/node/.jeka/cache/distributions
ENV PATH=/opt/jeka/bin:$PATH
USER node

# JeKa published as a snapshot: the build fails if JeKa or its Spring Boot plugin doesn't come from the commit JEKA_REF.
# The agent gets it as a user would: the plugins are downloaded from the snapshot repository, set in global.properties.
# Maven Central comes first: JeKa downloads its released versions from the first repository. The scaffold would then write
# the last released version in jeka.properties: its version is set.
FROM base AS jeka-snapshot
ARG TOOL_VERSION
ARG JEKA_REF
ARG SNAPSHOTS=https://central.sonatype.com/repository/maven-snapshots
COPY fetch_snapshot.sh /tmp/fetch_snapshot.sh
USER root
RUN bash /tmp/fetch_snapshot.sh "$SNAPSHOTS" "$TOOL_VERSION" "$JEKA_REF" /opt/jeka && rm /tmp/fetch_snapshot.sh \
 && mkdir -p /home/node/.jeka/cache/distributions && cp -r /opt/jeka /home/node/.jeka/cache/distributions/${TOOL_VERSION} \
 && printf '%s\n' "jeka.repos.download=mavenCentral, $SNAPSHOTS" "@project.scaffold.jekaVersion=${TOOL_VERSION}" > /home/node/.jeka/global.properties \
 && chown -R node:node /home/node/.jeka
ENV PATH=/opt/jeka/bin:$PATH
USER node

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
