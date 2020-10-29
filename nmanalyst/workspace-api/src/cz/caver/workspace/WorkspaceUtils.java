package cz.caver.workspace;

import java.awt.EventQueue;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public final class WorkspaceUtils {
    
    public interface Runnable {
        
        public void run() throws Exception;
        
    }
    
    public static Map<String, Class<?>> getSerializableFieldsByName(Class<?> type) throws SecurityException {
        List<Field> fields = getSerializableFields(type);
        // get fields by name
        Map<String, Class<?>> fieldTypes = new LinkedHashMap<>();
        for (Field field : fields) {
            fieldTypes.put(field.getName(), field.getType());
        }
        return fieldTypes;
    }
    
    public static List<Field> getSerializableFields(Class<?> type) throws SecurityException {
        List<Field> fields = new ArrayList<>();
         // get type hierarchy
        Deque<Class<?>> types = new ArrayDeque<>();
        while (type != null) {
            types.push(type);
            type = type.getSuperclass();
        }
        // get all-non static and non-transient fields
        for (Class<?> enclosing : types) {
            for (Field field : enclosing.getDeclaredFields()) {
                if ((field.getModifiers() & Modifier.STATIC) != 0
                        || (field.getModifiers() & Modifier.TRANSIENT) != 0) {
                    continue;
                }
                fields.add(field);
            }
        }
        return fields;
    }
    
    /**
     * This method executes runnable which can throw an exception on EDT. The
     * exception is rethrown on calling thread.
     * 
     * @param runnable
     * @throws Exception
     * @throws InterruptedException 
     */
    public static void invokeAndWait(final Runnable runnable) throws Exception, InterruptedException {
        FutureTask<Void> task = new FutureTask<>(new Callable<Void>() {
            @Override
            public Void call() throws Exception {
                runnable.run();
                return null;
            }
        });
        if (EventQueue.isDispatchThread()) {
            task.run();
        } else {
            EventQueue.invokeAndWait(task);
        }
        try {
            task.get();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            } else if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            } else {
                throw e;
            }
        }
    }
    
}
