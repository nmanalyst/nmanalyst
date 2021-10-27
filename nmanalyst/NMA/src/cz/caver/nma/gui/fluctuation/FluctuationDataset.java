package cz.caver.nma.gui.fluctuation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.dataset.IDataset;
import java.awt.Color;

/**
 * The fluctuation dataset.
 */
public class FluctuationDataset extends DefaultDataset<FluctuationDataItem> implements NMAListener, NMACombinationListener {

//==============================================================================
// Variables
//==============================================================================
    NMAController controller = NMAController.getDefault();

//==============================================================================
// Constructors
//==============================================================================
    public FluctuationDataset() {
        controller.registerListener(this);
    }

//==============================================================================
// NMAListener
//==============================================================================
    @Override
    public void onExampleColorChangedEvent(Color color) {
        // do nothing
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        // do nothing
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        // do nothing
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        // do nothing
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        recomputeDataset();
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        // do nothing
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.FLUCTUATION;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // do nothing
    }

    private void recomputeDataset() {

// We cannot easily update the dataset becase the JFreeChart is linekd to it very tightly and it would require a lot of code to refres it.        
//        disableBroadcast();
//        this.removeDataItems();
//
//        Structure structure = controller.getSelectedStructure();
//        for (Residue residue : structure.getResidues()) {
//            if (residue.isAminoAcid()) {
//                double value = controller.getFluctuationByStruct(structure, residue);
//                FluctuationDataItem item = new FluctuationDataItem(residue, value);
//                addDataItem(item, false);
//            }
//        }
//
//        restoreBroadcast();
//        fireDatasetModifiedEvent(getDataItems(), false); // TODO add one more call for removed items?

        FluctuationDataset previous = controller.getDataset(NMADataType.FLUCTUATION);
         if(previous != null){
             controller.removeListener(previous);
         }
        
         Structure structure = controller.getSelectedStructure();
         FluctuationDataset dataset = new FluctuationDataset();
         for(Residue residue : structure.getResidues()){
             if(residue.isAminoAcid()){
               double value =  controller.getFluctuationByStruct(structure, residue);
               FluctuationDataItem item = new FluctuationDataItem(residue, value);
               dataset.addDataItem(item, false);
             }
         }
         controller.setDataset(NMADataType.FLUCTUATION, dataset);
    }

//==============================================================================
// NMACombinationListener
//==============================================================================
    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        recomputeDataset();
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        // do nothing
    }

}
