package cz.caver.renderer.objects;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2ES3;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLContext;

/**
 * A factory for creating and managing OpenGL objects.
 * <p>
 * Each factory is mapped to exactly one OpenGL context. All OpenGL objects 
 * created in this context, e.g., textures, buffers, FBOs, etc., should be 
 * created via the corresponding factory. The factory tracks all created objects 
 * via phantom references. The GC detects dead objects and enqueues them for 
 * disposal. The disposal of dead objects must be done explicitly when a frame 
 * is being rendered (when the OpenGL context of the factory is current). All 
 * objects (dead or alive) must be disposed explicitly when the OpenGL context 
 * is being disposed.
 * </p><p>
 * Do not keep instances of this class in member variables, rather use the 
 * method {@code GLFactory.getInstance(GL)}.
 * </p>
 * 
 * @author Martin Manak
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLFactory
{
  /**
   * The first factory in the list of all factories.
   */
  private static volatile GLFactory firstFactory = null;
  
  private static final class Lock {}
  private static final Lock factoryListLock = new Lock();
  private static final Lock referenceListLock = new Lock();
  
  private static final Map<Integer, GLType> shaderTypes = new HashMap<>();
  
  static {
    shaderTypes.put(GLType.VertexShader.getType(), GLType.VertexShader);
    shaderTypes.put(GLType.FragmentShader.getType(), GLType.FragmentShader);
    shaderTypes.put(GLType.GeometryShader.getType(), GLType.GeometryShader);
    shaderTypes.put(GLType.TessControlShader.getType(), GLType.TessControlShader);
    shaderTypes.put(GLType.TessEvaluationShader.getType(), GLType.TessEvaluationShader);
    shaderTypes.put(GLType.ComputeShader.getType(), GLType.ComputeShader);
  }
  
  /**
   * The next factory in the list of all factories.
   */
  private GLFactory nextFactory = null;
  
  /**
   * The head of the list of all objects that were not yet deleted
   */
  private volatile GLReference firstReference = null;
  
  /**
   * The queue for dead objects, filled by GC or manually via 
   * {@code GLObject.release()}.
   */
  private final ReferenceQueue<GLObject> deadObjects = new ReferenceQueue<>();
  
  /**
   * The unique identifier of the OpenGL context of this factory.
   */
  private final long contextKey;
  
  /**
   * Creates this instance, but does not link it to the list.
   * 
   * @param contextKey the unique identifier of an OpenGL context of this 
   * factory 
   */
  private GLFactory(long contextKey) {
    this.contextKey = contextKey;
  }
  
  /**
   * Removes this factory from the list of all factories.
   * 
   * @return {@code true} if the factory has been successfully removed, 
   * {@code false} if the factory was not in the list.
   */
  public boolean removeInstance() {
    synchronized (factoryListLock) {
      
      // Handle special cases:
      GLFactory curr = firstFactory;
      if (this == curr) {
        // a) The factory to be removed is the head of the list
        firstFactory = curr.nextFactory;
        curr.nextFactory = null;
        return true;
      } else if (curr == null) {
        // b) The list of factories is empty (the head is null)
        return false;
      }
      
      // Find the factory in the list and remove it:
      GLFactory prev = curr; // previous factory
      curr = curr.nextFactory;  // current factory
      while (curr != null) {
        if (curr == this) {
          // Remove this factory from the list.
          prev.nextFactory = curr.nextFactory;
          curr.nextFactory = null;
          return true; 
        } else {
          // Proceed to the next factory
          prev = curr;
          curr = curr.nextFactory;
        }
      }
    }
    return false; // This factory has not been found in the list
  }
  
  /**
   * Deletes all OpenGL objects tracked by this factory.
   * 
   * This method should be called when an OpenGL context is being disposed.
   * 
   * @param gl the GL of the current context
   */
  public void deleteAllObjects(GL gl) {
    if (contextKey != getKey(gl.getContext())) {
      throw new IllegalArgumentException("Wrong factory for this GL.");
    }
    GLReference ref;
    RuntimeException firstEx = null;
    synchronized (referenceListLock) {
      ref = firstReference;
      assert (ref == null || ref.prev == null);
      firstReference = null;

      // delete all objects in the list
      while (ref != null) {
        // get the data from teh reference
        final GLReference next = ref.next;
        final GLType type = ref.getType();
        final int id = ref.release(); 
        
        ref.prev = null;
        ref.next = null;
        ref.clear();
        ref = next;

        // release OpenGL resources
        if (id != 0) {
          try {
            type.glDeleteObject(gl, id);
          } catch (RuntimeException ex) {
            if (firstEx == null) {
              firstEx = ex;
            }
          }
        }
      }
    }
    
    if (firstEx != null) {
      throw firstEx;
    }
    
    deleteDeadObjects(gl);
  }
  
  /**
   * Deletes enqueued dead OpenGL objects.
   * 
   * @param gl the GL of the current context
   */
  public void deleteDeadObjects(GL gl) {
    if (contextKey != getKey(gl.getContext())) {
      throw new IllegalArgumentException("Wrong factory for this GL.");
    }
    
    Reference<? extends GLObject> ref = deadObjects.poll();
    if (ref == null) {
      return;
    }
    
    // process the reference queue
    RuntimeException firstEx = null;
    while (ref != null) 
    {
      // get the data from the reference
      final GLReference glref = (GLReference)ref;
      final GLType type = glref.getType();
      final int id = glref.release();
      
      // remove the reference from the list
      synchronized (referenceListLock) {
        GLReference prev = glref.prev, next = glref.next;
        if (glref == firstReference) {
          assert(prev == null);
          firstReference = next;
        }
        if (prev != null) {
          prev.next = next;
          glref.prev = null;
        }
        if (next != null) {
          next.prev = prev;
          glref.next = null;
        }
      }
      
      ref.clear();
      
      // release OpenGL resources
      if (id != 0) {
        try {
          type.glDeleteObject(gl, id);
        } catch (RuntimeException ex) {
          if (firstEx == null) {
            firstEx = ex;
          }
        }
      }
      
      // proceed to the next dead object
      ref = deadObjects.poll();
    }
    
    if (firstEx != null) {
      throw firstEx;
    }
  }
  
  /**
   * Generates an OpenGL object.
   * 
   * This factory keeps a track of all created objects and all dead objects. GC 
   * decides when an object dies.
   * You are required to delete dead objects explicitly in your rendering loop 
   * (when the context is current) and also to delete all objects
   * explicitly when the current context is being disposed.
   * 
   * @param type the type of the object to generate
   * @param gl the GL of the current context
   * @return the OpenGL object, never {@code null}
   * 
   * @see #deleteDeadObjects(com.jogamp.opengl.GL) 
   * @see #deleteAllObjects(com.jogamp.opengl.GL) 
   * @see com.jogamp.opengl.GLEventListener
   */
  public GLObject genObject(GLType type, GL gl) {
    if (contextKey != getKey(gl.getContext())) {
      throw new IllegalArgumentException("Wrong factory for this GL.");
    }
    
    int id = type.glGenObject(gl);
    GLObject ret = new GLObject(type, id, deadObjects);
    
    // add the phantom to the list of references
    GLReference ref = ret.getPhantom();
    assert ref.prev == null && ref.next == null;
    synchronized (referenceListLock) {
      if (firstReference != null) {
        ref.next = firstReference;
        firstReference.prev = ref;
      }
      firstReference = ref;
    }
    return ret;
  }
  
  /**
   * Generates an OpenGL buffer. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @return the OpenGL buffer, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL) 
   */
  public GLObject genBuffer(GL gl) {
    return genObject(GLType.Buffer, gl);
  }
  
  public GLObject genVertexArray(GL2ES3 gl) {
    return genObject(GLType.VertexArray, gl);
  }
  
  /**
   * Generates an OpenGL framebuffer. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @return the OpenGL buffer, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL) 
   */
  public GLObject genFramebuffer(GL gl) {
    return genObject(GLType.Framebuffer, gl);
  }
  
  /**
   * Generates an OpenGL renderbuffer. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @return the OpenGL buffer, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL) 
   */
  public GLObject genRenderbuffer(GL gl) {
    return genObject(GLType.Renderbuffer, gl);
  }
  
  /**
   * Generates an OpenGL texture. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @return the OpenGL texture, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL) 
   */
  public GLObject genTexture(GL gl) {
    return genObject(GLType.Texture, gl);
  }
  
  /**
   * Creates an OpenGL program. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @return the OpenGL texture, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL)
   */
  public GLObject createProgram(GL2GL3 gl) {
    return genObject(GLType.Program, gl);
  }
  
  /**
   * Creates an OpenGL shader. Shortcut to genObject.
   * 
   * @param gl the GL of the current context
   * @param type the OpenGL shader type
   * @return the OpenGL texture, never {@code null}
   * 
   * @see #genObject(GLType, com.jogamp.opengl.GL)
   */
  public GLObject createShader(GL2GL3 gl, int type) {
    GLType shaderType = shaderTypes.get(type);
    return genObject(shaderType, gl);
  }
  
  /**
   * Gets the factory for creating OpenGL objects in the given context.
   * If no such factory exists, it will be created.
   * 
   * @param gl the GL object for which context to get the factory
   * @return the factory, never {@code null}
   */
  public static GLFactory getInstance(GL gl) {
    final long key = getKey(gl.getContext());
    
    synchronized (factoryListLock) {
      GLFactory curr = firstFactory;
      while (curr != null) {
        if (curr.contextKey == key) {
          return curr;
        } else {
          curr = curr.nextFactory;
        }
      }
      
      // Add a new factory to the list - for the given context.
      curr = new GLFactory(key);
      curr.nextFactory = firstFactory;
      firstFactory = curr;
      return curr;
    }
  }
  
  /**
   * Gets the key of a context.
   * 
   * @param ctx the context for which to get the key
   * @return the key of the context
   */
  private static long getKey(GLContext ctx) {
    return ctx.getHandle();
  }
}
