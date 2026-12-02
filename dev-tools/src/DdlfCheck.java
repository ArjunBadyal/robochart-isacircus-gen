import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import circus.robocalc.robochart.epsilon.isacircus.verify.DdlfVerifier;
import circus.robocalc.robochart.epsilon.isacircus.verify.ProcessTheoriesRunner;

/**
 * Batch deadlock-freedom check with the same logic as the plugin's Verify (class DdlfVerifier):
 * load, sledgehammer for each remaining subgoal of a failed _ddlf lemma, write-back, recheck, DDLF_RESULT.
 *
 * usage: dev-tools/run.sh DdlfCheck [--out DIR] [--safety SECONDS] [--in-place] THY...
 *   Each THY is copied into DIR/<n>/ (default ddlf-check-out) and checked there, so the input is not changed;
 *   with --in-place the file itself is checked and written back. Isabelle runs one load at a time through
 *   dev-tools/isabelle-run.sh (setsid, recorded process groups, memory guard, safety limit; default 7200 s).
 *   Output: per lemma the verdict and the details on stdout, and a table DIR/summary.tsv.
 */
public class DdlfCheck {
    public static void main(String[] args) throws Exception {
        Path out = Paths.get("ddlf-check-out");
        long safety = 7200;
        boolean inPlace = false;
        List<Path> files = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out": out = Paths.get(args[++i]); break;
                case "--safety": safety = Long.parseLong(args[++i]); break;
                case "--in-place": inPlace = true; break;
                default: files.add(Paths.get(args[i]));
            }
        }
        if (files.isEmpty()) {
            System.err.println("usage: DdlfCheck [--out DIR] [--safety SECONDS] [--in-place] THY...");
            System.exit(2);
        }
        String script = System.getProperty("ddlf.runner",
            Paths.get(System.getProperty("ddlf.devtools", "dev-tools"), "isabelle-run.sh").toString());
        List<String> template = Arrays.asList("bash", script, "{log}", "{safety}",
            "isabelle", "process_theories", "-l", "RC_HOL-CSP", "-O", "-f", "{thy}");
        Files.createDirectories(out);
        Path summary = out.resolve("summary.tsv");
        List<String> rows = new ArrayList<>();
        rows.add("file\tlemma\tverdict\tfirst_load\trecheck\tsledgehammer\tsuggestions\twritten_back\tcounterexample_search_timeout\tdetail");
        int idx = 0;
        for (Path f : files) {
            idx++;
            Path thy = f;
            if (!inPlace) {
                Path dir = out.resolve(String.valueOf(idx));
                Files.createDirectories(dir);
                thy = dir.resolve(f.getFileName());
                Files.copy(f, thy, StandardCopyOption.REPLACE_EXISTING);
            }
            System.out.println("== " + f);
            long t0 = System.currentTimeMillis();
            DdlfVerifier v = new DdlfVerifier(
                new ProcessTheoriesRunner(template, out.resolve("logs"), safety), s -> System.out.println(s));
            DdlfVerifier.Report rep = v.verify(thy);
            System.out.print(DdlfVerifier.format(rep));
            System.out.println("   loads: " + rep.loads + ", " + (System.currentTimeMillis() - t0) / 1000 + " s"
                + (rep.fileChanged ? ", file written back: " + thy : ""));
            for (DdlfVerifier.LemmaReport lr : rep.lemmas.values()) {
                rows.add(f + "\t" + lr.name + "\t" + lr.verdict + "\t" + lr.firstStatus + "\t"
                    + (lr.recheckStatus == null ? "" : lr.recheckStatus) + "\t" + (lr.sledgehammerUsed ? "yes" : "no")
                    + "\t" + String.join(" | ", lr.suggestions.stream().map(s -> s == null ? "-" : s).toArray(String[]::new))
                    + "\t" + String.join(" | ", lr.writtenBack.stream().map(String::trim).toArray(String[]::new))
                    + "\t" + (lr.counterexampleTimeout == null ? "" : lr.counterexampleTimeout)
                    + "\t" + lr.detail);
            }
            Files.write(summary, rows, StandardCharsets.UTF_8);
        }
    }
}
