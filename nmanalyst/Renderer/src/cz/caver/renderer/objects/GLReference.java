package cz.caver.renderer.objects;

import java.lang.ref.PhantomReference;
import java.lang.ref.ReferenceQueue;
import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;

/**
 *
 * @author Martin Manak
 */
class GLReference extends PhantomReference<GLObject> {
  
  private static final AtomicIntegerFieldUpdater<GLReference> idUpdater = 
                       AtomicIntegerFieldUpdater.newUpdater(GLReference.class, "id");
  /**
   * The type of the referenced object that provides glGen* and glDelete*.
   */
  private final GLType type;
  
  GLReference prev = null, next = null;
  
  /**
   * The OpenGL name of the referenced object.
   */
  private volatile int id = 0;
  
  /**
   * Creates this phantom reference object.
   * 
   * @param type the type of the referenced object
   * @param id the OpenGL name of the object
   * @param obj 
   * @param queue 
   */
  GLReference(GLType type, int id, GLObject obj, ReferenceQueue<GLObject> queue) {
    super(obj, queue);
    this.type = type;
    this.id = id;
    if (id == 0) {
      enqueue(); // move to dead objects
    }
  }
  
  /**
   * Gets the OpenGL name of the referenced object.
   * 
   * This method is thread-safe.
   * 
   * @return the OpenGL name of this object.
   */
  int id() { return id; }
  
  /**
   * Atomically gets the OpenGL name of the referenced object and sets it to zero.
   * 
   * By calling this method you will give up the automatic destruction 
   * mechanism and should release the OpenGL resources manually.
   * 
   * This method is thread-safe.
   * 
   * @return the OpenGL name of this object
   */
  int release() {
    return idUpdater.getAndSet(this, 0);
  }
  
  /**
   * Gets the type of the referenced object.
   * 
   * @return the OpenGL type of the object
   */
  GLType getType() {
    return type;
  }
}
