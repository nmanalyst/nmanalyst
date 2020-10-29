
package cz.caver.renderer.util;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * @author Matúš
 * 
 * Easy to use class for measuring the time of processes. Useful for comparing
 * algorithms. Multiple stopwatches can be started, which are distinguished by
 * their name (string).
 */
public class Stopwatch {
    private static Map<String, Long> processes = new HashMap<String, Long>();

    private Stopwatch() {
    }
    
    /**
     * Starts new stopwatch.
     * @param name Name of the process
     */
    public static void start(String name) {
        processes.put(name, Calendar.getInstance().getTimeInMillis());
    }
    
    /**
     * Stops the stopwatch of given name, returns and prints to standard output 
     * it's time in miliseconds.
     * 
     * @param name Name of the process
     * @return Time in miliseconds or -1 if process does not exist.
     */
    public static long stop(String name) {
        if (!processes.containsKey(name)) {
            return -1;
        }
        long time = Calendar.getInstance().getTimeInMillis();
        time -= processes.get(name);
        System.out.println(name + ": " + time + "ms");
        processes.remove(name);
        return time;
    }
}
