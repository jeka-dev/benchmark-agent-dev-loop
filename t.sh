nproc; s=$(date +%s); jeka project: pack --verbose > /tmp/v0.log 2>&1; sed 's/\x1b\[[0-9;]*[a-zA-Z]//g' /tmp/v0.log > /tmp/v.log; echo "### first build $(( $(date +%s)-s )) s"; grep -c 'intermediate' /tmp/v.log
R8=$(find ~/.jeka ~/.m2 -name 'r8-*.jar' 2>/dev/null | head -1); echo $R8; J=$(ls -d ~/.jeka/cache/jdks/*/bin 2>/dev/null | head -1); [ -n "$J" ] && PATH=$J:$PATH; mkdir /tmp/c; javac -cp $R8 -d /tmp/c X.java || exit 1
run(){ local n=$1 m=$2; shift 2; echo "[$n] $(timeout -s KILL 100 java "$@" -cp $R8:/tmp/c X /tmp/v.log $m 2>&1 | grep '###')"; }
run2(){ echo "[directive] $(timeout -s KILL 100 java -cp $R8:/tmp/c X /tmp/v.log $1 d 2>&1 | grep -E '###|Exception' | tr '\n' ' ' | cut -c1-400)"; }
run2 base; run2 shared-t1; run2 base
F=src/main/kotlin/com/example/bookmarks/Bookmarks.kt; n=0
b(){ local s=$(date +%s%N); jeka project: test pack > /tmp/b.log 2>&1 || tail -5 /tmp/b.log; echo "### $1: $(( ($(date +%s%N)-s)/1000000 )) ms"; }
b warm
for r in 1 2 3; do
unset JEKA_OPTS; n=$((n+1)); echo "// $n" >> $F; b one-file; 
export JEKA_OPTS="-XX:TieredStopAtLevel=1"; n=$((n+1)); echo "// $n" >> $F; b one-file-c1
export JEKA_OPTS="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC"; n=$((n+1)); echo "// $n" >> $F; b one-file-c1-serial
export JEKA_OPTS="-XX:+UseSerialGC"; n=$((n+1)); echo "// $n" >> $F; b one-file-serial
done
for r in 1 2; do
clean(){ rm -rf ~/.jeka/cache/android/dex jeka-output .jeka-work; }
unset JEKA_OPTS; clean; b empty-dex-cache; export JEKA_OPTS="-XX:TieredStopAtLevel=1"; clean; b empty-dex-cache-c1; done
