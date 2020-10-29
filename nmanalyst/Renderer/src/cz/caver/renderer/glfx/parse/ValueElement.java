package cz.caver.renderer.glfx.parse;

import cz.caver.renderer.glsl.GLSLKeywords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ValueElement extends Element {

    public static enum Type {
        ENUM, BOOLEAN, FLOAT, INTEGER, STRING
    }
    
    private Type type;
    private Identifier enumVal;
    private Literal litVal;

    public ValueElement(Identifier value) {
        super(value.getLine());
        type = Type.ENUM;
        this.enumVal = value;
    }

    public ValueElement(Literal value) {
        super(value.getLine());
        type = typeOf(value);
        this.litVal = value;
    }

    public Type getType() {
        return type;
    }

    public String asEnum() {
        return enumVal.getString();
    }

    public boolean asBool() {
        return litVal.getBool();
    }

    public int asInt() {
        return litVal.getInt();
    }

    public float asFloat() {
        return litVal.getFloat();
    }

    public String asString() {
        return litVal.getString();
    }

    public boolean isBool() {
        return type == Type.BOOLEAN;
    }
    
    private Type typeOf(Literal value) {
        switch (value.getType()) {
            case BOOLEAN:
                return Type.BOOLEAN;
            case FLOAT:
                return Type.FLOAT;
            case INTEGER:
                return Type.INTEGER;
            case STRING:
                return Type.STRING;
            default:
                throw new IllegalArgumentException("value");
        }
    }
    
    public static class ValueList extends Element {
        
        private List<ValueElement> values = new ArrayList<>();
        
        public ValueList(ValueElement value) {
            super(value.getLine());
            values.add(value);
        }

        public void addValue(ValueElement value) {
            values.add(value);
        }
        
        public List<ValueElement> getValues() {
            return values;
        }
        
        public int getSize() {
            return values.size();
        }
        
        public ValueElement.Type getHomogeneousType() {
            return values.get(0).getType();
        }
        
        public boolean isHomogeneous() {
            boolean result = true;
            ValueElement.Type type = values.get(0).getType();
            for (int index = 1; index < values.size(); index++) {
                result = result && (type == values.get(index).getType());
            }
            return result;
        }
        
        public int[] asIntList() {
            int[] result = new int[values.size()];
            for (int i = 0; i < values.size(); i++) {
                result[i] = values.get(i).asInt();
            }
            return result;
        }
        
        public float[] asFloatList() {
            float[] result = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                result[i] = values.get(i).asFloat();
            }
            return result;
        }
        
    }
    
    public static class Structure extends Element {
        
        private ValueList values;

        public Structure(ValueList values) {
            super(values.getLine());
            this.values = values;
        }

        public List<ValueElement> getValues() {
            return values.getValues();
        }

        public int getSize() {
            return values.getSize();
        }
        
    }
    
    public static class Vector extends Element {
        
        public enum Type {
            FLOAT, INTEGER
        }
        
        private Type type;
        private int intComps[];
        private float floatComps[];
        
        private static final Set<String> vectorTypes;
        
        static {
            Set<String> types = new HashSet<>();
            types.add(GLSLKeywords.VEC2);
            types.add(GLSLKeywords.VEC3);
            types.add(GLSLKeywords.VEC4);
            types.add(GLSLKeywords.IVEC2);
            types.add(GLSLKeywords.IVEC3);
            types.add(GLSLKeywords.IVEC4);
            vectorTypes = Collections.unmodifiableSet(types);
        }
        
        public Vector() {
            // Error vector
        }
        
        public Vector(int line, float[] components) {
            super(line);
            type = Type.FLOAT;
            floatComps = components;
        }
        
        public Vector(int line, int[] components) {
            super(line);
            type = Type.INTEGER;
            intComps = components;
        }
        
        public Type getComponentType() {
            return type;
        }

        public int getDimension() {
            if (type == Type.FLOAT) {
                return floatComps.length;
            } else if (type == Type.INTEGER) {
                return intComps.length;
            }
            return 0;
        }

        public int[] getIntComponents() {
            return intComps;
        }

        public float[] getFloatComponents() {
            return floatComps;
        }
        
        public static boolean isValidType(Identifier type) {
            return vectorTypes.contains(type.getString());
        }
        
    }
    
}
