package com.caversoft.structure.dynamics;

import com.caversoft.structure.Structure;
import cz.visitlab.core.controller.AbstractController;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Iterator;
import javax.swing.Timer;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manager for handling molecular dynamics. It enables to reply an animation of
 * molecular movements.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = DynamicsController.class)
public class DynamicsController extends AbstractController implements ActionListener {

    /**
     * Returns the instance of this controller using the default lookup API.
     *
     * @return instance of this controller
     */
    public final static DynamicsController getDefault() {
        return Lookup.getDefault().lookup(DynamicsController.class);
    }

    /**
     * A private enum used to determine the current state of the dynamic
     * controller.
     */
//    private enum DynamicsState {
//        STOPPED, PLAYING, PAUSED
//    }
    /**
     * Animation step: a count of frames taken at one time.
     */
    private int step;
    /**
     * A speed of an animation in frames per second.
     */
    private int framesPerSecond;
    /**
     * Frame from which animation starts when animation step is greater than 1.
     */
    private int offset;
    /**
     * Animation loop (repeat) flag.
     */
    private boolean loopEnabled;
    /**
     * Defines timing of an animation (delay etc.).
     */
    private Timer timer;
    /**
     * Current dynamic structure which is being animated.
     */
    private Structure structure = null;

    private long lastUpdateTime;

    public DynamicsController() {
        loopEnabled = true;
        timer = new Timer(1, this);
        timer.setRepeats(true);
        step = 1;
        framesPerSecond = 5;
    }

    public int getStep() {
        return step;
    }

    public void setStep(int step) {
        this.step = step;
        offset = ((int) structure.getCurrentFrame()) % step;
        structure.setAnimationStep(step);
    }

    public int getOffset() {
        return offset;
    }

    public boolean isLoopEnabled() {
        return loopEnabled;
    }

    public void setLoopEnabled(boolean loopEnabled) {
        this.loopEnabled = loopEnabled;
    }

    /**
     * Returns a currently animated structure.
     *
     * @return the animated structure
     */
    public Structure getStructure() {
        return structure;
    }

    /**
     * Sets a new currently animated structure.
     *
     * @param structure the new structure to animate
     */
    public void setStructure(Structure structure) {
        this.structure = structure;
        //fireAnimatedStructureChangedEvent();
    }

    /**
     * Enables to set a speed of an animation. It can be changed "on the fly".
     *
     * @param speed desired speed in frames per second
     */
    public void setFramesPerSecond(int framesPerSecond) {
        this.framesPerSecond = framesPerSecond;
        //fireAnimationSpeedChangedEvent();
    }

    /**
     * Returns a speed of an animation in frames per second.
     *
     * @return the speed of animation
     */
    public int getFramesPerSecond() {
        return framesPerSecond;
    }

    /**
     * Initializes a playback of an animation. It starts to replay exactly where
     * it was paused.
     */
    public void play() {
        lastUpdateTime = System.nanoTime();
        // event will be sent when timer ticks
        //state = DynamicsState.PLAYING;
        timer.start();
    }

    /**
     * Stops playback of an animation and resets the current frame to the first
     * one.
     */
    public void stop() {
        timer.stop();
        // state = DynamicsState.STOPPED;
        structure.setCurrentFrame(0);
        fireDynamicsStateChangedEvent();
    }

    /**
     * Pauses a playback of an animation.
     */
    public void pause() {
        timer.stop();
        //  state = DynamicsState.PAUSED;
        if (step > 1) {
            int frame = structure.getNearestSnaphotId();
            structure.setCurrentFrame(frame);
        }
        fireDynamicsStateChangedEvent();
    }

    /**
     * Jumps to a given frame.
     *
     * @param frame destination frame
     */
    public void setCurentFrame(float frame) {
        structure.setCurrentFrame(frame);
        // setting the step effectively updates the offset of the replay
        setStep(step);
        fireDynamicsStateChangedEvent();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Reaction to the timer tick. It shifts an animation if some structure is
     * selected for animation, otherwise it stops replaying.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        if (structure != null) {
            long time = System.nanoTime();

            float frames = framesPerSecond * (time - lastUpdateTime) / 1000000000f;
            // update structure time
            structure.timeShift(step * frames);
            fireDynamicsStateChangedEvent();
            // keep last update time
            lastUpdateTime = time;
        } else {
            timer.stop();
        }
    }

    /**
     * Notifies all listeners that something has changed in an animation process
     * (eg. shift to next frame, stop animation...)
     */
    private void fireDynamicsStateChangedEvent() {
        Iterator<DynamicsListener> lists = getSpecificListeners(DynamicsListener.class).iterator();
        while (lists.hasNext()) {
            lists.next().onDynamicsStateChanged(structure);
        }
    }

    /**
     * Notifies all listeners that a structure that is animated by this
     * controller has been changed.
     */
//    private void fireAnimatedStructureChangedEvent() {
//        Iterator<DynamicsListener> lists = listeners.iterator();
//        while (lists.hasNext()) {
//            lists.next().onAnimatedStructureChanged(structure);
//        }
//    }

    /**
     * Notifies all listeners that a speed of an animation has been changed.
     */
//    private void fireAnimationSpeedChangedEvent() {
//        Iterator<DynamicsListener> lists = listeners.iterator();
//        while (lists.hasNext()) {
//            lists.next().onAnimationSpeedChangedEvent(framesPerSecond);
//        }
//    }
    /**
     * Detects if an animation is currently replaying or not.
     *
     * @return {@code true} if an animation is running, {@code false} otherwise
     */
    public boolean isRunning() {
        return timer.isRunning();
    }
}
