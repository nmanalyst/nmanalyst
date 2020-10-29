package cz.caver.measurement;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface MeasurementListener {
    
    void measurementAdded(Measurement measurement);
    
    void measurementRemoved(Measurement measurement);
    
    void measurementChanged(Measurement measurement);
    
    void measurementSelectionChanged(Measurement measurement, boolean selected);
    
}
