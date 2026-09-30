package cz.caver.nma.verification;

import java.util.Objects;

/**
 * One reading of the verification session: the step it belongs to, what was read, the value expected and the value
 * read. Its line, {@code SESSION_CHECK <step> <name> expected=<value> read=<value> PASS|FAIL}, goes to the session
 * log and to the output folder; a reading the session only records (the next round decides it) is written with
 * {@code RECORDED} instead of PASS or FAIL, and a reading whose class or field could not be found (a read by
 * reflection) with {@code NOT_READ}, never PASS.
 */
public final class SessionCheck {

    /** The verdict of a reading. */
    public enum Verdict {
        PASS, FAIL, RECORDED, SKIPPED, NOT_READ
    }

    private final String step;
    private final String name;
    private final String expected;
    private final String read;
    private final Verdict verdict;
    private final String note;

    public SessionCheck(String step, String name, Object expected, Object read, Verdict verdict, String note) {
        this.step = token(step);
        this.name = token(name);
        this.expected = token(expected);
        this.read = token(read);
        this.verdict = Objects.requireNonNull(verdict);
        this.note = note;
    }

    /** A reading that passes when the value read equals the value expected, compared as text. */
    public static SessionCheck compare(String step, String name, Object expected, Object read) {
        boolean pass = Objects.equals(token(expected), token(read));
        return new SessionCheck(step, name, expected, read, pass ? Verdict.PASS : Verdict.FAIL, null);
    }

    /** A reading that could not be made: the class or the field it reads was not found. Never a PASS. */
    public static SessionCheck notRead(String step, String name, Object expected, String why) {
        return new SessionCheck(step, name, expected, "NOT_READ", Verdict.NOT_READ, why);
    }

    /**
     * A value as one token of the line: no white space (runs of it become one underscore), and "null" for a missing
     * value, so that the line splits on spaces into exactly its six fields.
     */
    static String token(Object value) {
        if (value == null) {
            return "null";
        }
        String text = String.valueOf(value).trim().replaceAll("\\s+", "_");
        return text.isEmpty() ? "empty" : text;
    }

    /** @return the line written to the session log and to the output folder */
    public String line() {
        return "SESSION_CHECK " + step + " " + name + " expected=" + expected + " read=" + read + " " + verdict;
    }

    public String getStep() {
        return step;
    }

    public String getName() {
        return name;
    }

    public String getExpected() {
        return expected;
    }

    public String getRead() {
        return read;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    /** @return a free-text note for the summary (for example the PNG of the reading), or null */
    public String getNote() {
        return note;
    }
}
