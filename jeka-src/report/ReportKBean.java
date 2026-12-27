package report;

import dev.jeka.core.api.system.JkLog;
import dev.jeka.core.tool.JkDoc;
import dev.jeka.core.tool.KBean;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

@JkDoc("Builds the HTML report of the benchmark from the results recorded by bench.py.")
public class ReportKBean extends KBean {

    @JkDoc("Campaigns to show, separated by spaces: folders of 'results', one per model, with the same tools and steps. "
            + "Their series (web closed, web open) are shown apart.")
    public String campaigns;

    @JkDoc("Generates docs/index.html, a page without external data, which opens from the disk too.")
    public void generate() {
        Path results = getBaseDir().resolve("results");
        List<Campaign> read = Campaign.SERIES.stream().flatMap(series -> Stream.of(campaigns.trim().split("\\s+"))
                .filter(name -> isComplete(results, name, series))
                .map(name -> Campaign.read(results, name, series))).toList();
        Path file = getBaseDir().resolve("docs/index.html");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new HtmlReport(read, Files.readString(getBaseDir().resolve("jeka-src/report/report.css"))).render());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        JkLog.info("Report generated: %s", file);
    }

    /** A series in progress is left out: without a run of each tool, it compares nothing. */
    private static boolean isComplete(Path results, String name, String series) {
        List<String> missing = Campaign.missingTools(results, name, series);
        if (!missing.isEmpty() && missing.size() < Campaign.TOOLS.size()) {
            JkLog.warn("%s, web %s: left out of the report, no run yet with %s", name, series, String.join(", ", missing));
        }
        return missing.isEmpty();
    }
}
