nproc
gradle -q wrapper
F=src/main/kotlin/com/example/bookmarks/Bookmarks.kt
t(){ local s=$(date +%s.%N); "${@:2}" 2>&1 | tail -3; echo "### $1: $(node -e "console.log(Date.now()/1000-$s)") s"; }
t first ./gradlew testDebugUnitTest assembleDebug
t unchanged ./gradlew testDebugUnitTest assembleDebug
echo '// a' >> $F; t one-file ./gradlew testDebugUnitTest assembleDebug
echo '// b' >> $F; t one-file-pack ./gradlew assembleDebug
./gradlew --stop >/dev/null; echo '// c' >> $F; t cold-daemon ./gradlew testDebugUnitTest assembleDebug
