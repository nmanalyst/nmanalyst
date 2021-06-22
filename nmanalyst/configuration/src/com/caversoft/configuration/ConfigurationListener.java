package com.caversoft.configuration;

/**
 * Interface representing a component which is able to listen and react to the
 * application's global configuration changes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface ConfigurationListener {

    /**
     * Implements reaction on global configuration change.
     *
     * @param parameterIdentifier identification string of changed parameter
     */
    public void configurationChanged(String parameterIdentifier);
}