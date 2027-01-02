# The machine of a developer who already works on AntennaPod: the project, built and tested once with the tool of the image
# BASE. Its dependencies, the Android SDK and the JDK are there; no process is left running.
ARG BASE
FROM ${BASE}
USER root
# For JeKa, what 'sdkmanager --licenses' did for Gradle in BASE
RUN if [ -d /home/node/.jeka ]; then echo "@android.acceptLicense=true" >> /home/node/.jeka/global.properties; fi
USER node
COPY --chown=node:node project /work
ARG WARM_UP
# What a previous build of this image downloaded, or nothing (downloads.py)
ARG DOWNLOADS
RUN mkdir -p ${DOWNLOADS}
COPY --from=downloads --chown=node:node / ${DOWNLOADS}/
RUN cd /work && git init -q -b main && git config user.name Developer && git config user.email developer@example.com \
 && git add -A -f && git commit -q -m "AntennaPod 3.13.0-beta1" && git tag base \
 && for attempt in 1 2 3; do bash -c "${WARM_UP}" && break; [ $attempt = 3 ] && exit 1; sleep 45; done \
 && test -z "$(git status --short)"
