package cz.caver.controller.settings;

import java.util.EventObject;

/**
 * Representation of an event occuring in the application's settings.
 */
public class SettingsEvent extends EventObject {

    public SettingsEvent(Object source) {
        super(source);
    }
}
