package cz.caver.renderer.glfx.parse;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TechniqueElement extends Element {
    
    public static final String EMPTY = "empty";
    public static final String DEFAULT = "default";
    
    private Identifier name;
    private List<PassElement> passes;

    public TechniqueElement(int line) {
        super(line);
    }

    public Identifier getName() {
        return name;
    }

    public void setName(Identifier name) {
        this.name = name;
    }

    public List<PassElement> getPasses() {
        return passes;
    }

    public void setPasses(Passes passes) {
        this.passes = passes.getPasses();
    }
    
    public String getNameAsString() {
        return name.getString();
    }
    
    public static class Passes extends Element {

        private List<PassElement> passes = new ArrayList<>();
        
        public Passes(PassElement pass) {
            super(pass.getLine());
            passes.add(pass);
        }
        
        public void addPass(PassElement pass) {
            pass.setOrder(passes.size());
            passes.add(pass);
        }

        public List<PassElement> getPasses() {
            return passes;
        }
        
    }
    
}
