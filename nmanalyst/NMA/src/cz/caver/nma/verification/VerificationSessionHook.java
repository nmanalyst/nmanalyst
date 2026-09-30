package cz.caver.nma.verification;

import java.io.File;
import java.util.function.Consumer;
import org.openide.windows.OnShowing;

/**
 * Starts the verification session once the window system is showing, and only when the application was started with
 * the system property {@value #PROPERTY} set to an output folder, for example
 * {@code -J-Dnma.verification.session=/Users/me/bz_scratch/session}, and optionally {@code -J-Dnma.verification.plan=G1}
 * to run one plan of {@link SessionPlan} instead of the full one. Without the first property it returns at once and
 * the application behaves as it always does.
 */
@OnShowing
public final class VerificationSessionHook implements Runnable {

    /** The start-up property: the session's output folder. */
    public static final String PROPERTY = "nma.verification.session";

    @Override
    public void run() {
        start(System.getProperty(PROPERTY), folder -> {
            Thread thread = new Thread(new VerificationSession(folder, System.getProperty(SessionPlan.PROPERTY)),
                    "NMA-VerificationSession");
            thread.setDaemon(false);
            thread.start();
        });
    }

    /**
     * Hands the output folder to the starter when the property holds one; otherwise does nothing.
     *
     * @param propertyValue the value of {@value #PROPERTY}, or null
     * @param starter       what starts the session
     * @return whether the session was started
     */
    static boolean start(String propertyValue, Consumer<File> starter) {
        if (propertyValue == null || propertyValue.trim().isEmpty()) {
            return false;
        }
        starter.accept(new File(propertyValue.trim()));
        return true;
    }
}
