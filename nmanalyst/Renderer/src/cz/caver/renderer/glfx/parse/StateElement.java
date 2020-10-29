package cz.caver.renderer.glfx.parse;

import cz.caver.renderer.glfx.GLFXStates;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class StateElement extends Element {
    
    public interface Type {
        
        String getName();
        
    }
    
    protected Identifier name;

    private static final Map<String, Type> types = new HashMap<>();
    private static final Map<String, Factory> factories = new HashMap<>();
    
    static {
        Capability.init();
        Blend.init();
    }
    
    public StateElement() {
        // Error state element
    }
    
    public StateElement(Identifier name) {
        super(name.getLine());
        this.name = name;
    }
    
    protected static void register(Type type, Factory factory) {
        types.put(type.getName(), type);
        factories.put(type.getName(), factory);
    }
    
    public static StateElement newState(Identifier name, ValueElement value) throws UnknownStateException, IllegalValueException {
        Type type = types.get(name.getString());
        Factory factory = factories.get(name.getString());
        if (factory == null) {
            throw new UnknownStateException(name);
        }
        return factory.newState(type, name, value);
    }
        
    public static StateElement newState(Identifier name, ValueElement.Vector value) throws UnknownStateException, IllegalValueException {
        Type type = types.get(name.getString());
        Factory factory = factories.get(name.getString());
        if (factory == null) {
            throw new UnknownStateException(name);
        }
        return factory.newState(type, name, value);
    }
    
    public static StateElement newState(Identifier name, ValueElement.Structure value) throws UnknownStateException, IllegalValueException {
        Type type = types.get(name.getString());
        Factory factory = factories.get(name.getString());
        if (factory == null) {
            throw new UnknownStateException(name);
        }
        return factory.newState(type, name, value);
    }
    
    public Identifier getName() {
        return name;
    }
    
    protected interface Factory {
        
        StateElement newState(Type type, Identifier name, ValueElement value) throws IllegalValueException;
        
        StateElement newState(Type type, Identifier name, ValueElement.Vector value) throws IllegalValueException;
        
        StateElement newState(Type type, Identifier name, ValueElement.Structure value) throws IllegalValueException;
        
    }
    
    protected static class FactoryAdapter implements Factory {

        @Override
        public StateElement newState(Type type, Identifier name, ValueElement value) throws IllegalValueException {
            throw new IllegalValueException(type, value);
        }

        @Override
        public StateElement newState(Type type, Identifier name, ValueElement.Vector value) throws IllegalValueException {
            throw new IllegalValueException(type, value);
        }

        @Override
        public StateElement newState(Type type, Identifier name, ValueElement.Structure value) throws IllegalValueException {
            throw new IllegalValueException(type, value);
        }
        
    }
    
    public static class Error extends StateElement {
        // Error state element
    }
    
    public static class Capability extends StateElement {

        public static enum Type implements StateElement.Type {
            
            //ALPHA_TEST("AlphaTest"),
            BLEND(GLFXStates.BLEND),
            CULL_FACE(GLFXStates.CULL_FACE),
            DEPTH_TEST(GLFXStates.DEPTH_TEST);
            
            private String name;

            private Type(String name) {
                this.name = name;
            }

            @Override
            public String getName() {
                return name;
            }
            
        }
        
        private Type type;
        private boolean enabled;
        
        public Capability() {
            // Error capability state element
        }
        
        public Capability(Identifier name, Type type, boolean enabled) {
            super(name);
            this.type = type;
            this.enabled = enabled;
        }

        public Type getType() {
            return type;
        }

        public boolean isEnabled() {
            return enabled;
        }
        
        public static void init() {
            Factory factory = new FactoryAdapter() {
                @Override
                public StateElement newState(StateElement.Type type, Identifier name, ValueElement value) throws IllegalValueException {
                    if (!value.isBool()) {
                        throw new IllegalValueException(type, value);
                    }
                    return new Capability(name, (Type) type, value.asBool());
                }
            };
            register(Type.BLEND, factory);
            register(Type.CULL_FACE, factory);
            register(Type.DEPTH_TEST, factory);
        }
        
    }
    
    public static class Program extends StateElement {

        public static enum Type implements StateElement.Type {
            
            PROGRAM(GLFXStates.PROGRAM);
            
            private String name;

            private Type(String name) {
                this.name = name;
            }
            
            @Override
            public String getName() {
                return name;
            }
            
        }
        
        private ProgramElement program;
        
        public Program(Identifier identifier, ProgramElement program) {
            super(identifier);
            this.program = program;
        }

        public ProgramElement getProgram() {
            return program;
        }
        
    }
    
    public static abstract class ValueState extends StateElement {
        
        protected ValueElement scalarVal;
        protected ValueElement.Vector vectorVal;
        protected ValueElement.Structure structVal;

        public ValueState(Identifier name, ValueElement value) {
            super(name);
            scalarVal = value;
        }
        
        public ValueState(Identifier name, ValueElement.Vector value) {
            super(name);
            vectorVal = value;
        }
        
        public ValueState(Identifier name, ValueElement.Structure value) {
            super(name);
            structVal = value;
        }
        
        public ValueElement getScalarValue() {
            return scalarVal;
        }

        public ValueElement.Vector getVectorValue() {
            return vectorVal;
        }

        public ValueElement.Structure getStructValue() {
            return structVal;
        }
        
    }
    
    public static class Blend extends ValueState {
        
        public static enum Type implements ValueState.Type {
            
            EQUATION(GLFXStates.BLEND_EQUATION),
            EQUATION_SEPARATE(GLFXStates.BLEND_EQUATION_SEPARATE),
            FUNC(GLFXStates.BLEND_FUNC),
            FUNC_SEPARATE(GLFXStates.BLEND_FUNC_SEPARATE);
            
            private String name;
            
            private Type(String name) {
                this.name = name;
            }

            @Override
            public String getName() {
                return name;
            }
            
        }

        private Type type;
        
        public Blend(Type type, Identifier name, ValueElement value) {
            super(name, value);
            this.type = type;
        }

        public Blend(Type type, Identifier name, ValueElement.Structure value) {
            super(name, value);
            this.type = type;
        }
        
        public Type getType() {
            return type;
        }
        
        public static void init() {
            Factory factory = new FactoryAdapter() {

                @Override
                public StateElement newState(StateElement.Type type, Identifier name, ValueElement value) {
                    Type blendType = (Type) type;
                    switch (blendType) {
                        case EQUATION:
                            return new Blend(blendType, name, value);
                        default:
                            throw new IllegalStateException();
                    }
                }
                
                @Override
                public StateElement newState(StateElement.Type type, Identifier name, ValueElement.Structure value) {
                    Type blendType = (Type) type;
                    switch (blendType) {
                        case EQUATION_SEPARATE:
                            return new Blend(blendType, name, value);
                        case FUNC:
                            return new Blend(blendType, name, value);
                        case FUNC_SEPARATE:
                            return new Blend(blendType, name, value);
                        default:
                            throw new IllegalStateException();
                    }
                }
                
            };
            register(Type.EQUATION, factory);
            register(Type.EQUATION_SEPARATE, factory);
            register(Type.FUNC, factory);
            register(Type.FUNC_SEPARATE, factory);
        }
        
    }
    
}
