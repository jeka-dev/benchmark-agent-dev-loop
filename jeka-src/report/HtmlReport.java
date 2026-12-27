package report;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import report.Campaign.Run;
import report.Campaign.Stat;
import report.Campaign.Step;

/** Renders the campaigns as one HTML page, each series apart. Every figure and every ranking sentence is computed from the runs. */
final class HtmlReport {

    private static final String REPO = "https://github.com/jeka-dev/benchmark-agent-dev-loop";

    private static final Map<String, String> NAMES = Map.of("maven", "Maven", "jeka", "JeKa", "gradle", "Gradle");

    private static final Map<String, String> STEPS = Map.of(
            "1-create", "Create a Spring Boot REST API",
            "2-csv", "Export and import CSV",
            "3-rules", "Change business rules",
            "4-mapstruct", "Add MapStruct",
            "5-concurrency", "Fix a concurrency bug",
            "6-custom-build", "Fetch and embed resources",
            "7-codegen", "Generate code from JSON",
            "8-signature", "Sign the list of libraries");

    private static final Map<String, String> EXERCISES = Map.of(
            "1-create", "discovery of the tool, build from scratch",
            "2-csv", "new dependency, new feature",
            "3-rules", "existing tests that break",
            "4-mapstruct", "annotation processor in the build",
            "5-concurrency", "reproduce and debug",
            "6-custom-build", "custom build task",
            "7-codegen", "custom task before the compilation, with libraries",
            "8-signature", "custom task after the jar, with libraries");

    private record Metric(String label, String best, ToDoubleFunction<Run> get, DoubleFunction<String> format) {
    }

    private static final Metric TIME = new Metric("Time, whole session", "Fastest", Run::seconds, HtmlReport::seconds);
    private static final Metric TOKENS = new Metric("Total tokens", "Fewest tokens", Run::tokens, HtmlReport::tokens);
    private static final Metric COST = new Metric("Cost at API list prices", "Cheapest", Run::cost, HtmlReport::dollars);
    private static final Metric BUILD_TIME = new Metric("Time spent in build commands", "", Run::buildSeconds, HtmlReport::seconds);
    private static final Metric OUTPUT = new Metric("Output tokens, thinking included", "", Run::outputTokens, HtmlReport::tokens);
    private static final Metric FAILED = new Metric("Failed builds", "", Run::failedBuilds, HtmlReport::count);
    private static final List<Metric> HEADLINES = List.of(TIME, TOKENS, COST);
    private static final List<Metric> METRICS = List.of(TIME, TOKENS, COST, BUILD_TIME, OUTPUT, FAILED);

    /** One item per campaign and per series. */
    private final List<Campaign> campaigns;
    private final String css;
    private final Campaign first;

    HtmlReport(List<Campaign> campaigns, String css) {
        this.campaigns = campaigns;
        this.css = css;
        if (campaigns.isEmpty()) {
            throw new IllegalArgumentException("No campaign has a run of each tool in the same series");
        }
        this.first = campaigns.get(0);
        for (Campaign c : campaigns) {
            if (!c.versions().equals(first.versions()) || !c.steps().equals(first.steps())) {
                throw new IllegalArgumentException(c.name() + " and " + first.name() + " have different tool versions or steps");
            }
        }
    }

    String render() {
        String models = each(campaigns.stream().map(Campaign::model).distinct().toList(), " and ", m -> m);
        String date = each(series(), ", ", s -> date(s) + (bothSeries() ? " (web " + s + ")" : ""));
        return """
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="dark">
                <meta name="theme-color" content="#0f1216">
                <meta name="description" content="What it costs an AI agent, in time and tokens, to create and evolve a Spring Boot application with Maven, JeKa and Gradle.">
                <title>Agent Development Loop: Maven, JeKa and Gradle</title>
                <link rel="preconnect" href="https://fonts.googleapis.com">
                <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
                <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Schibsted+Grotesk:wght@500;600;700&family=Source+Sans+3:wght@400;600&family=JetBrains+Mono:wght@400;500&display=swap">
                <style>
                """ + css + """
                </style>
                </head>
                <body>
                <div class="page">
                <header class="masthead">
                  <div class="label">JeKa project · Benchmark report</div>
                  <h1>Agent Development Loop: Maven, JeKa and Gradle</h1>
                  <p class="lede">What does it cost an AI agent, in time and in tokens, to create an application and make it evolve
                    with each build tool? The same session of %d steps, run several times with %s.</p>
                  <p class="intro"><strong>JeKa starts with a handicap: the models hardly know it.</strong> Maven and Gradle have been all over
                    their training data for years, JeKa is almost absent from it. JeKa makes up for this with a guide for AI agents,
                    shipped with the tool and read from the command line (<code>jeka --llms</code>): it matches the installed version and needs
                    no web access. The agent is not told about it: it finds it in the help of JeKa, and the tokens spent reading it are counted.</p>
                  <div class="meta-row">%s</div>
                </header>
                <nav class="toc" aria-label="Contents"><ol>
                  <li><a href="#summary"><span class="n">1</span>Summary</a></li>
                  <li><a href="#setup"><span class="n">2</span>Setup</a></li>
                  <li><a href="#results"><span class="n">3</span>Results</a></li>
                  <li><a href="#steps"><span class="n">4</span>Step by step</a></li>
                  <li><a href="#runs"><span class="n">5</span>Every run</a></li>
                  <li><a href="#method"><span class="n">6</span>Method and limits</a></li>
                  <li><a href="#reproduce"><span class="n">7</span>Reproduce</a></li>
                </ol></nav>
                """.formatted(first.steps().size(), models, meta(date))
                + section(1, "summary", "Summary", summary())
                + section(2, "setup", "Setup", setup())
                + section(3, "results", "Results", results())
                + section(4, "steps", "Step by step", steps())
                + section(5, "runs", "Every run", everyRun())
                + section(6, "method", "Method and limits", method())
                + section(7, "reproduce", "Reproduce and data", reproduce())
                + """
                <footer>
                  <p>Agent Development Loop · campaigns of %s · <a href="%s">jeka-dev/benchmark-agent-dev-loop</a></p>
                  <p>Published by the JeKa project. Maven and Gradle are trademarks of their respective owners.</p>
                </footer>
                </div>
                <div class="tip" id="tip" role="tooltip"></div>
                <script>
                (function () {
                  const tip = document.getElementById("tip");
                  document.addEventListener("pointermove", e => {
                    const at = e.target.closest("[data-tip]");
                    tip.classList.toggle("on", !!at);
                    if (!at) return;
                    tip.textContent = at.dataset.tip;
                    tip.style.left = Math.max(8, Math.min(e.clientX + 14, innerWidth - tip.offsetWidth - 8)) + "px";
                    tip.style.top = Math.max(8, Math.min(e.clientY + 14, innerHeight - tip.offsetHeight - 8)) + "px";
                  });
                  document.addEventListener("pointerleave", () => tip.classList.remove("on"));
                })();
                </script>
                </body>
                </html>
                """.formatted(date, REPO);
    }

    private String date(String series) {
        return of(series).stream().flatMap(c -> c.runs().stream()).map(r -> r.date().substring(0, 10)).max(String::compareTo).orElseThrow();
    }

    // ---------------------------------------------------------------- series

    private List<String> series() {
        return Campaign.SERIES.stream().filter(s -> !of(s).isEmpty()).toList();
    }

    private List<Campaign> of(String series) {
        return campaigns.stream().filter(c -> c.series().equals(series)).toList();
    }

    private boolean bothSeries() {
        return series().size() > 1;
    }

    /** The same content for each series, one after the other. No heading when there is only one. */
    private String bySeries(Function<List<Campaign>, String> render) {
        return each(series(), "", s -> !bothSeries() ? render.apply(of(s))
                : "<div class=\"series\"><h3>Web " + s + " <small>" + (s.equals("closed") ? "the agent reaches only the hosts that builds need"
                : "the agent can also search and read the web") + "</small></h3>" + render.apply(of(s)) + "</div>");
    }

    /** The model, with the series when the report has both. */
    private String title(Campaign c) {
        return c.model() + (bothSeries() ? " · web " + c.series() : "");
    }

    private String meta(String date) {
        List<String> items = new ArrayList<>(List.of("<strong>Measured</strong> " + date));
        Campaign.TOOLS.forEach(t -> items.add("<strong>" + NAMES.get(t) + "</strong> " + first.versions().get(t)));
        items.add("<strong>Java</strong> " + first.java());
        items.add("<strong>Models</strong> " + each(campaigns.stream().map(c -> c.model() + " (" + c.effort() + " effort)").distinct().toList(), ", ", m -> m));
        items.add("<strong>Sources</strong> <a href=\"" + REPO + "\">jeka-dev/benchmark-agent-dev-loop</a>");
        return each(items, "", i -> "<span>" + i + "</span>");
    }

    private static String section(int number, String id, String title, String body) {
        return """
                <section id="%s" aria-labelledby="h-%s">
                <div class="section-head"><div class="label">%d</div><h2 id="h-%s">%s</h2></div>
                %s
                </section>
                """.formatted(id, id, number, id, title, body);
    }

    // ---------------------------------------------------------------- 1. summary

    private String summary() {
        return bySeries(this::summary) + "<p class=\"note\">Medians over the successful runs.</p>";
    }

    private String summary(List<Campaign> campaigns) {
        String tiles = each(campaigns, "", c -> each(HEADLINES, "", m -> {
            List<String> rank = c.ranking(m.get);
            return """
                    <div class="finding"><div class="label">%s · %s</div>
                    <div class="figure">%s <small>%s</small></div><p>%s</p></div>
                    """.formatted(m.best, title(c), median(c, m, rank.get(0)), NAMES.get(rank.get(0)),
                    each(rank.subList(1, rank.size()), ", ", t -> median(c, m, t) + " with " + NAMES.get(t)) + ".");
        }));
        return "<div class=\"abstract\">" + each(campaigns, "", c -> "<p>" + sentence(c) + "</p>")
                + "<p>" + success(campaigns) + "</p></div><div class=\"findings\">" + tiles + "</div>";
    }

    private String sentence(Campaign c) {
        List<String> time = c.ranking(TIME.get);
        List<String> tokens = c.ranking(TOKENS.get);
        String fast = time.get(0);
        String next = time.get(1);
        boolean overlap = c.stat(fast, TIME.get).max() >= c.stat(next, TIME.get).min();
        return "<strong>" + c.model() + "</strong>: sessions were the fastest with " + NAMES.get(fast) + ", " + less(c, TIME, fast, next)
                + " less time than with " + NAMES.get(next)
                + (overlap ? ", although the ranges of the two overlap" : ", and even its slowest run was faster than all of " + NAMES.get(next) + "'s") + ". "
                + NAMES.get(tokens.get(0)) + " used the fewest tokens and " + NAMES.get(tokens.get(2)) + " the most, "
                + percent(c.stat(tokens.get(2), TOKENS.get).median() / c.stat(tokens.get(0), TOKENS.get).median() - 1) + " more.";
    }

    private static String less(Campaign c, Metric m, String a, String b) {
        return percent(1 - c.stat(a, m.get).median() / c.stat(b, m.get).median());
    }

    private static String success(List<Campaign> campaigns) {
        long all = campaigns.stream().mapToLong(c -> c.runs().size()).sum();
        long good = campaigns.stream().flatMap(c -> c.runs().stream()).filter(Run::success).count();
        return (good == all ? "All " + all + " sessions" : good + " of the " + all + " sessions")
                + " went through every step with an application that passes the acceptance tests.";
    }

    // ---------------------------------------------------------------- 2. setup

    private String setup() {
        return """
                <p class="prose">The agent is Claude Code %s, headless, in a new container and an empty directory: no memory, no instructions
                  file, no hint on how to use the build tool. It gets the same prompts for the three tools, one after the other in the same session,
                  without knowing the next ones. %s, and caches are empty at the start.</p>
                <div class="table-wrap"><table><thead><tr><th>Step</th><th>What it exercises</th></tr></thead><tbody>%s</tbody></table></div>
                """.formatted(first.claudeCode(), access(), each(first.steps(), "", s -> "<tr><td><a href=\"" + REPO + "/blob/main/scenario/" + s + ".md\">"
                + stepName(s) + "</a></td><td>" + EXERCISES.getOrDefault(s, "") + "</td></tr>"));
    }

    private String access() {
        String closed = "can only reach the hosts that builds need";
        String open = "can also search and read the web";
        return bothSeries() ? "Two series are measured, and reported apart. <em>Web closed</em>: it " + closed + ". <em>Web open</em>: it " + open
                + ". In both, the session is the same" : "It " + (series().contains("closed") ? closed : open);
    }

    private static String stepName(String step) {
        return step.charAt(0) + ". " + STEPS.getOrDefault(step, step);
    }

    // ---------------------------------------------------------------- 3. results

    private String results() {
        return "<p class=\"prose\">Bars are medians, and each dot is one run. The figures on the right are the median, then the lowest and "
                + "highest run. Lower is better everywhere." + sameScale() + "</p>" + legend()
                + bySeries(of -> "<div class=\"multiples\">" + each(METRICS, "", m -> chart(of, m)) + "</div>")
                + "<p class=\"note\">Total tokens are mostly cache reads, billed much less than the others: this is why the gaps in cost are smaller "
                + "than the gaps in tokens.</p>";
    }

    private String sameScale() {
        return bothSeries() ? " The scales are the same in the two series." : "";
    }

    private String chart(List<Campaign> shown, Metric m) {
        double max = campaigns.stream().flatMap(c -> Campaign.TOOLS.stream().map(t -> c.stat(t, m.get).max()))
                .mapToDouble(d -> d).max().orElseThrow();
        double scale = max == 0 ? 0 : 100 / max;
        return "<div class=\"chart\"><div class=\"chart-title\"><h3>" + m.label + "</h3></div><div class=\"bars\">"
                + each(shown, "", c -> "<div class=\"group\">" + c.model() + "</div>" + each(Campaign.TOOLS, "", t -> {
                    Stat s = c.stat(t, m.get);
                    String range = m.format.apply(s.min()) + " – " + m.format.apply(s.max());
                    return """
                            <div class="bar-row" data-tip="%s"><div class="who">%s</div>
                            <div class="track"><div class="bar" style="width:%s%%;background:var(--%s)"></div>%s</div>
                            <div class="val">%s <span class="range">%s</span></div></div>
                            """.formatted(NAMES.get(t) + " · " + title(c) + "\n" + m.label + ": median " + m.format.apply(s.median()) + "\nRuns: "
                            + each(s.values(), ", ", m.format::apply), NAMES.get(t), css(s.median() * scale), t,
                            each(s.values(), "", v -> "<i class=\"dot\" style=\"left:" + css(v * scale) + "%\"></i>"),
                            m.format.apply(s.median()), range);
                })) + "</div></div>";
    }

    private static String legend() {
        return "<div class=\"legend\">" + each(Campaign.TOOLS, "", t -> "<span><i class=\"swatch\" style=\"background:var(--" + t + ")\"></i>"
                + NAMES.get(t) + "</span>") + "</div>";
    }

    // ---------------------------------------------------------------- 4. steps

    private String steps() {
        Metric time = new Metric("Time since the start", "", null, HtmlReport::seconds);
        Metric tokens = new Metric("Tokens since the start", "", null, HtmlReport::tokens);
        return "<p class=\"prose\">Does the cost of learning a tool pay off along the way? The curves add up the steps: median over the successful runs, "
                + "at the end of each step." + sameScale() + "</p>" + legend() + bySeries(of -> "<div class=\"multiples\">"
                + each(of, "", c -> curve(c, time, Step::seconds)) + each(of, "", c -> curve(c, tokens, Step::tokens)) + "</div>"
                + each(of, "", this::stepTable));
    }

    private double after(Campaign c, String tool, int count, ToDoubleFunction<Step> get) {
        return c.stat(tool, r -> r.steps().subList(0, count).stream().mapToDouble(get).sum()).median();
    }

    private String curve(Campaign c, Metric m, ToDoubleFunction<Step> get) {
        int count = first.steps().size();
        double max = campaigns.stream().flatMap(x -> Campaign.TOOLS.stream().map(t -> after(x, t, count, get))).mapToDouble(d -> d).max().orElseThrow();
        double unit = tick(max);
        int left = 52, right = 508, top = 10, bottom = 210;
        double top2 = Math.ceil(max / unit) * unit;
        DoubleFunction<Double> y = v -> bottom - v / top2 * (bottom - top);
        DoubleFunction<Double> x = i -> left + i * (right - left) / (double) count;
        StringBuilder svg = new StringBuilder("<svg viewBox=\"0 0 520 236\" role=\"img\" aria-label=\"" + m.label + ", " + title(c) + "\">");
        for (double v = 0; v <= top2 + unit / 2; v += unit) {
            svg.append("<line class=\"grid\" x1=\"%d\" x2=\"%d\" y1=\"%s\" y2=\"%s\"/>".formatted(left, right, css(y.apply(v)), css(y.apply(v))))
                    .append("<text x=\"%d\" y=\"%s\" text-anchor=\"end\">%s</text>".formatted(left - 8, css(y.apply(v) + 4), v == 0 ? "0" : m.format.apply(v)));
        }
        for (String t : Campaign.TOOLS) {
            StringBuilder points = new StringBuilder(css(x.apply(0)) + "," + css(y.apply(0)));
            StringBuilder dots = new StringBuilder();
            for (int i = 1; i <= count; i++) {
                String px = css(x.apply(i)), py = css(y.apply(after(c, t, i, get)));
                points.append(' ').append(px).append(',').append(py);
                dots.append("<circle class=\"point\" cx=\"%s\" cy=\"%s\" r=\"4.5\" fill=\"var(--%s)\"/>".formatted(px, py, t));
            }
            svg.append("<polyline class=\"line\" stroke=\"var(--").append(t).append(")\" points=\"").append(points).append("\"/>").append(dots);
        }
        double width = (right - left) / (double) count;
        for (int i = 1; i <= count; i++) {
            int step = i;
            svg.append("<text x=\"%s\" y=\"228\" text-anchor=\"middle\">%d</text>".formatted(css(x.apply(i)), i));
            svg.append("<rect class=\"hit\" x=\"%s\" y=\"%d\" width=\"%s\" height=\"%d\" data-tip=\"%s\"/>".formatted(css(x.apply(i) - width / 2), top,
                    css(width), bottom - top, "After step " + stepName(c.steps().get(i - 1)) + "\n"
                            + each(Campaign.TOOLS, "\n", t -> NAMES.get(t) + ": " + m.format.apply(after(c, t, step, get)))));
        }
        return "<div class=\"chart\"><div class=\"chart-title\"><h3>" + m.label + "</h3><span class=\"note\">" + title(c) + "</span></div>"
                + svg + "</svg></div>";
    }

    /** A round step giving 3 to 6 grid lines. */
    private static double tick(double max) {
        double unit = Math.pow(10, Math.floor(Math.log10(max)));
        return max / unit >= 5 ? unit : max / unit >= 2 ? unit / 2 : unit / 4;
    }

    private String stepTable(Campaign c) {
        List<Metric> columns = List.of(TIME, TOKENS, COST);
        List<ToDoubleFunction<Step>> gets = List.of(Step::seconds, Step::tokens, Step::cost);
        List<String> heads = List.of("Time", "Tokens", "Cost");
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < c.steps().size(); i++) {
            int step = i;
            rows.append("<tr><td>").append(stepName(c.steps().get(i))).append("</td>");
            for (int m = 0; m < columns.size(); m++) {
                ToDoubleFunction<Step> get = gets.get(m);
                rows.append(cells(columns.get(m).format, t -> c.stat(t, r -> get.applyAsDouble(r.steps().get(step))).median()));
            }
            rows.append("</tr>");
        }
        return "<details><summary>Table view: each step alone, " + title(c) + "</summary><div class=\"table-wrap\"><table><thead><tr><th>Step</th>"
                + each(heads, "", h -> each(Campaign.TOOLS, "", t -> "<th class=\"r\">" + h + "<br>" + NAMES.get(t) + "</th>"))
                + "</tr></thead><tbody>" + rows + "</tbody></table><p class=\"note\">Medians over the successful runs. ● lowest.</p></div></details>";
    }

    /** One cell per tool, the lowest marked, after rounding. */
    private static String cells(DoubleFunction<String> format, ToDoubleFunction<String> value) {
        double min = Campaign.TOOLS.stream().mapToDouble(value).min().orElseThrow();
        return each(Campaign.TOOLS, "", t -> {
            String text = format.apply(value.applyAsDouble(t));
            return "<td class=\"r num" + (text.equals(format.apply(min)) ? " best" : "") + "\">" + text + "</td>";
        });
    }

    // ---------------------------------------------------------------- 5. every run

    private String everyRun() {
        return bySeries(of -> each(of, "", c -> "<div class=\"table-wrap\"><table><caption class=\"label\">" + title(c) + "</caption><thead><tr><th>Tool</th>"
                + "<th class=\"r\">Run</th><th>Result</th><th class=\"r\">Time</th><th class=\"r\">In builds</th><th class=\"r\">Tokens</th><th class=\"r\">Cost</th>"
                + "<th class=\"r\">Turns</th><th class=\"r\">Builds</th><th class=\"r\">Failed</th></tr></thead><tbody>"
                + each(c.runs(), "", r -> "<tr><td>" + NAMES.get(r.tool()) + "</td><td class=\"r num\"><a href=\"" + REPO + "/tree/main/results/" + c.name()
                + "/" + c.series() + "/" + r.tool() + "/run-" + r.number() + "\">" + r.number() + "</a></td><td>"
                + (r.counted() ? "Success" : r.success() ? "Left out: other version of the tool" : "Failed") + "</td>"
                + each(List.of(seconds(r.seconds()), seconds(r.buildSeconds()), tokens(r.tokens()), dollars(r.cost()), count(r.turns()), count(r.builds()),
                count(r.failedBuilds())), "", v -> "<td class=\"r num\">" + v + "</td>") + "</tr>")
                + "</tbody></table></div>"))
                + "<p class=\"note\">Each run number links to its transcripts and to the sources written by the agent.</p>";
    }

    // ---------------------------------------------------------------- 6. method, 7. reproduce

    private String method() {
        String notes = each(byName().stream().filter(c -> c.note() != null).toList(), "",
                c -> "<div class=\"callout\"><strong>" + c.model() + "</strong>: " + escape(c.note()) + "</div>");
        return """
                <div class="three-col">
                <div><h3>Measurement</h3><ul class="plain">
                  <li><strong>Success</strong>: after every step, the tests of the agent pass, and so does an external acceptance test that it never sees.</li>
                  <li><strong>Tokens</strong> are those reported by Claude Code, cache reads included.</li>
                  <li><strong>Cost</strong> is computed at the list prices of the API. It is not what a subscription costs.</li>
                  <li><strong>Failed builds</strong> are detected from the exit code or the failure message of the tool.</li>
                </ul></div>
                <div><h3>Fairness</h3><ul class="plain">
                  <li>Same prompts for the three tools: only the name of the tool changes. Runs are in random order.</li>
                  <li>The model knows Maven and Gradle far better than JeKa. This is part of what is measured.</li>
                  <li>JeKa embeds a guide for AI agents. It was completed after a pilot of this benchmark; Maven and Gradle got no such feedback.</li>
                  <li>Three steps of eight are custom build logic, which suits JeKa, where a build is Java code, more than Maven: read the results step by step too.</li>
                </ul></div>
                <div><h3>Limits</h3><ul class="plain">
                  <li>Few runs per tool: small gaps may come from chance.</li>
                  <li>The runners of GitHub vary in speed: compare tokens with confidence, times with caution.</li>
                  %s
                  <li>One small application: a large code base or a multi-module build is not covered.</li>
                  <li>This benchmark is maintained by the JeKa project. Its harness, prompts and transcripts are public, so that anyone can check them.</li>
                </ul></div>
                </div>
                """.formatted(webLimits()) + notes;
    }

    private String webLimits() {
        String closed = "<li>The agent had no access to the web, except the hosts that builds need.</li>";
        String open = "<li>What the agent finds on the web changes with time: a later run may read other pages.</li>";
        return bothSeries() ? closed.replace("<li>The", "<li>Web closed: the") + open.replace("<li>What", "<li>Web open: what")
                : series().contains("closed") ? closed : open;
    }

    /** Each campaign once, whatever its series. */
    private List<Campaign> byName() {
        return campaigns.stream().filter(c -> campaigns.stream().filter(x -> x.name().equals(c.name())).findFirst().orElseThrow() == c).toList();
    }

    private String reproduce() {
        return """
                <div class="two-col">
                <pre>git clone %s
                cd benchmark-agent-dev-loop
                export ANTHROPIC_API_KEY=...
                ./bench.py build
                ./bench.py --effort %s run --campaign my-campaign --series %s
                ./jeka report: campaigns=my-campaign generate</pre>
                <ul class="plain">%s
                  <li>Full protocol: the <a href="%s#readme">README</a>.</li>
                  <li>This page is generated by <code>./jeka report: generate</code>, whose Java code is in <code>jeka-src/report</code>.</li>
                </ul></div>
                """.formatted(REPO, first.effort(), String.join(" ", series()), each(byName(), "", c -> "<li>" + c.model() + ": <a href=\"" + REPO + "/blob/main/results/" + c.name()
                + "/report.md\">all the measures</a> and <a href=\"" + REPO + "/blob/main/results/" + c.name() + "/runs.csv\">CSV</a>.</li>"), REPO);
    }

    // ---------------------------------------------------------------- formatting

    private static String median(Campaign c, Metric m, String tool) {
        return m.format.apply(c.stat(tool, m.get).median());
    }

    private static <T> String each(List<T> items, String separator, Function<T, String> render) {
        return items.stream().map(render).collect(Collectors.joining(separator));
    }

    private static String seconds(double s) {
        return String.format(Locale.US, "%,.0f s", s);
    }

    private static String tokens(double t) {
        return t >= 1e6 ? String.format(Locale.US, "%.2fM", t / 1e6) : String.format(Locale.US, "%.0fk", t / 1e3);
    }

    private static String dollars(double d) {
        return String.format(Locale.US, "$%.2f", d);
    }

    private static String count(double n) {
        return String.format(Locale.US, n == Math.rint(n) ? "%.0f" : "%.1f", n);
    }

    private static String percent(double ratio) {
        return Math.round(100 * ratio) + "%";
    }

    private static String css(double n) {
        return String.format(Locale.US, "%.2f", n);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
