package cz.caver.renderer.objects;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GLAutoDrawable;

/**
 * This is just a use-case study for the OpenGL objects.
 *
 * @author Martin Manak
 */
class UseCase {
  void init(GLAutoDrawable drawable) {
    GLFactory factory = GLFactory.getInstance(drawable.getGL());
    if (factory == null) {
      System.err.println("Could not register a factory for OpenGL objects.");
    }
  }
  
  void dispose(GLAutoDrawable drawable) {
    GL gl = drawable.getGL();
    
    GLFactory f = GLFactory.getInstance(gl);
    if (f == null) {
      System.err.println("No factory exists for this GL object.");
    }
    f.deleteAllObjects(gl);
    boolean ok = f.removeInstance();
    if (!ok) {
      System.err.println("Could not unregister a factory for OpenGL objects.");
    }
  }
  
  void display(GLAutoDrawable drawable) {
    GLFactory f = GLFactory.getInstance(drawable.getGL());
    f.deleteDeadObjects(drawable.getGL());
  }
  
  GLObject texture;
  void rendering(GL2 gl) {
    GLFactory f = GLFactory.getInstance(gl);
    
    texture = f.genObject(GLType.Texture, gl);
    
    gl.glBindTexture(GL2.GL_TEXTURE_2D, texture.id());
    // work with the texture
    
    // when done:
    texture = null; // the texture will be deleted later
    gl.glDeleteTextures(1, new int[]{texture.release()}, 0);
  }
}
