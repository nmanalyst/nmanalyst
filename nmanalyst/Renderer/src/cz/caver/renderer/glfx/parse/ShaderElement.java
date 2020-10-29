package cz.caver.renderer.glfx.parse;

import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ShaderElement extends Element {

    public static enum Type {
        BLOCK, RESOURCE
    }
    
    private Type type;
    private Identifier name;
    private Set<ShaderElement.Variable> variables;
    private Block blockCode;
    private Resource resourceCode;

    public ShaderElement() {
        // Error shader element
    }

    public ShaderElement(int line) {
        super(line);
        type = Type.BLOCK;
    }

    public ShaderElement(Resource code) {
        super(code.getLine());
        type = Type.RESOURCE;
        this.resourceCode = code;
    }

    public Type getType() {
        return type;
    }

    public boolean isBlock() {
        return type == Type.BLOCK;
    }
    
    public boolean isResource() {
        return type == Type.RESOURCE;
    }
    
    public Identifier getName() {
        return name;
    }

    public void setName(Identifier name) {
        this.name = name;
    }

    public Set<Variable> getVariables() {
        return variables;
    }

    public void setVariables(Variables variables) {
        this.variables = variables.getVariables();
    }

    public Block getBlock() {
        return blockCode;
    }

    public void setBlock(Block code) {
        this.blockCode = code;
    }

    public Resource getResource() {
        return resourceCode;
    }

    public void setResource(Resource code) {
        this.resourceCode = code;
    }

    public String getSource() {
        StringBuilder sb = new StringBuilder();
        if (type == Type.BLOCK) {
            for (Variable variable : variables) {
                sb.append("#line ").append(variable.getLine()).append("\n");
                sb.append(variable.getSource()).append(";\n");
            }
            sb.append("#line ").append(blockCode.getLine()).append("\n");
            // remove curly brackets
            String code = blockCode.getSource();
            int begin = code.indexOf('{');
            int end = code.lastIndexOf('}');
            sb.append(code.substring(begin + 1, end));
        } else {
            sb.append(resourceCode.getCode());
        }
        return sb.toString();
    }

    public static class Variables extends Element {

        private Set<Variable> variables = new HashSet<>();

        public Variables() {
            super(UNDEFINED_LINE);
        }

        public Variables(Variable variable) {
            super(variable.getLine());
            variables.add(variable);
        }

        public void addVariable(Variable variable) {
            variables.add(variable);
        }

        public Set<Variable> getVariables() {
            return variables;
        }
    }

    public static class Variable extends Element {

        private boolean isInterface;
        private StorageType storageType;
        private StorageQualifier storageQualifier;
        private String type;
        private InterfaceElement iface;
        private Identifier name;
        private boolean array;
        private Location location;

        public Variable(StorageType storageType, StorageQualifier storageQualifier, String type, Identifier name, boolean array, Location location) {
            super((storageType.getType() != StorageType.Type.NONE) ? storageType.getLine() : storageQualifier.getLine());
            isInterface = false;
            this.storageType = storageType;
            this.storageQualifier = storageQualifier;
            this.type = type;
            this.name = name;
            this.array = array;
            this.location = location;
        }

        public Variable(StorageType storageType, StorageQualifier storageQualifier, InterfaceElement iface, Identifier name, boolean array, Location location) {
            super((storageType.getType() != StorageType.Type.NONE) ? storageType.getLine() : storageQualifier.getLine());
            isInterface = true;
            this.storageType = storageType;
            this.storageQualifier = storageQualifier;
            this.iface = iface;
            this.name = name;
            this.array = array;
            this.location = location;
        }

        public boolean isInterface() {
            return isInterface;
        }

        public StorageType getStorageType() {
            return storageType;
        }

        public StorageQualifier getStorageQualifier() {
            return storageQualifier;
        }

        public String getType() {
            return type;
        }

        public Identifier getName() {
            return name;
        }

        public boolean isArray() {
            return array;
        }

        public Location getLocation() {
            return location;
        }

        public String getSource() {
            StringBuilder sb = new StringBuilder();
            if (location.getType() != Location.Type.NONE) {
                sb.append("layout(location = ").append(location.getSource()).append(") ");
            }
            if (storageType.getType() != StorageType.Type.NONE) {
                sb.append(storageType.getKeyword()).append(" ");
            }
            sb.append(storageQualifier.getKeyword()).append(" ");
            if (isInterface) {
                sb.append(iface.getName().getString()).append(" ");
                sb.append(iface.getSource().getSource()).append(" ");
            } else {
                sb.append(type).append(" ");
            }
            sb.append(name.getString());
            if (isArray()) {
                sb.append("[]");
            }
            return sb.toString();
        }

        public static class Location extends Element {

            public static enum Type {
                NONE, INT, STRING
            }
            
            private Type type;
            private int intLoc;
            private String stringLoc;

            public Location() {
                super(UNDEFINED_LINE);
                type = Type.NONE;
            }

            public Location(int line, int location) {
                super(line);
                this.intLoc = location;
                type = Type.INT;
            }

            public Location(int line, String location) {
                super(line);
                this.stringLoc = location;
                type = Type.STRING;
            }

            public Type getType() {
                return type;
            }

            public int getInt() {
                return intLoc;
            }

            public String getString() {
                return stringLoc;
            }

            public String getSource() {
                if (type == Type.NONE) {
                    return "";
                }
                if (type == Type.INT) {
                    return Integer.toString(intLoc);
                } else {
                    return stringLoc;
                }
            }
        }
    }
    
}
