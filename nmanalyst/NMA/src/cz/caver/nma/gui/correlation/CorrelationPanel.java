package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import cz.caver.visualization.shapes.selection.RectangularSelectionShape;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.Collection;
import java.util.HashSet;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.Plot;
import org.jfree.ui.RectangleEdge;

public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController> implements SelectionListener, SelectionActivityListener, SelectionChangeListener {

    SelectionController selectionController = SelectionController.getDefault();
    GlobalSelection globalSelection;

    public CorrelationPanel() {
        super(NMADataType.CORRELATION, NMAController.class);

        if (selectionController != null) {
            selectionController.addSelectionListener(this);
            selectionController.addSelectionActivityListener(this);
            selectionController.addSelectionChangeListener(this);
        }
    }

    public void createSelection() {
        if (globalSelection == null) {
            Structure structure = NMAController.getDefault().getSelectedStructure();
            globalSelection = new GlobalSelection(selectionController.generateSelectionId(), "Correlations#" + selectionController.generateSelectionId());
            StructureSelection selection = new StructureSelection(structure, globalSelection);
            globalSelection.addStructureSelection(structure, selection);
            selectionController.addSelection(globalSelection.getName(), globalSelection);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        if (controller.getDataset(NMADataType.CORRELATION) != null) {
            return new PropertyFilterPanel(controller.getDataset(NMADataType.CORRELATION), NMAPropertyID.CORRELATION);
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(CorrelationDataset dataset) {
        return new CorrelationPlot(dataset);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setZoomFillPaint(new Color(0, 255, 0, 63).toColor());
            if (selectionController.getActiveSelectionCount() != 1 && globalSelection == null) {
                createSelection();
            } else if (globalSelection == null) {
                globalSelection = selectionController.getActiveSelections().get(0);
            }

        } else {
            setZoomFillPaint(new Color(0, 0, 255, 63).toColor());
        }

        super.mousePressed(event);
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        repaint();
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        if (selectionStartPoint != null && selectionEndPoint != null) {
            CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
            NumberAxis axis = plot.getAxis();
            int sX = (int) Math.round(axis.java2DToValue(selectionStartPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int sY = (int) Math.round(axis.java2DToValue(selectionStartPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));
            int eX = (int) Math.round(axis.java2DToValue(selectionEndPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int eY = (int) Math.round(axis.java2DToValue(selectionEndPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));

            if (Math.abs(sX - eX) > 30) {
                int a = 0;
            }

            HashSet<Residue> residues = new HashSet<>();
            Structure structure = controller.getSelectedStructure();
            for (int i = Math.min(sX, eX); i < Math.max(sX, eX); i++) {
                Residue r = structure.findResidue(String.valueOf(i));
                if (r != null) {
                    residues.add(r);
                }
            }
            for (int i = Math.min(sY, eY); i < Math.max(sY, eY); i++) {
                Residue r = structure.findResidue(String.valueOf(i));
                if (r != null) {
                    residues.add(r);
                }
            }

            if (selectionController.getSelection(globalSelection.getName()) == null) {
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
            globalSelection.clear();
            globalSelection.select(residues);
            selectionController.fireSelectionChanged(globalSelection);
            if (residues.isEmpty()) {
                selectionController.removeSelection(globalSelection);
            }
        }
    }
    
      /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        super.mouseReleased(event);
        globalSelection = null;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the line if the selection started in tunnel profile area rectangle otherwise.
     */
    @Override
    public AbstractSelectionShape generateSelectionShape(Point2D selectionStartPoint, Point2D selectionEndPoint) {
        return new RectangularSelectionShape(selectionStartPoint, selectionEndPoint);
    }

//==============================================================================
// SelectionListener
//==============================================================================
    @Override
    public void selectionAdded(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }
//==============================================================================
// SelectionActivityListener
//==============================================================================

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

//==============================================================================
// SelectionChangeListener
//==============================================================================
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
    }

}
