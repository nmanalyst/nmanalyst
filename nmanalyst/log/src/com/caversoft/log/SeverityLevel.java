package com.caversoft.log;

/**
 * Severity levels
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id: SeverityLevel.java 33 2012-10-16 20:06:56Z xsustr $
 */
public enum SeverityLevel {

    /**
     * ALL – everything from log will be printed.
     */
    ALL(0),
    /**
     * TRACE – Very detailed information, intended only for development. You
     * might keep trace messages for a short period of time after deployment on
     * production environment, but treat these log statements as temporary, that
     * should or might be turned-off eventually. The distinction between DEBUG
     * and TRACE is the most difficult, but if you put logging statement and
     * remove it after the feature has been developed and tested, it should
     * probably be on TRACE level.
     */
    TRACE(1),
    /**
     * DEBUG – Developers stuff.
     */
    DEBUG(2),
    /**
     * INFO – Important business process has finished. In ideal world,
     * administrator or advanced user should be able to understand INFO messages
     * and quickly find out what the application is doing. For example if an
     * application is all about booking airplane tickets, there should be only
     * one INFO statement per each ticket saying "[Who] booked ticket from
     * [Where] to [Where]". Other definition of INFO message: each action that
     * changes the state of the application significantly (database update,
     * external system request).
     */
    INFO(3),
    /**
     * WARN – the process might be continued, but take extra caution. The
     * application can tolerate warning messages, but they should always be
     * justified and examined.
     */
    WARN(4),
    /**
     * ERROR – something terribly wrong had happened, that must be investigated
     * immediately. No system can tolerate items logged on this level. Example:
     * NPE, database unavailable, mission critical use case cannot be continued.
     */
    ERROR(5),
    /**
     * OFF – no output from log will be printed.
     */
    OFF(6);
    
    private final int index;

    SeverityLevel(int index) {
        this.index = index;
    }

    public int index() {
        return index;
    }
    
}
