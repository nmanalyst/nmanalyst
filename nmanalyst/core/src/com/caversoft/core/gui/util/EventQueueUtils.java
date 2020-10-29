package com.caversoft.core.gui.util;

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.event.InvocationEvent;
import java.lang.reflect.InvocationTargetException;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class EventQueueUtils {
    
//    public static enum Priority {
//        LOW, NORMAL, HIGH, ULTIMATE;
//    }
//    
//    private static Method postEventMethod;
//    private static boolean postEventMethodSet = false;
    
    /**
     * Marker for invoke when idle {@link InvocationEvent}-s.
     */
    private static Object idleSource = new Object();
    
    public static void invokeAndWait(Runnable runnable) throws InterruptedException, InvocationTargetException {
        if (EventQueue.isDispatchThread()) {
            runnable.run();
        } else {
            EventQueue.invokeAndWait(runnable);
        }
    }
    
//    public static void invokeLater(Runnable runnable, Priority priority) {
//        if (!postEventMethodSet) {
//            try {
//                postEventMethod = EventQueue.class.getDeclaredMethod("postEvent", AWTEvent.class, int.class);
//                postEventMethod.setAccessible(true);
//            } catch (NoSuchMethodException | SecurityException ex) {
//                Logger.getLogger(EventQueueUtils.class.getName()).log(Level.WARNING,
//                        "Method EventQueue.postEvent(AWTEvent, int) not found. GUI events will not be prioritized");
//            }
//            postEventMethodSet = true;
//        }
//        if (postEventMethod != null) {
//            EventQueue eq = Toolkit.getDefaultToolkit().getSystemEventQueue();
//            InvocationEvent evt = new InvocationEvent(Toolkit.getDefaultToolkit(), runnable);
//            try {
//                postEventMethod.invoke(eq, evt, priority.ordinal());
//            } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException ex) {
//                // nothing, exceptions will be handled on EDT
//            }
//        } else {
//            EventQueue.invokeLater(runnable);
//        }
//    }
    
    public static void throwLater(String message, Throwable cause) {
        EventQueue.invokeLater(() -> {
            throw new RuntimeException(message, cause);
        });
    }
    
    public static void invokeWhenIdle(Runnable runnable) {
        // schedule
        invokeLater(idleSource, () -> runOrReschedule(runnable));
    }
    
    private static void invokeLater(Object source, Runnable runnable) {
        Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                new InvocationEvent(source, runnable));
    }
    
    private static void runOrReschedule(Runnable r) {
        AWTEvent e = Toolkit.getDefaultToolkit().getSystemEventQueue().peekEvent();
        if (e == null
                || e.getSource() == idleSource // there was added another invoke when idle InvocationEvent
                || e.getClass().getName().contains("IgnorePaintEvent")) { // there might be com.sun.awt.IgnorePaintEvent in the queue (Oracle Java)
            // there is no pending event, idle, run
            r.run();
        } else {
            // reschedule
            invokeLater(idleSource, () -> runOrReschedule(r));
        }
    }
    
}
