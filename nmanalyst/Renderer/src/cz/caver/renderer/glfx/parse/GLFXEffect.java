package cz.caver.renderer.glfx.parse;

import java.util.Collections;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLFXEffect {
    
    private String sharedCode;
    private Set<TechniqueElement> techniques;

    public GLFXEffect(String sharedCode, Set<TechniqueElement> techniques) {
        this.sharedCode = sharedCode;
        this.techniques = techniques;
    }
    
    public String getSharedCode() {
        return sharedCode;
    }
    
    public Set<TechniqueElement> getTechniques() {
        return Collections.unmodifiableSet(techniques);
    }
    
}
