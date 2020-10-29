package cz.caver.visualization.newAPI.editable;

import cz.caver.core.events.IGenericEventListener;
import cz.caver.visualization.newAPI.gui.ICanvasPainter;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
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
