# Images of the Android benchmark. `--target jeka|gradle|gateway`. No build cache is warmed.
ARG JAVA_VERSION=21
FROM eclipse-temurin:${JAVA_VERSION}-jdk AS jdk

# With the native libraries the Android emulator needs
FROM node:22-bookworm-slim AS base
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl git unzip procps \
    libasound2 libdbus-1-3 libdrm2 libgbm1 libgl1 libglib2.0-0 libnss3 libpulse0 libx11-6 libx11-xcb1 libxcb1 libxcb-cursor0 \
    libxcomposite1 libxcursor1 libxdamage1 libxext6 libxfixes3 libxi6 libxkbcommon0 libxkbfile1 libxrandr2 libxtst6 \
 && rm -rf /var/lib/apt/lists/*
ARG CLAUDE_CODE_VERSION
RUN npm install -g @anthropic-ai/claude-code@${CLAUDE_CODE_VERSION} && npm cache clean --force
ENV DISABLE_AUTOUPDATER=1 CLAUDE_CODE_DISABLE_BACKGROUND_TASKS=1 CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1 LANG=C.UTF-8
RUN mkdir /work && chown node:node /work
USER node
WORKDIR /work

FROM base AS with-jdk
COPY --from=jdk /opt/java/openjdk /opt/java/openjdk
ENV JAVA_HOME=/opt/java/openjdk PATH=/opt/java/openjdk/bin:$PATH

# JeKa and its Android plugin, built from a commit as the versions TOOL_VERSION and PLUGIN_VERSION: neither is released
FROM with-jdk AS jeka-build
ARG TOOL_VERSION
ARG JEKA_REF
USER root
ENV JEKA_USER_HOME=/tmp/jeka-home JEKA_JDK_HOME=/opt/java/openjdk
RUN apt-get update && apt-get install -y --no-install-recommends zip
# Nothing of it goes to the image of the agents (downloads.py)
COPY --from=downloads / /tmp/jeka-home/cache/maven-repo/
RUN git init -q /src/jeka && cd /src/jeka && git remote add origin https://github.com/jeka-dev/jeka \
 && git fetch -q --depth 1 origin ${JEKA_REF} && git checkout -q FETCH_HEAD && git tag ${TOOL_VERSION} \
 && bash bootstrap.sh project: pack maven: publishLocal \
 && test -s core/jeka-output/distrib/doc/llms-full.txt
ARG PLUGIN_VERSION
ARG PLUGIN_REF
RUN git init -q /src/plugin && cd /src/plugin && git remote add origin https://github.com/jeka-dev/android-plugin \
 && git fetch -q --depth 1 origin ${PLUGIN_REF} && git checkout -q FETCH_HEAD && git tag ${PLUGIN_VERSION} \
 && /src/jeka/core/jeka-output/distrib/bin/jeka -Djeka.version=. jekasrc: pack maven: publishLocal \
 && test -n "$(find /tmp/jeka-home/maven-publish-dir -name "android-plugin-${PLUGIN_VERSION}.jar")"

# As released versions: the plugins are found, and 'jeka.version' can name this one. JeKa downloads the JDK and the Android
# SDK by itself: none is installed.
FROM base AS jeka
ARG TOOL_VERSION
COPY --from=jeka-build /src/jeka/core/jeka-output/distrib /opt/jeka
COPY --from=jeka-build /src/plugin/README.md /opt/jeka-android-plugin/README.md
COPY --from=jeka-build --chown=node:node /tmp/jeka-home/maven-publish-dir /home/node/.jeka/maven-publish-dir
COPY --from=jeka-build --chown=node:node /src/jeka/core/jeka-output/distrib /home/node/.jeka/cache/distributions/${TOOL_VERSION}
USER root
# Else the scaffold writes the last version released on Maven Central in jeka.properties
RUN echo "@project.scaffold.jekaVersion=${TOOL_VERSION}" > /home/node/.jeka/global.properties \
 && chown node:node /home/node/.jeka /home/node/.jeka/global.properties /home/node/.jeka/cache /home/node/.jeka/cache/distributions
ENV PATH=/opt/jeka/bin:$PATH
USER node

# As the machine of an Android developer: JDK, SDK, emulator and system image installed, the same image as the default of JeKa.
FROM base AS gradle
ARG TOOL_VERSION
ARG CMDLINE_TOOLS=13114758
COPY --from=jdk /opt/java/openjdk /opt/java/openjdk
ENV JAVA_HOME=/opt/java/openjdk ANDROID_HOME=/opt/android-sdk
ENV PATH=/opt/java/openjdk/bin:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:/opt/android-sdk/emulator:$PATH
USER root
RUN curl -fsSL -o /tmp/g.zip https://services.gradle.org/distributions/gradle-${TOOL_VERSION}-bin.zip \
 && unzip -q /tmp/g.zip -d /opt && rm /tmp/g.zip && ln -s /opt/gradle-${TOOL_VERSION}/bin/gradle /usr/local/bin/gradle \
 && mkdir -p $ANDROID_HOME/cmdline-tools && chown -R node:node $ANDROID_HOME
USER node
RUN curl -fsSL -o /tmp/t.zip https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip \
 && unzip -q /tmp/t.zip -d /tmp/t && mv /tmp/t/cmdline-tools $ANDROID_HOME/cmdline-tools/latest && rm -r /tmp/t.zip /tmp/t \
 && (yes || true) | sdkmanager --licenses > /dev/null \
 && sdkmanager platform-tools emulator "platforms;android-36" "build-tools;36.0.0" "system-images;android-36;default;x86_64" > /dev/null

FROM python:3.13-slim AS gateway
COPY gateway.py /gateway.py
ENTRYPOINT ["python3", "-u", "/gateway.py"]
