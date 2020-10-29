package cz.caver.renderer.glfx;

import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public enum GLFXEnums {
    
    ONE("GL_ONE"),
    ZERO("GL_ZERO");
    
    private String name;
    private static final Map<String, GLFXEnums> values = new HashMap<>();
    
    static {
        for (GLFXEnums value : values()) {
            values.put(value.getName(), value);
        }
    }
    
    private GLFXEnums(String name) {
        this.name = name;
    }

    public static GLFXEnums getValue(String name) {
        return values.get(name);
    }
    
    public String getName() {
        return name;
    }
    
}
