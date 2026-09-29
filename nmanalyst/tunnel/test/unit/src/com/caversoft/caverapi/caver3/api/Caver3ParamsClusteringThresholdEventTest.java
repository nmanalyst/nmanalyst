package com.caversoft.caverapi.caver3.api;

import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * {@code setClusteringThreshold} fires its property change event, as every other setter of the class does.
 *
 * <p>It took its old value from its parameter, which has the field's name, so old and new were always equal and
 * the event never fired. The Tunnel panel's clustering-threshold spinner follows the parameters only through that
 * event, so it never followed a change of the parameter.</p>
 *
 * <p>Built with the value constructor, which reads nothing: the default constructor looks up the application's
 * Configuration.</p>
 */
public class Caver3ParamsClusteringThresholdEventTest {

    private Caver3Params params;
    private final List<PropertyChangeEvent> events = new ArrayList<>();

    @Before
    public void paramsAtTheFactoryThresholdWithARecordingListener() {
        // start frame, end frame, tunnel count, max distance, desired radius, probe radius,
        // clustering threshold 3.5 (CAVER's factory value), shell depth, shell radius
        params = new Caver3Params(1, 1, 1, 3.0, 5.0, 0.9, 3.5, 4.0, 3.0);
        params.addPropertyChangeListener(events::add);
    }

    @Test
    public void aNewThresholdFiresOneEventWithTheOldAndTheNewValue() {
        params.setClusteringThreshold(2.5);

        assertEquals("events fired: " + events, 1, events.size());
        PropertyChangeEvent event = events.get(0);
        assertEquals(Caver3Params.Property.clusteringThreshold.name(), event.getPropertyName());
        assertEquals(3.5, (Double) event.getOldValue(), 0.0);
        assertEquals(2.5, (Double) event.getNewValue(), 0.0);
        assertEquals(2.5, params.getClusteringThreshold(), 0.0);
    }

    @Test
    public void theSameThresholdFiresNothing() {
        params.setClusteringThreshold(3.5);

        assertTrue("an unchanged threshold must not fire: " + events, events.isEmpty());
        assertEquals(3.5, params.getClusteringThreshold(), 0.0);
    }
}
