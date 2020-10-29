package com.caversoft.color;

/**
 * Listener for events fired by ColorSchemeManager when something has changed.
 *
 * @see ColorSchemeManager
 * @author <a href="mailto:author21@nmanalyst.invalid">Jan Stourac</a>
 */
public interface ColorSchemeListener {

    /**
     * Called when new scheme was saved.
     *
     * @param schemeName name of new scheme
     */
    void colorSchemeAdded(String schemeName);

    /**
     * Called when scheme was removed.
     *
     * @param schemeName name of removed scheme
     */
    void colorSchemeRemoved(String schemeName);
    
}
