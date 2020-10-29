package cz.caver.gui.utilities;

import java.awt.EventQueue;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.ref.WeakReference;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.SimpleFormatter;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.util.lookup.ServiceProviders;

/**
 * This manager listens to {@code java.util.logging} framework in order to
 * present error messages using a custom error reporting dialog.
 * <p>
 * TODO split into API and GUI
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProviders({
    @ServiceProvider(service = Handler.class, supersedes = { "org.netbeans.core.NbErrorManager" }),
    @ServiceProvider(service = ErrorManager.class)
})
public class ErrorManager extends Handler {
    
    /**
     * Log message formatter.
     */
    private SimpleFormatter formatter = new SimpleFormatter();
    /**
     * Errors.
     */
    private List<Error> errors = new CopyOnWriteArrayList<>();
    /**
     * Error publisher.
     */
    private Publisher publisher = new Publisher(this::publishError);
    /**
     * Exception dialog. The dialog is cached and may be collected by GC.
     */
    private WeakReference<ExceptionDialog> dialog;

    /**
     * Returns default {@code ErrorManager} instance.
     * 
     * @return default instance
     */
    public static ErrorManager getDefault() {
        return Lookup.getDefault().lookup(ErrorManager.class);
    }
    
    /**
     * Notifies the user about {@code thrown} error.
     * 
     * @param thrown error
     */
    public void notify(Throwable thrown) {
        notify(null, thrown);
    }
    
    /**
     * Notifies the user about {@code thrown} error.
     * 
     * @param message additional message
     * @param thrown error
     */
    public void notify(String message, Throwable thrown) {
        String thread = Thread.currentThread().getName();
        publish(message, thread, thrown);
    }
    
    public List<Error> getErrors() {
        return Collections.unmodifiableList(errors);
    }
    
    public void clearErrors() {
        errors.clear();
    }
    
    @Override
    public void publish(LogRecord record) {
        Throwable t = record.getThrown();
        if (t == null || record.getLevel() != Level.SEVERE) {
            // error dialog is shown only for exceptions and for errors
            return;
        }
        
        String thread = getThreadName(record.getThreadID());
        
        String message = formatter.formatMessage(record);
        if (message != null && message.isEmpty()) {
            message = null;
        }
        
        publish(message, thread, t);
    }

    private void publish(String message, String thread, Throwable t) {
        // get stack trace
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            t.printStackTrace(pw);
        }
        
        Error e = new Error(message, t.toString(), thread, sw.toString());
        errors.add(e);
        
        publisher.publish();
    }
    
    private String getThreadName(long id) {
        ThreadMXBean tmxb = ManagementFactory.getThreadMXBean();
        try {
            return tmxb.getThreadInfo(id).getThreadName();
        } catch (SecurityException ex) {
            return "unknown";
        }
    }
    
    private void publishError() {
        if (dialog == null || dialog.get() == null) {
            // create dialog, e.g., if collected
            dialog = new WeakReference<>(new ExceptionDialog(true, 2));
        }
        ExceptionDialog ed = dialog.get();
        // do not show exception dialog when report dialog is visible
        if (ed.isReportDialogVisible()) {
            return;
        }
        // publish new error
        ed.showError();
        if (!ed.isVisible()) {
            ed.setVisible(true);
        }
    }
    
    @Override
    public void flush() {
        // nothing
    }

    @Override
    public void close() throws SecurityException {
        // nothing
    }
    
    public static class Error {
        
        private Date time;
        private String message;
        private String exception;
        private String thread;
        private String stackTrace;

        public Error(String message, String exception, String thread, String stackTrace) {
            this.time = Calendar.getInstance().getTime();
            this.message = message;
            this.exception = exception;
            this.thread = thread;
            this.stackTrace = stackTrace;
        }

        public Date getTime() {
            return time;
        }

        public String getMessage() {
            return message;
        }

        public String getException() {
            return exception;
        }

        public String getThread() {
            return thread;
        }

        public String getStackTrace() {
            return stackTrace;
        }
        
    }
    
    private static class Publisher {

        private Runnable delegate;
        private AtomicBoolean pending = new AtomicBoolean(false);

        public Publisher(Runnable publisher) {
            delegate = publisher;
        }
        
        public void publish() {
            if (pending.compareAndSet(false, true)) {
                boolean ok = false;
                try {
                    EventQueue.invokeLater(() -> {
                        pending.set(false); // next publish is allowed since now
                        delegate.run();
                    });
                    ok = true;
                } finally {
                    if (!ok) {
                        pending.set(false);
                    }
                }
            }
        }
        
    }
    
}
