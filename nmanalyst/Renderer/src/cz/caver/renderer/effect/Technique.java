package cz.caver.renderer.effect;

import java.util.Collections;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Technique {
    
    public static final String EMPTY_TECHNIQUE = "empty";
    public static final String DEFAULT_TECHNIQUE = "default";
    
    private String name;
    private List<Pass> passes;

    public Technique(String name, List<Pass> passes) {
        this.name = name;
        this.passes = passes;
    }

    public String getName() {
        return name;
    }
    
    public Pass getPass(int index) {
        return passes.get(index);
    }
    
    public List<Pass> getPasses() {
        return Collections.unmodifiableList(passes);
    }
    
    public int getPassesCount() {
        return passes.size();
    }
    
}