import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.lang.reflect.*;
import com.android.tools.r8.*; import com.android.tools.r8.origin.Origin;
public class X {
  static List<Path> dex(Path d) throws Exception { try (var s=Files.walk(d)) { return s.filter(p->p.toString().endsWith(".dex")).sorted().toList(); } }
  public static void main(String[] a) { try { go(a); System.exit(0); } catch (Throwable t) { t.printStackTrace(); System.exit(1); } }
  static String directives(String op, Object... args) throws Exception {
    var n=new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand");
    return (String) java.lang.management.ManagementFactory.getPlatformMBeanServer().invoke(n, op, args.length==0?new Object[0]:new Object[]{args}, args.length==0?new String[0]:new String[]{String[].class.getName()}); }
  static void go(String[] a) throws Exception {
    if (a.length>2) { Path f=Files.createTempFile("d",".json"); Files.writeString(f,"[{match: \"com/android/tools/r8/*.*\", c2: {Exclude: true}}]"); System.out.println("### directive: "+directives("compilerDirectivesAdd", f.toString()).trim()); }
    String mode=a[1]; List<List<String>> cmds=new ArrayList<>();
    for (String l: Files.readAllLines(Path.of(a[0]))) { int i=l.indexOf("d8 --"); if (i>=0 && l.contains("--intermediate")) cmds.add(new ArrayList<>(List.of(l.substring(i+3).trim().split(" ")))); }
    long t0=System.nanoTime(); Path out=Files.createTempDirectory("x"); int cpus=Runtime.getRuntime().availableProcessors();
    Set<Path> all=new LinkedHashSet<>(); Path lib=null; String min=null; List<Path> jars=new ArrayList<>();
    for (var c:cmds) { jars.add(Path.of(c.get(c.size()-1))); for (int i=0;i<c.size();i++) { if(c.get(i).equals("--classpath")) all.add(Path.of(c.get(i+1))); if(c.get(i).equals("--lib")) lib=Path.of(c.get(i+1)); if(c.get(i).equals("--min-api")) min=c.get(i+1);} }
    jars.sort(Comparator.comparingLong((Path p)->p.toFile().length()).reversed());
    int m=Integer.parseInt(min); List<Path> dexes=new CopyOnWriteArrayList<>();
    if (mode.equals("single")) {
      D8.run(D8Command.builder().setMode(CompilationMode.DEBUG).setMinApiLevel(m).addLibraryFiles(lib).addProgramFiles(jars).setOutput(out, OutputMode.DexIndexed).build());
      System.out.printf("### %s: total %.1f s, %d jars, %d dex%n",mode,(System.nanoTime()-t0)/1e9,jars.size(),dex(out).size()); return;
    }
    boolean shared=mode.contains("shared"); boolean one=mode.contains("t1"); boolean pool=mode.contains("pool"); boolean seq=mode.contains("seq");
    ExecutorService work=Executors.newWorkStealingPool(cpus), one1=null;
    Map<Path,ClassFileResourceProvider> cp=new LinkedHashMap<>(); if (shared) for (Path p:all) cp.put(p,wrap(new ArchiveClassFileProvider(p)));
    ClassFileResourceProvider lp=shared?wrap(new ArchiveClassFileProvider(lib)):null; final Path flib=lib;
    ExecutorService ex=Executors.newFixedThreadPool(seq?1:cpus); List<Future<?>> fs=new ArrayList<>(); int n=0;
    for (Path j:jars) { Path o=Files.createDirectory(out.resolve(""+n++)); fs.add(ex.submit(()->{ long s=System.nanoTime();
      var b=D8Command.builder().setMode(CompilationMode.DEBUG).setMinApiLevel(m).setIntermediate(true).addProgramFiles(j).setOutput(o,OutputMode.DexIndexed).setGlobalSyntheticsOutput(o.resolve("globals.zip"));
      if (shared) { b.addLibraryResourceProvider(lp); for (var e:cp.entrySet()) if(!e.getKey().equals(j)) b.addClasspathResourceProvider(e.getValue()); }
      else { b.addLibraryFiles(flib); for (Path p:all) if(!p.equals(j)) b.addClasspathFiles(p); }
      if (one) { var e1=Executors.newSingleThreadExecutor(); D8.run(b.build(),e1); e1.shutdown(); } else if (pool) D8.run(b.build(),work); else D8.run(b.build());
      double d=(System.nanoTime()-s)/1e9; if(d>3) System.out.printf("   %.1f s at %.1f %s%n",d,(System.nanoTime()-t0)/1e9,j.getFileName()); return null; })); }
    for (var f:fs) f.get(); double d=(System.nanoTime()-t0)/1e9;
    Path mo=Files.createTempDirectory("m"); var mb=D8Command.builder().setMode(CompilationMode.DEBUG).setMinApiLevel(m).addLibraryFiles(lib).addProgramFiles(dex(out)).setOutput(mo,OutputMode.DexIndexed);
    try (var s=Files.walk(out)) { for (Path g:s.filter(p->p.endsWith("globals.zip")).toList()) mb.addGlobalSyntheticsFiles(g); }
    D8.run(mb.build()); System.out.printf("### %s: dex %.1f s, merge %.1f s, total %.1f s, %d jars%n",mode,d,(System.nanoTime()-t0)/1e9-d,(System.nanoTime()-t0)/1e9,jars.size()); System.exit(0);
  }
  static ClassFileResourceProvider wrap(ArchiveClassFileProvider p) { Set<String> d=p.getClassDescriptors(); Map<String,ProgramResource> c=new ConcurrentHashMap<>();
    return new ClassFileResourceProvider() { public Set<String> getClassDescriptors(){return d;} public ProgramResource getProgramResource(String s){return p.getProgramResource(s);} }; }
}
