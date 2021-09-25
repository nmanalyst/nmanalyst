package cz.caver.gui.utilities;

import com.caversoft.core.gui.dialog.Dialogs;
import cz.caver.gui.functions.Functions;
import java.nio.BufferOverflowException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Catches uncaught exception and shows message in a dialog.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Katarína Furmanová <author03@nmanalyst.invalid>
 * 
 * @see http://docs.oracle.com/javase/6/docs/api/java/lang/Thread.UncaughtExceptionHandler.html
 */
public class UnhandledExceptionsHandler implements Thread.UncaughtExceptionHandler {

    @Override
    public void uncaughtException(Thread t, Throwable e) {
        if (e instanceof OutOfMemoryError || e instanceof BufferOverflowException) {
            Functions.stop();
            Dialogs.outOfMemoryError();
        } else {
            // log exception, will be handled by ErrorManager
            Logger.getAnonymousLogger().log(Level.SEVERE, null, e);
        }
    }
    
}
