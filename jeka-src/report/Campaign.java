package report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/** The runs of one campaign, in the "web closed" series, as recorded by bench.py in results/[campaign]. */
record Campaign(String name, String model, String effort, String claudeCode, String java, Map<String, String> versions,
                List<String> steps, List<Run> runs, String note) {

    /** Same order everywhere in the report. */
    static final List<String> TOOLS = List.of("maven", "jeka", "gradle");

    private static final String SERIES = "closed";

    record Step(String name, double seconds, double tokens, double cost) {
    }

    /** A run counts in the figures when it succeeded with the measured version of the tool. */
    record Run(String tool, int number, String date, boolean success, boolean counted, double seconds, double buildSeconds,
               double tokens, double outputTokens, double cost, double turns, double builds, double failedBuilds, List<Step> steps) {
    }

    record Stat(double median, double min, double max, List<Double> values) {
    }

    static Campaign read(Path results, String name) {
        Path dir = results.resolve(name);
        Map<String, Object> manifest = Json.object(Json.parseObject(text(dir.resolve("campaign.json"))), "manifest");
        Map<String, String> versions = new LinkedHashMap<>();
        Json.object(manifest, "tools").keySet().forEach(
                tool -> versions.put(tool, (String) Json.object(Json.object(manifest, "tools"), tool).get("version")));
        Set<String> otherVersion = otherVersionRuns(dir.resolve("runs.csv"));
        List<Run> runs = new ArrayList<>();
        for (String tool : TOOLS) {
            try (Stream<Path> dirs = Files.list(dir.resolve(SERIES).resolve(tool))) {
                dirs.map(d -> d.resolve("result.json")).filter(Files::exists)
                        .map(f -> run(Json.parseObject(text(f)), otherVersion))
                        .sorted(Comparator.comparingInt(Run::number)).forEach(runs::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        Path note = dir.resolve("note.txt");
        return new Campaign(name, model((String) manifest.get("model")), (String) manifest.get("effort"),
                (String) manifest.get("claude_code_version"), (String) manifest.get("java_version"), versions,
                List.copyOf(Json.object(manifest, "steps").keySet()), runs, Files.exists(note) ? text(note).strip() : null);
    }

    List<Run> runs(String tool) {
        return runs.stream().filter(r -> r.tool.equals(tool)).toList();
    }

    Stat stat(String tool, ToDoubleFunction<Run> metric) {
        List<Double> values = runs(tool).stream().filter(Run::counted).map(metric::applyAsDouble).toList();
        if (values.isEmpty()) {
            throw new IllegalStateException("No successful run of " + tool + " in " + name);
        }
        double[] sorted = values.stream().mapToDouble(d -> d).sorted().toArray();
        int mid = sorted.length / 2;
        double median = sorted.length % 2 == 1 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2;
        return new Stat(median, sorted[0], sorted[sorted.length - 1], values);
    }

    /** Tools from the lowest median to the highest. */
    List<String> ranking(ToDoubleFunction<Run> metric) {
        return TOOLS.stream().sorted(Comparator.comparingDouble(t -> stat(t, metric).median())).toList();
    }

    private static Run run(Map<String, Object> r, Set<String> otherVersion) {
        String tool = (String) r.get("tool");
        int number = (int) Json.number(r, "run");
        boolean success = Boolean.TRUE.equals(r.get("success"));
        Map<String, Object> tokens = Json.object(r, "tokens");
        List<Step> steps = Json.objects(r, "steps").stream().map(s -> new Step((String) s.get("step"), Json.number(s, "seconds"),
                Json.number(Json.object(s, "tokens"), "total"), Json.number(s, "cost_usd"))).toList();
        return new Run(tool, number, (String) r.get("date"), success, success && !otherVersion.contains(tool + number),
                Json.number(r, "seconds"), Json.number(r, "build_seconds"), Json.number(tokens, "total"), Json.number(tokens, "output"),
                Json.number(r, "cost_usd"), Json.number(r, "turns"), Json.number(r, "builds"), Json.number(r, "failed_builds"), steps);
    }

    /** Runs where the agent switched its project to another version of the tool: bench.py finds them, and leaves them out too. */
    private static Set<String> otherVersionRuns(Path csv) {
        List<String[]> lines = text(csv).lines().map(l -> l.split(",", -1)).toList();
        List<String> head = Arrays.asList(lines.get(0));
        int series = head.indexOf("series"), tool = head.indexOf("tool"), run = head.indexOf("run"), other = head.indexOf("other_version");
        Set<String> result = new HashSet<>();
        lines.stream().skip(1).filter(l -> l[series].equals(SERIES) && !l[other].isEmpty()).forEach(l -> result.add(l[tool] + l[run]));
        return result;
    }

    /** claude-opus-5-6 gives Opus 5.6 */
    private static String model(String id) {
        String[] parts = id.replace("claude-", "").split("-", 2);
        return Character.toUpperCase(parts[0].charAt(0)) + parts[0].substring(1) + " " + parts[1].replace('-', '.');
    }

    private static String text(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
