package com.caversoft.log;

import java.util.EventListener;

/**
 * Interface representing a component which is able to listen and react to log
 * events. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface LogListener extends EventListener {

    /**
     * Represents a reaction on log output request.
     *
     * @param message
     * @param level
     */
    void messageLogged(String message, SeverityLevel level);
}
