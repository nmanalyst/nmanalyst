package cz.caver.asymmetric.macrogrid;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface MacroGridEventListener {
    
    public void gridComputed(MacroGridEvent event);
    
    public void gridRemoved(MacroGridEvent event);
    
    public void similarityComputed(MacroGridSimilarityEvent event);

    public void residueSimilarityComputed(MacroGridSimilarityEvent event);

}
