package cz.caver.nma.gui.fluctuation;

import com.caversoft.structure.primary.Residue;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;

/**
 * THe fluctuation data item.
 */
public class FluctuationDataItem extends DefaultDataItem_OLD {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The residue corresponding the the fluctuation value.
     */
   private Residue residue;
    /**
     * The fluctuation value.
     */
   private double fluctuation;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link FluctuationDataItem} with predefined values.
     *
     * @param residue     the corresponding value to the fluctuation value
     * @param fluctuation the fluctuation value
     */
    public FluctuationDataItem(Residue residue, double fluctuation) {
        this.residue = residue;
        this.fluctuation = fluctuation;
    }
    
//==============================================================================
// Getters & Setters
//==============================================================================

    /**
     * Returns the residue sequence number.
     * @return the residue sequence number
     */
    public int getSequenceNumber(){
        return this.residue.getSequenceNumber();
    }
    
    /**
     * Returns the fluctuation.
     * @return the fluctuation
     */
    public double getFluctuation(){
        return fluctuation;
    }
    
}
