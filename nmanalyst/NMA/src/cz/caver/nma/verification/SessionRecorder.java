package cz.caver.nma.verification;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes what the verification session does: every reading as a {@link SessionCheck} line, every note (a dialog the
 * session bypassed, a step it skipped, an output it saved), to the session log and to {@code session_checks.txt} in
 * the output folder, and at the end {@code SESSION_SUMMARY.md}.
 * <p>
 * The session log is the application's log: the lines go through the java.util.logging logger
 * {@value #LOGGER}, which the application's log handler writes whatever {@code log.cz.caver.nma} is set to.
 */
final class SessionRecorder {

    static final String LOGGER = "NMAnalyst.VerificationSession";
    private static final Logger JUL = Logger.getLogger(LOGGER);

    /** What became of a step of the plan. */
    enum StepStatus {
        RUN, SKIPPED, LEFT_OUT
    }

    private static final class Step {

        final String id;
        final String title;
        StepStatus status = StepStatus.RUN;
        String reason;
        final List<SessionCheck> checks = new ArrayList<>();
        final List<String> notes = new ArrayList<>();

        Step(String id, String title) {
            this.id = id;
            this.title = title;
        }
    }

    private final File folder;
    private final File checksFile;
    private final Map<String, Step> steps = new LinkedHashMap<>();
    private final List<String> outputs = new ArrayList<>();
    private Step current;

    SessionRecorder(File folder) {
        this.folder = folder;
        this.checksFile = new File(folder, "session_checks.txt");
    }

    File folder() {
        return folder;
    }

    /**
     * Whether a line of the application log is one of the session's own ("[HH:mm:ss][LEVEL][logger]: message"): its
     * header, up to the first "]: ", names the session's logger. A line that only quotes the name in its message is not.
     */
    static boolean isOwnLogLine(String line) {
        if (line == null) {
            return false;
        }
        int end = line.indexOf("]: ");
        return end >= 0 && line.substring(0, end + 1).endsWith("[" + LOGGER + "]");
    }

    /** Starts a step of the plan; the checks and notes that follow belong to it. */
    synchronized void step(String id, String title) {
        current = steps.computeIfAbsent(id, k -> new Step(id, title));
        write("SESSION_STEP " + id + " " + title);
    }

    /** Marks the current step skipped (it depends on a failed one, or its conditions are missing). */
    synchronized void skip(String id, String title, String reason) {
        Step s = steps.computeIfAbsent(id, k -> new Step(id, title));
        s.status = StepStatus.SKIPPED;
        s.reason = reason;
        write("SESSION_SKIPPED " + id + " " + reason);
    }

    /** Records a step of the plan the script leaves out, with the reason. */
    synchronized void leaveOut(String id, String title, String reason) {
        Step s = steps.computeIfAbsent(id, k -> new Step(id, title));
        s.status = StepStatus.LEFT_OUT;
        s.reason = reason;
        write("SESSION_LEFT_OUT " + id + " " + reason);
    }

    synchronized SessionCheck check(SessionCheck check) {
        if (current != null) {
            current.checks.add(check);
        }
        write(check.line() + (check.getNote() == null ? "" : "  # " + check.getNote()));
        return check;
    }

    synchronized void note(String text) {
        if (current != null) {
            current.notes.add(text);
        }
        write("SESSION_NOTE " + text);
    }

    synchronized void output(File file, String what) {
        String entry = file.getAbsolutePath() + " (" + what + ")";
        outputs.add(entry);
        if (current != null) {
            current.notes.add("output: " + entry);
        }
        write("SESSION_OUTPUT " + entry);
    }

    /** @return whether every check of the step passed or was recorded (none failed, none unread) */
    synchronized boolean stepHealthy(String id) {
        Step s = steps.get(id);
        if (s == null || s.status != StepStatus.RUN) {
            return false;
        }
        for (SessionCheck c : s.checks) {
            if (c.getVerdict() == SessionCheck.Verdict.FAIL || c.getVerdict() == SessionCheck.Verdict.NOT_READ) {
                return false;
            }
        }
        return true;
    }

    private void write(String line) {
        JUL.log(Level.INFO, line);
        String stamped = new SimpleDateFormat("HH:mm:ss").format(new Date()) + " " + line + "\n";
        try {
            Files.write(checksFile.toPath(), stamped.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            JUL.log(Level.WARNING, "cannot write " + checksFile, ex);
        }
    }

    /** Writes SESSION_SUMMARY.md: each step and check, its values and verdict, its PNG, the outputs, the skips. */
    synchronized File summary(List<String> header) throws IOException {
        StringBuilder md = new StringBuilder("# Verification session summary\n\n");
        for (String h : header) {
            md.append(h).append("\n");
        }
        md.append("\n| step | check | expected | read | verdict | note (PNG, reason) |\n|---|---|---|---|---|---|\n");
        int pass = 0, fail = 0, recorded = 0, notRead = 0;
        for (Step s : steps.values()) {
            if (s.status != StepStatus.RUN) {
                md.append("| ").append(s.id).append(" ").append(s.title).append(" | ").append(s.status)
                        .append(" | | | | ").append(s.reason == null ? "" : s.reason.replace('|', '/')).append(" |\n");
                continue;
            }
            if (s.checks.isEmpty()) {
                md.append("| ").append(s.id).append(" ").append(s.title).append(" | (no reading) | | | | |\n");
            }
            for (SessionCheck c : s.checks) {
                md.append("| ").append(s.id).append(" | ").append(c.getName()).append(" | ").append(c.getExpected())
                        .append(" | ").append(c.getRead()).append(" | ").append(c.getVerdict()).append(" | ")
                        .append(c.getNote() == null ? "" : c.getNote().replace('|', '/')).append(" |\n");
                switch (c.getVerdict()) {
                    case PASS:
                        pass++;
                        break;
                    case FAIL:
                        fail++;
                        break;
                    case RECORDED:
                        recorded++;
                        break;
                    case NOT_READ:
                        notRead++;
                        break;
                    default:
                        break;
                }
            }
        }
        md.append("\nTotals: PASS ").append(pass).append(", FAIL ").append(fail).append(", RECORDED ").append(recorded)
                .append(", NOT_READ ").append(notRead).append(".\n\n## Notes per step\n\n");
        for (Step s : steps.values()) {
            if (!s.notes.isEmpty()) {
                md.append("**").append(s.id).append(" ").append(s.title).append("**\n");
                for (String n : s.notes) {
                    md.append("- ").append(n).append("\n");
                }
                md.append("\n");
            }
        }
        md.append("## Outputs saved\n\n");
        for (String o : outputs.isEmpty() ? Collections.singletonList("(none)") : outputs) {
            md.append("- ").append(o).append("\n");
        }
        File file = new File(folder, "SESSION_SUMMARY.md");
        Files.write(file.toPath(), md.toString().getBytes(StandardCharsets.UTF_8));
        write("SESSION_SUMMARY " + file.getAbsolutePath() + " PASS=" + pass + " FAIL=" + fail + " RECORDED=" + recorded
                + " NOT_READ=" + notRead);
        return file;
    }
}
