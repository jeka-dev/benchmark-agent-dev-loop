#!/bin/sh
# Tests and builds both editions, into dist/free-debug.apk and dist/paid-debug.apk.
# With the argument "release": into dist/free-release.apk and dist/paid-release.apk, shrunk and signed with
# release.jks, whose password is in the environment variable WEATHER_PASSWORD. The mapping files go along with
# the APKs: they are needed to read the stack traces of these very builds.
# One after the other: they share jeka-output.
set -e
cd "$(dirname "$0")"
type=${1:-debug}
case $type in
    debug) set -- ;;
    release)
        : "${WEATHER_PASSWORD:?is needed to sign the release}"
        # Resolved by JeKa from WEATHER_PASSWORD, so that the password is not in the arguments of the process.
        set -- -D@android.buildType=RELEASE '-D@android.release.storePassword=${weather.password}' ;;
    *) echo "Usage: $0 [debug|release]" >&2; exit 2 ;;
esac
version=$(sed -n "s/^@project.version=//p" jeka.properties)
mkdir -p dist
for edition in free paid; do
    jeka project: test pack --clean -D@android.flavor=$edition "$@"
    cp jeka-output/com.example.weather.apk dist/$edition-$type.apk
    if [ "$type" = release ]; then cp jeka-output/android/mapping.txt "dist/$edition-release-$version-mapping.txt"; fi
done
