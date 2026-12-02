package circus.robocalc.robochart.epsilon.isacircus.verify;

/** One message of Isabelle about the checked theory: its kind (writeln, error, warning, ...), the line of the
 *  command it belongs to (-1 if unknown) and its text (several lines, without the "*** " prefixes of the batch
 *  output). */
public class IsaMessage {
    public final String kind;
    public final int line;
    public final String text;

    public IsaMessage(String kind, int line, String text) {
        this.kind = kind;
        this.line = line;
        this.text = text;
    }

    public boolean isError() {
        return kind.equalsIgnoreCase("error");
    }

    @Override
    public String toString() {
        return kind + "@" + line + ": " + text;
    }
}
