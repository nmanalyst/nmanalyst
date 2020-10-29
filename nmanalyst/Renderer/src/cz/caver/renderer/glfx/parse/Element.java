package cz.caver.renderer.glfx.parse;

import cz.caver.renderer.glsl.GLSLKeywords;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class Element implements GLSLKeywords {
    
    public static final int UNDEFINED_LINE = -1;
    
    private int line;

    /**
     * Error support constructor.
     */
    public Element() {
        this(UNDEFINED_LINE);
    }
    
    public Element(int line) {
        this.line = line;
    }

    public int getLine() {
        return line;
    }
    
    public static class Include extends Element {
        
        private String path;

        public Include(int line, String path) {
            super(line);
            this.path = path;
        }

        public String getPath() {
            return path;
        }
        
    }
    
    public static class Identifier extends Element {
        
        private String name;
        
        public Identifier(int line, String name) {
            super(line);
            this.name = name;
        }

        public String getString() {
            return name;
        }
        
    }
    
    public static class Literal extends Element {
        
        private Type type;
        private boolean boolVal;
        private int intVal;
        private float floatVal;
        private String stringVal;
        
        public static enum Type {
            BOOLEAN, INTEGER, FLOAT, STRING
        }
        
        public Literal(int line, boolean value) {
            super(line);
            type = Type.BOOLEAN;
            this.boolVal = value;
        }
        
        public Literal(int line, int value) {
            super(line);
            type = Type.INTEGER;
            intVal = value;
        }
        
        public Literal(int line, float value) {
            super(line);
            type = Type.FLOAT;
            floatVal = value;
        }
        
        public Literal(int line, String value) {
            super(line);
            type = Type.STRING;
            stringVal = value;
        }

        public Type getType() {
            return type;
        }
        
        public boolean getBool() {
            return boolVal;
        }
        
        public int getInt() {
            return intVal;
        }

        public float getFloat() {
            return floatVal;
        }

        public String getString() {
            return stringVal;
        }
        
    }
    
    public static class StorageQualifier extends Element {
        
        public static enum Type {
            
            NONE(""),
            IN(GLSLKeywords.IN),
            OUT(GLSLKeywords.OUT);
            
            private String keyword;

            private Type(String keyword) {
                this.keyword = keyword;
            }

            public String getKeyword() {
                return keyword;
            }
            
        }
        
        private Type type;

        public StorageQualifier() {
            super(UNDEFINED_LINE);
            type = Type.NONE;
        }
        
        public StorageQualifier(int line, Type type) {
            super(line);
            this.type = type;
        }

        public Type getType() {
            return type;
        }
        
        public String getKeyword() {
            return type.getKeyword();
        }
        
    }
    
    public static class StorageType extends Element {
        
        public static enum Type {
            
            NONE(""),
            CENTROID(GLSLKeywords.CENTROID),
            PATCH(GLSLKeywords.PATCH);
            
            private String keyword;

            private Type(String keyword) {
                this.keyword = keyword;
            }

            public String getKeyword() {
                return keyword;
            }
            
        }
        
        private Type type;

        public StorageType() {
            super(UNDEFINED_LINE);
            type = Type.NONE;
        }
        
        public StorageType(int line, Type type) {
            super(line);
            this.type = type;
        }

        public Type getType() {
            return type;
        }
        
        public String getKeyword() {
            return type.getKeyword();
        }
        
    }
    
    public static class Block extends Element {
        
        private String source;

        public Block(int line, String source) {
            super(line);
            this.source = source;
        }

        public String getSource() {
            return source;
        }
        
    }
    
    public static class Resource extends Element {
        
        private String path;
        private String code;

        public Resource(int line) {
            super(line);
        }
        
        public void setPath(String path) {
            this.path = path;
        }

        public String getPath() {
            return path;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
        
    }
    
}
