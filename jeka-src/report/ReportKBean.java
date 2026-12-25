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

    @JkDoc("Campaigns to show, separated by spaces: folders of 'results', one per model, with the same tools and steps.")
    public String campaigns;

    @JkDoc("Generates docs/index.html, a page without external data, which opens from the disk too.")
    public void generate() {
        List<Campaign> read = Stream.of(campaigns.trim().split("\\s+"))
                .map(name -> Campaign.read(getBaseDir().resolve("results"), name)).toList();
        Path file = getBaseDir().resolve("docs/index.html");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new HtmlReport(read, Files.readString(getBaseDir().resolve("jeka-src/report/report.css"))).render());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        JkLog.info("Report generated: %s", file);
    }
}
