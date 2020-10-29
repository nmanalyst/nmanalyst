package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.Mesh;
import com.jogamp.opengl.GL2GL3;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Interface that describes operations with geometry buffers.
 */
public interface GeomBuffer {

    public static enum Attribute {
        
        POSITION("g_Position"),
        NORMAL("g_Normal"),
        COLOR("g_Color"),
        TEX_COORD("g_TexCoord"),
        ID("g_ID");
        
        private final String glslName;
        private static final Map<String, Attribute> attribsByGLSLName;
        
        static {
            attribsByGLSLName = new HashMap<>();
            for (Attribute attrib : Attribute.values()) { // ok, constants are init first
                attribsByGLSLName.put(attrib.getGLSLName(), attrib);
            }
        }
        
        private Attribute(String glslName) {
            this.glslName = glslName;
        }
        
        public String getGLSLName() {
            return glslName;
        }
        
        public static Attribute getByGLSLName(String glslName) {
            return attribsByGLSLName.get(glslName);
        }
        
    }
    
    public Set<Attribute> getAttributes();
    
    public boolean hasAttribute(Attribute attrib);
    
    /**
     * Generates buffers for vertexes and facets for GL gl.
     *
     * @param gl gl for which will be buffers generated
     */
    public void generateGLBuffers(GL2GL3 gl);

    /**
     * Binds buffers to GL.
     *
     * @param attributeLocs a map of buffer attributes that will be bound to
     * GL attribute locations.
     */
    public void bind(Map<String, Integer> attributeLocs);
    
    public void unbind();
    
    /**
     * Invalidates gl and its buffers which are set to null.
     */
    public void invalidateGLBuffers();

    /**
     * Invalidates and deletes gl and its buffers which are set to null.
     */
    public void invalidateAndDeleteGLBuffers();

    /**
     * Gets GL2 gl if exists.
     *
     * @return GL gl if exists, null otherwise
     */
    public GL2GL3 getGL();

    /**
     * Indicates if buffers were initialized.
     *
     * @return true if buffers were initialized, false otherwise
     */
    public boolean hasGLBuffers();

    /**
     * @return Number of all facets in the buffer.
     */
    public int getFacetsCount();

    /**
     * @return Number of all vertices in the buffer.
     */
    public int getVerticesCount();

    public Mesh getMesh();
    
}
