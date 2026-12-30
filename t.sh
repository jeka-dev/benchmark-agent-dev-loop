cd /work; F=src/main/kotlin/com/example/bookmarks/Bookmarks.kt; T=src/test/kotlin/com/example/bookmarks/BookmarksTest.kt
t(){ local n=$1; shift; local s=$(date +%s%N); "$@" > /tmp/b.log 2>&1; local c=$?; echo "### $n: $(( ($(date +%s%N)-s)/1000000 )) ms (exit $c)"; grep -iE 'warn|error|incremental|\^' /tmp/b.log | head -${L:-6}; }
B="jeka project: test pack"; OFF=-Djeka.kotlin.compiler.incremental=false
t first $B; ls ~/.jeka/cache; du -sh ~/.jeka/cache/kotlin*; t unchanged $B
for i in 1 2 3; do echo "// $i" >> $F; t "one file" $B; done
for i in 4 5 6; do echo "// $i" >> $F; t "one file, turned off" $B $OFF; done
echo "// 7" >> $F; t "back on" $B; echo "// 8" >> $F; t "one file" $B
echo "// 9" >> $T; t "test only" $B; echo "// 10" >> $F; t "pack only" jeka project: pack
echo 'val x: Int = "a"' >> $F; L=12 t error $B; sed -i '$d' $F; t fixed $B
cp jeka-output/*.apk /tmp/ic.apk; rm -rf /tmp/a /tmp/b; mkdir /tmp/a /tmp/b; (cd jeka-output/classes; find . -name '*.class' | sort | xargs sha1sum) > /tmp/a/s; t clean $B --clean; (cd jeka-output/classes; find . -name '*.class' | sort | xargs sha1sum) > /tmp/b/s; cmp /tmp/a/s /tmp/b/s && echo "same classes as a clean build"; wc -l < /tmp/a/s
rm -rf ~/.jeka/cache/kotlinc* ~/.jeka/cache/kotlin-snapshots ~/.jeka/cache/maven-repo/org/jetbrains/kotlin jeka-output .jeka-work; t "no kotlin cache" $B
rm -rf ~/.jeka/cache/kotlinc* ~/.jeka/cache/kotlin-snapshots ~/.jeka/cache/maven-repo/org/jetbrains/kotlin jeka-output .jeka-work; t "no kotlin cache, turned off" $B $OFF
