package cz.caver.renderer.objects;

import java.lang.ref.ReferenceQueue;

/**
 * Wraps an OpenGL object and provides a safe destruction mechanism for that 
 * object.
 *
 * @author Martin Manak
 */
public class GLObject
{
  /**
   * One and only one phantom reference to this object.
   * 
   * After this object becomes phantom-reachable, GC will enqueue the reference 
   * to a reference queue. The reference queue is assigned to a GL context.
   * Since the reference keeps both the id and the type of the object, the  
   * OpenGL resources can be released when the queue is processed.
   */
  private final GLReference phantom;
  
  /**
   * Wraps an OpenGL object.
   * 
   * @param type the type of the object
   * @param id the OpenGL ID (name) of the object - the value returned by a 
   *           {@code glGen*()} method
   * @param deadObjects the queue where to put phantom references to dead 
   * objects   
   */
  protected GLObject(GLType type, int id, ReferenceQueue<GLObject> deadObjects) {
    phantom = new GLReference(type, id, this, deadObjects);
  }
  
  /**
   * Gets the OpenGL name of this object.
   * 
   * This method is thread-safe.
   * 
   * @return the OpenGL name of this object.
   */
  public int id() { return phantom.id(); }
  
  /**
   * Returns the OpenGL name of this object and sets the name to zero.
   * 
   * By calling this method you will give up the automatic destruction 
   * mechanism and should release the OpenGL resources manually.
   * 
   * This method is thread-safe.
   * 
   * @return the OpenGL name of this object
   */
  public int release() { 
    int ret = phantom.release(); 
    if (ret != 0) {
      phantom.enqueue(); // id changed to 0, move this reference to dead objecs
    }
    return ret;
  }
  
  /**
   * Gets the phantom reference to this object.
   * 
   * The phantom is stored inside this object and all phantoms can be linked to
   * a linked list. Note that the phantom will be added to the associated 
   * reference queue (i.e., dead objects) after the GC finds out that this 
   * GLObject is only phantom-reachable (i.e., dead). This is the fundamental 
   * part of the safe-destruction mechanism.
   * 
   * @return the phantom reference to this object 
   */
  GLReference getPhantom() {
    return phantom;
  }
}
