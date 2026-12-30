nproc; s=$(date +%s); jeka project: pack --verbose > /tmp/v0.log 2>&1; sed 's/\x1b\[[0-9;]*[a-zA-Z]//g' /tmp/v0.log > /tmp/v.log; echo "### first build $(( $(date +%s)-s )) s"; grep -c 'intermediate' /tmp/v.log
R8=$(find ~/.jeka ~/.m2 -name 'r8-*.jar' 2>/dev/null | head -1); echo $R8; J=$(ls -d ~/.jeka/cache/jdks/*/bin 2>/dev/null | head -1); [ -n "$J" ] && PATH=$J:$PATH; mkdir /tmp/c; javac -cp $R8 -d /tmp/c X.java || exit 1
run(){ local n=$1 m=$2; shift 2; echo "[$n] $(timeout -s KILL 100 java "$@" -cp $R8:/tmp/c X /tmp/v.log $m 2>&1 | grep '###')"; }
java -XX:+PrintFlagsFinal -version 2>/dev/null | grep -E 'UseG1GC|UseSerialGC|UseParallelGC|MaxHeapSize'
for r in 1 2; do
for m in base t1 shared shared-t1 single; do run plain $m; done
run parallelgc base -XX:+UseParallelGC; run c1 base -XX:TieredStopAtLevel=1; run c1-parallelgc base -XX:TieredStopAtLevel=1 -XX:+UseParallelGC; run c1-pgc-shared-t1 shared-t1 -XX:TieredStopAtLevel=1 -XX:+UseParallelGC; run c1-pgc-single single -XX:TieredStopAtLevel=1 -XX:+UseParallelGC
done
sed 's/^ *//' /tmp/v.log | grep -nE '^(Task|> |[A-Z][a-z]+ing )|created at' | cut -c1-120 | head -60
