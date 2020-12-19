package com.caversoft.structure.dynamics;

import com.caversoft.structure.Structure;
import cz.visitlab.core.events.IGenericEventListener;

/**
 * Interface representing a component which is able to listen and react to
 * structure dynamics events.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface DynamicsListener extends IGenericEventListener {

    /**
     * Invoked when a dynamics state of a structure is changed.
     *
     * @param structure the structure which dynamic state was changed; it should
     * never be {@code null}
     */
    public void onDynamicsStateChanged(Structure structure);

    /**
     * Invoked when a structure that is animated is changed.
     *
     * @param structure the new structure that is animated; can be {
     * @null}
     */
   // public void onAnimatedStructureChanged(Structure structure);

    /**
     * Invoked when a speed of an animation is changed.
     *
     * @param framesPerSecond the new animation speed in frames per second
     */
    //public void onAnimationSpeedChangedEvent(int framesPerSecond);
}
