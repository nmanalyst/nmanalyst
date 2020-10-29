package cz.caver.renderer.objects;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL3;
import com.jogamp.opengl.GL4;

/**
 * An interface for generating and deleting OpenGL objects.
 *
 * @author Martin Manak
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface GLType {
  /**
   * Calls {@code gl.glGen*(...)} and returns the generated id.
   * 
   * @param gl the GL to be used for creating the object. It must be already 
   * made current.
   * 
   * @return the name of the object
   */
  int glGenObject(GL gl);
  
  /**
   * Calls {@code gl.glDelete*()} for the given object.
   * 
   * @param gl the GL to be used for deleting the object. It must be already 
   * made current.
   * 
   * @param id the id of the object to be deleted
   */
  void glDeleteObject(GL gl, int id);
  
  static abstract class AbstractGLType implements GLType {
    @Override
    public String toString() {
      return getClass().getSimpleName();
    }
  }
  
  public static final GLType Texture = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      int[] tmp = {0};
      gl.glGenTextures(1, tmp, 0);
      return tmp[0];
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.glDeleteTextures(1, new int[]{id}, 0);
    }
  };
  
  public static final GLType Framebuffer = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      int[] tmp = {0};
      gl.glGenFramebuffers(1, tmp, 0);
      return tmp[0];
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.glDeleteFramebuffers(1, new int[]{id}, 0);
    }
  };
  
  public static final GLType Buffer = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      int[] tmp = {0};
      gl.glGenBuffers(1, tmp, 0);
      return tmp[0];
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.glDeleteBuffers(1, new int[]{id}, 0);
    }
  };
  
  public static final GLType VertexArray = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      int[] tmp = {0};
      gl.getGL2ES3().glGenVertexArrays(1, tmp, 0);
      return tmp[0];
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.getGL2ES3().glDeleteVertexArrays(1, new int[]{id}, 0);
    }
  };
  
  public static final GLType Renderbuffer = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      int[] tmp = {0};
      gl.glGenRenderbuffers(1, tmp, 0);
      return tmp[0];
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.glDeleteRenderbuffers(1, new int[]{id}, 0);
    }
  };
  
  public static final GLType Program = new AbstractGLType() {
    @Override
    public int glGenObject(GL gl) {
      return gl.getGL2GL3().glCreateProgram();
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.getGL2GL3().glDeleteProgram(id);
    }
  };
  
  static class GLShader extends AbstractGLType {
    private int type;
      
    public GLShader(int type) {
      this.type = type;
    }
    
    public int getType() {
      return type;
    }

    @Override
    public int glGenObject(GL gl) {
      return gl.getGL2GL3().glCreateShader(type);
    }

    @Override
    public void glDeleteObject(GL gl, int id) {
      gl.getGL2GL3().glDeleteShader(id);
    }
  }
  
  public static final GLShader VertexShader = new GLShader(GL2GL3.GL_VERTEX_SHADER);
  public static final GLShader FragmentShader = new GLShader(GL2GL3.GL_FRAGMENT_SHADER);
  public static final GLShader GeometryShader = new GLShader(GL3.GL_GEOMETRY_SHADER);
  public static final GLShader TessControlShader = new GLShader(GL3.GL_TESS_CONTROL_SHADER);
  public static final GLShader TessEvaluationShader = new GLShader(GL3.GL_TESS_EVALUATION_SHADER);
  public static final GLShader ComputeShader = new GLShader(GL4.GL_COMPUTE_SHADER);
  
}
