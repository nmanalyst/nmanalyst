package cz.caver.renderer.glfx.parse;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class PassElement extends Element {
    
    private int order;
    private List<StateElement> states = new ArrayList<>();

    public PassElement(int line) {
        super(line);
    }

    public int getOrder() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    public List<StateElement> getStates() {
        return states;
    }

    public void setStates(States params) {
        this.states = params.asList();
    }

    public static class States extends Element {

        List<StateElement> states = new ArrayList<>();

        public States(StateElement state) {
            super(state.getLine());
            states.add(state);
        }

        public void addState(StateElement state) {
            states.add(state);
        }

        public List<StateElement> asList() {
            return states;
        }
        
    }
    
}
