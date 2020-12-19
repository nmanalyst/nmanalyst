package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.gui.ICanvasPainter;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;

/**
 * The common interface designed for receiving events related to classes inhering from {@link IEditableClass}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableEventListener extends IGenericEventListener {

    /**
     * Invoked when one or multiple variables of some {@link IEditableClass} has been modified.
     *
     * @param editable  the editable class responsible for invocation
     * @param variables the collection of variables that were modified
     */
    public void onEditableVariablesModified(IEditableClass editable, Collection<IEditableVariable<?>> variables);
}
