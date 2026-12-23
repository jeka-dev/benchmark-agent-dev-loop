#!/bin/bash
# fetch_snapshot.sh <repository> <version> <commit> <directory>
# Unpacks the distribution of a JeKa snapshot, after checking that it was built from the expected commit.
set -euo pipefail
repo=$1 version=$2 commit=$3 dir=$4

# 'master-SNAPSHOT' gives 'master-20261223.103000-1', the last one published
file_version() {
  local metadata timestamp number
  metadata=$(curl -fsSL --retry 5 "$repo/dev/jeka/$1/$version/maven-metadata.xml" | tr -d ' \r\n\t')
  timestamp=$(sed -E 's|.*<timestamp>([0-9.]+)</timestamp>.*|\1|' <<< "$metadata")
  number=$(sed -E 's|.*<buildNumber>([0-9]+)</buildNumber>.*|\1|' <<< "$metadata")
  [[ "$timestamp-$number" =~ ^[0-9]+\.[0-9]+-[0-9]+$ ]] || { echo "No timestamp in the metadata of $1" >&2; return 1; }
  echo "${version%-SNAPSHOT}-$timestamp-$number"
}

check_commit() {
  local found
  found=$(unzip -p "$1" META-INF/MANIFEST.MF | tr -d '\r' | sed -n 's/^Git-commit: *//p')
  echo "$2: commit $found"
  [ "$found" = "$commit" ] || { echo "Expected commit $commit: this snapshot is another version." >&2; exit 1; }
}

v=$(file_version jeka-core)
curl -fsSL --retry 5 -o /tmp/jeka.zip "$repo/dev/jeka/jeka-core/$version/jeka-core-$v-distrib.zip"
mkdir -p "$dir" && unzip -q /tmp/jeka.zip -d "$dir" && chmod +x "$dir/bin/jeka"
check_commit "$dir/bin/dev.jeka.jeka-core.jar" "jeka-core $v"
test -s "$dir/doc/llms-full.txt"

v=$(file_version springboot-plugin)
curl -fsSL --retry 5 -o /tmp/plugin.jar "$repo/dev/jeka/springboot-plugin/$version/springboot-plugin-$v.jar"
check_commit /tmp/plugin.jar "springboot-plugin $v"
rm /tmp/jeka.zip /tmp/plugin.jar
