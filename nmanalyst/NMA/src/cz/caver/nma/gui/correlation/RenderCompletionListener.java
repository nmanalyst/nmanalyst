package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;

/**
 * A listener interface for receiving notifications about the completion of a
 * correlation matrix rendering task.
 */
@FunctionalInterface
public interface RenderCompletionListener {

    /**
     * Invoked when a rendering task for a specific structure has successfully
     * completed.
     *
     * @param completedStructure The structure whose rendering has finished.
     */
    void onRenderCompleted(Structure completedStructure);
}
