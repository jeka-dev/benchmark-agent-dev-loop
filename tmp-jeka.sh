ts(){ while IFS= read -r l; do printf '%(%H:%M:%S)T %s\n' -1 "$l"; done; }
nproc; free -g | sed -n 2p
F=src/main/kotlin/com/example/bookmarks/Bookmarks.kt
t(){ local s=$(date +%s.%N); "${@:2}" 2>&1 | ts | grep -v '2K' | cut -c1-150; echo "### $1: $(echo "$(date +%s.%N) - $s" | bc 2>/dev/null || node -e "console.log(Date.now()/1000-$s)") s"; }
t first jeka project: test pack
t unchanged jeka project: test pack
echo '// a' >> $F; t one-file jeka project: test pack
echo '// b' >> $F; t one-file-pack jeka project: pack
echo '// c' >> src/test/kotlin/com/example/bookmarks/BookmarksTest.kt; t test-file jeka project: test pack
t test-file jeka project: test pack
echo '// d' >> $F; t one-file-own-jvm jeka project: test pack -Djeka.kotlin.compiler.inProcess=false
echo '// e' >> $F; t one-file-again jeka project: test pack
echo 'val x: Int = "a"' >> $F; t error jeka project: test pack
