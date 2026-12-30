# Builds both applications of the reference project, run by the smoke test
set -e
jeka project: test pack
mkdir -p dist
for app in expenses split; do cp $app/jeka-output/*.apk dist/$app-debug.apk; done
