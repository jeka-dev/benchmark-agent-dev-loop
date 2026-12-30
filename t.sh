nproc; s=$(date +%s); jeka project: pack --verbose > /tmp/v0.log 2>&1; sed 's/\x1b\[[0-9;]*[a-zA-Z]//g' /tmp/v0.log > /tmp/v.log; echo "### first build $(( $(date +%s)-s )) s"; grep -c 'intermediate' /tmp/v.log
R8=$(find ~/.jeka ~/.m2 -name 'r8-*.jar' 2>/dev/null | head -1); echo $R8; J=$(ls -d ~/.jeka/cache/jdks/*/bin 2>/dev/null | head -1); [ -n "$J" ] && PATH=$J:$PATH; mkdir /tmp/c; javac -cp $R8 -d /tmp/c X.java || exit 1
for r in 1 2; do for m in base t1 pool shared shared-t1 shared-pool shared-seq single; do timeout -s KILL 100 java -Xmx3g -cp $R8:/tmp/c X /tmp/v.log $m 2>&1 | grep -vE '^(Warning|Info)' | cut -c1-260 | head -14; done; done
grep -n "Dexing\|d8 " /tmp/v.log | cut -c1-60 | head -3
