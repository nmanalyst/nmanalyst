package cz.caver.asymmetric.macrogrid;

/**
 *
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public interface MacroGridEventListener {
    
    public void gridComputed(MacroGridEvent event);
    
    public void gridRemoved(MacroGridEvent event);
    
    public void similarityComputed(MacroGridSimilarityEvent event);

    public void residueSimilarityComputed(MacroGridSimilarityEvent event);

}
