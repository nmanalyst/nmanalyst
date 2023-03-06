/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui.fluctuation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.gui.AbstractVisPlot;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYSeriesCollection;

/**
 *
 * @author Pierre
 */
public class FluctuationPlot extends AbstractVisPlot<DefaultDataset<DefaultDataItem_OLD>> implements DatasetEventListener, NMAListener {

    static NMAController nmaController = NMAController.getDefault();
    
    public FluctuationPlot(DefaultDataset<DefaultDataItem_OLD> dataset) {
        super(dataset);
        
        /*NumberAxis xAxis = new NumberAxis("Residue ID");
        NumberAxis yAxis = new NumberAxis("Fluctuation");
        //Structure structure = controller.getSelectedStructure();

        
        mainCollection = new XYSeriesCollection();
        selectedCollection = new XYSeriesCollection();
        
      
        // Main renderer for the fluctuation line.
        XYLineAndShapeRenderer mainRenderer = new XYLineAndShapeRenderer(true, false);
        XYPlot plot = new XYPlot(mainCollection, xAxis, yAxis, mainRenderer);
        mainRenderer.setSeriesPaint(0, Color.black);

        plot.setOrientation(PlotOrientation.VERTICAL);
        plot.setBackgroundPaint(Color.white);
        plot.setDomainGridlinePaint(Color.gray);
        plot.setRangeGridlinePaint(Color.gray);

        plot.setDomainPannable(false);
        plot.setRangePannable(false);

        // Selection renderer.
        XYLineAndShapeRenderer selectionRenderer = new XYLineAndShapeRenderer(false, true);
        plot.setRenderer(1, selectionRenderer);

        plot.setDataset(1, selectedCollection);
        /*if (selectedCollectionByStruct != null && selectedCollectionByStruct.get(structure) != null) {
            plot.setDataset(1, selectedCollectionByStruct.get(structure));
        }*/

        //return plot;
        
    }

    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        /*NumberAxis xAxis = new NumberAxis("Residue ID");
        NumberAxis yAxis = new NumberAxis("Fluctuation");
        Structure structure = nmaController.getSelectedStructure();

        mainCollection = new XYSeriesCollection();
        selectedCollection = new XYSeriesCollection();

        // Main renderer for the fluctuation line.
        XYLineAndShapeRenderer mainRenderer = new XYLineAndShapeRenderer(true, false);
        XYPlot plot = new XYPlot(mainCollection, xAxis, yAxis, mainRenderer);
        mainRenderer.setSeriesPaint(0, Color.black);

        plot.setOrientation(PlotOrientation.VERTICAL);
        plot.setBackgroundPaint(Color.white);
        plot.setDomainGridlinePaint(Color.gray);
        plot.setRangeGridlinePaint(Color.gray);

        plot.setDomainPannable(false);
        plot.setRangePannable(false);

        // Selection renderer.
        XYLineAndShapeRenderer selectionRenderer = new XYLineAndShapeRenderer(false, true);
        plot.setRenderer(1, selectionRenderer);

        plot.setDataset(1, selectedCollection);
        
        ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);

            if (structure != null) {
                List<Residue> testResidueList = new ArrayList<>();
                for (String cLetter : nmaController.getTempComputedForChainListByStruct(structure)) {
                    testResidueList.addAll(structure.getChain(cLetter).getResidues().stream()
                            .filter(r -> r.isBase20AminoAcid() && !r.isSolvent()).collect(Collectors.toList()));
                }
                double spaceX = dataArea.getWidth() / testResidueList.size();
                double spaceY = dataArea.getHeight() / testResidueList.size();

                g2d.setStroke(new BasicStroke(2));

                for (GlobalSelection selection1 : sc.getActiveSelections()) {
                    if (selection1.isEmpty()) {
                        continue;
                    }
                    ColorProfile profile1 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection1);
                    Color color1 = uniform.getColor(selection1.getId(), profile1);
                    for (GlobalSelection selection2 : sc.getActiveSelections()) {
                        // finds continuous intervals
                        if (selection2.isEmpty()) {
                            continue;
                        }
                        ColorProfile profile2 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection2);
                        Color color2 = uniform.getColor(selection2.getId(), profile2);

                        Set<CorrelationPlot.ResidueSequence> sequences1 = getSequences(selection1.getResidues());
                        Set<CorrelationPlot.ResidueSequence> sequences2 = getSequences(selection2.getResidues());

                        // one selection with just one sequence
                        if (sc.getActiveSelectionCount() == 1 && sequences1.size() == 1) {
                            for (CorrelationPlot.ResidueSequence sequence : sequences1) {
                                drawSelection(g2d, sequence, sequence, color1, color2, spaceX, spaceY);
                            }

                        } else if ((sc.getActiveSelectionCount() == 1 && sequences1.size() > 1) || (sequences1 != sequences2)) {
                            // one selection with multiple sequences OR multiple selections  
                            for (CorrelationPlot.ResidueSequence sequence1 : sequences1) {
                                for (CorrelationPlot.ResidueSequence sequence2 : sequences2) {
                                    if (!sequence1.equals(sequence2)) {
                                        drawSelection(g2d, sequence1, sequence2, color1, color2, spaceX, spaceY);
                                    }
                                }
                            }
                        }
                    }
                }
            }
*/
    }

    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        // do nothing
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // do nothing
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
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
        // do nothing
    }

    @Override
    public void activeNMASetsChanged() {
        // do nothing
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        // do nothing
    }

    @Override
    public IDataType getDataType() {
        // do nothing
        return null;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // do nothing
    }

}
