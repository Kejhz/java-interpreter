package minilang;

import java.util.List;

/** Error raised by any stage; carries a stage name and a source position. */
public class LangError extends RuntimeException {
    public final String stage;
    public final int line;
    public final int col;

    public LangError(String stage, int line, int col, String message) {
        super(message);
        this.stage = stage;
        this.line = line;
        this.col = col;
    }

    @Override
    public String toString() {
        return "[" + stage + " error at " + line + ":" + col + "] " + getMessage();
    }

    /** Thrown when a stage finishes with one or more collected errors. */
    public static class Multiple extends RuntimeException {
        public final List<LangError> errors;

        public Multiple(List<LangError> errors) {
            super(errors.size() + " error(s)");
            this.errors = errors;
        }

        @Override
        public String getMessage() {
            StringBuilder sb = new StringBuilder();
            for (LangError e : errors) sb.append(e).append('\n');
            return sb.toString().trim();
        }
    }
}
