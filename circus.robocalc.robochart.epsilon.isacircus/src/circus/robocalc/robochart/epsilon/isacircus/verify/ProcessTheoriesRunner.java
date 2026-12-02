package circus.robocalc.robochart.epsilon.isacircus.verify;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Batch runner: runs a command template that loads one theory with isabelle process_theories and writes its output
 * to a log file. The template is a list of words in which {thy}, {log} and {safety} are replaced, e.g.
 *   dev-tools/isabelle-run.sh {log} {safety} isabelle process_theories -l RC_HOL-CSP -O -f {thy}
 * The wrapper script starts the command with setsid, records the process groups of all descendants, applies a
 * memory guard and the safety limit, and writes END/MEMGUARD/DEADLINE lines to {log}.procs (see the script).
 */
public class ProcessTheoriesRunner implements TheoryRunner {

    private final List<String> template;
    private final Path logDir;
    private final long safetySeconds;
    private int count = 0;

    public ProcessTheoriesRunner(List<String> template, Path logDir, long safetySeconds) {
        this.template = template;
        this.logDir = logDir;
        this.safetySeconds = safetySeconds;
    }

    @Override
    public Result run(Path thy) throws IOException, InterruptedException {
        Files.createDirectories(logDir);
        count++;
        String base = thy.getFileName().toString().replaceFirst("\\.thy$", "");
        Path logFile = logDir.resolve(base + "." + count + ".log");
        List<String> cmd = new ArrayList<>();
        for (String w : template) {
            cmd.add(w.replace("{thy}", thy.toAbsolutePath().toString())
                     .replace("{log}", logFile.toAbsolutePath().toString())
                     .replace("{safety}", String.valueOf(safetySeconds)));
        }
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        int rc = p.waitFor();

        Result res = new Result();
        List<String> lines = Files.exists(logFile)
            ? Files.readAllLines(logFile, StandardCharsets.UTF_8) : new ArrayList<>();
        res.messages.addAll(parse(lines));
        Path procs = logDir.resolve(logFile.getFileName() + ".procs");
        if (Files.exists(procs)) {
            for (String l : Files.readAllLines(procs, StandardCharsets.UTF_8)) {
                if (l.startsWith("CLOCKJUMP")) {
                    res.aborted = true;
                    res.abortReason = l + " (system suspended during the run; result not reliable)";
                }
                if (l.startsWith("MEMGUARD") || l.startsWith("DEADLINE")) {
                    res.aborted = true;
                    res.abortReason = l;
                }
            }
        }
        if (rc == 124 || rc == 137 || rc == 143) {   // timeout / killed
            res.aborted = true;
            if (res.abortReason == null) res.abortReason = "runner exit code " + rc;
        }
        return res;
    }

    private static final Pattern HEADER =
        Pattern.compile("^(\\w+(?: \\w+)?) \\(line (\\d+) of \"[^\"]*\"\\):\\s*$");

    /** Messages of the batch output: a header "Kind (line N of "file"):" followed by text up to a blank line. */
    static List<IsaMessage> parse(List<String> lines) {
        List<IsaMessage> res = new ArrayList<>();
        String kind = null;
        int line = -1;
        StringBuilder text = null;
        for (String l : lines) {
            Matcher m = HEADER.matcher(l);
            if (m.matches()) {
                if (text != null) res.add(new IsaMessage(kind, line, text.toString()));
                kind = m.group(1).equals("Output") ? "writeln" : m.group(1).toLowerCase();
                line = Integer.parseInt(m.group(2));
                text = new StringBuilder();
                continue;
            }
            if (text == null) continue;
            if (l.isEmpty()) {
                res.add(new IsaMessage(kind, line, text.toString()));
                text = null;
                continue;
            }
            String t = l.startsWith("*** ") ? l.substring(4) : l.startsWith("### ") ? l.substring(4) : l;
            if (text.length() > 0) text.append("\n");
            text.append(t);
        }
        if (text != null) res.add(new IsaMessage(kind, line, text.toString()));
        return res;
    }
}
