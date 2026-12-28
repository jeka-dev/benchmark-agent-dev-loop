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
ENV DISABLE_AUTOUPDATER=1 CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1 LANG=C.UTF-8
RUN mkdir /work && chown node:node /work
USER node
WORKDIR /work

# JeKa downloads the JDK and the Android SDK by itself: none is installed.
FROM base AS jeka-only
ARG TOOL_VERSION
USER root
RUN curl -fsSL -o /tmp/jeka.zip https://github.com/jeka-dev/jeka/releases/download/${TOOL_VERSION}/distrib.zip \
 && mkdir /opt/jeka && unzip -q /tmp/jeka.zip -d /opt/jeka && rm /tmp/jeka.zip && chmod +x /opt/jeka/bin/jeka
ENV PATH=/opt/jeka/bin:$PATH
USER node

# The Android plugin is not released: built from a commit, as the version PLUGIN_VERSION
FROM jeka-only AS plugin-build
ARG PLUGIN_VERSION
ARG PLUGIN_REF
COPY --from=jdk /opt/java/openjdk /opt/java/openjdk
USER root
ENV JAVA_HOME=/opt/java/openjdk JEKA_JDK_HOME=/opt/java/openjdk JEKA_USER_HOME=/tmp/jeka-home
RUN git init -q /src && cd /src && git remote add origin https://github.com/jeka-dev/android-plugin \
 && git fetch -q --depth 1 origin ${PLUGIN_REF} && git checkout -q FETCH_HEAD && git tag ${PLUGIN_VERSION} \
 && jeka -Djeka.version=. jekasrc: pack maven: publishLocal \
 && test -n "$(find /tmp/jeka-home/maven-publish-dir -name "android-plugin-${PLUGIN_VERSION}.jar")"

FROM jeka-only AS jeka
COPY --from=plugin-build --chown=node:node /tmp/jeka-home/maven-publish-dir /home/node/.jeka/maven-publish-dir
COPY --from=plugin-build /src/README.md /opt/jeka-android-plugin/README.md
USER root
RUN chown node:node /home/node/.jeka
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
