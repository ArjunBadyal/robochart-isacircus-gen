package circus.robocalc.robochart.epsilon.isacircus.verify;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Loads one theory file in Isabelle (session RC_HOL-CSP) and returns the messages about it. Two implementations:
 *  {@link ServerRunner} (the plugin: isabelle server/client, use_theories) and {@link ProcessTheoriesRunner}
 *  (batch: isabelle process_theories). A runner only has a wide safety limit and a memory guard; the proof method
 *  has its own time limit inside the theory (method ddlf_timeout of the library). */
public interface TheoryRunner {

    Result run(Path thy) throws IOException, InterruptedException;

    class Result {
        public final List<IsaMessage> messages = new ArrayList<>();
        /** true if the load was stopped (safety limit, memory guard, cancellation) or did not finish normally;
         *  then the absence of a DDLF_RESULT line means "not checked", never "failed". */
        public boolean aborted = false;
        public String abortReason = null;
    }
}
