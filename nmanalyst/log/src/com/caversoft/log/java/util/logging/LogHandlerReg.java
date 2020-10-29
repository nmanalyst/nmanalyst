package com.caversoft.log.java.util.logging;

import java.util.logging.Logger;
import org.openide.modules.OnStart;

/**
 * {@link LogHandler} registration.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@OnStart
public class LogHandlerReg implements Runnable {

    private static final String ROOT_LOGGER = "";
    
    @Override
    public void run() {
        // configure java.util.logging
        Logger.getLogger(ROOT_LOGGER).addHandler(new LogHandler());
    }
    
}
