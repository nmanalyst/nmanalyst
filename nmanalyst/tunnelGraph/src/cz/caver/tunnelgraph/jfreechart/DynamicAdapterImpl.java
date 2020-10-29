package cz.caver.tunnelgraph.jfreechart;

import com.caversoft.structure.Structure;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.swing.Timer;

/**
 *
 * @author Mephysto
 */
public class DynamicAdapterImpl implements DynamicAdapter, ActionListener {

    private static DynamicAdapterImpl instance = null;

    public static DynamicAdapter get(Structure mol) {
        if (instance == null) {
            instance = new DynamicAdapterImpl(mol);
        }

        return instance;
    }
    private int currentFrame = 0;
    private int nextFrame = 0;
    private int overallTime = -1;
    private float timeForOneFrame = -1;
    private boolean paused = false;
    private float speed = 1;
    private Timer timer;
    private long interpolStartTime = 0;
    private float interpolationCoef = 0;
    private boolean loop = false;
    private Structure parent = null;
    private List<DynamicAdapterEventListener> _listeners = new ArrayList<DynamicAdapterEventListener>();

    public DynamicAdapterImpl(Structure p) {

        timer = new Timer(10, this);
        timer.setRepeats(true);
        parent = p;
    }

    public void play(int time) {//zacina hrat tam kde to skoncilo
        interpolStartTime = System.currentTimeMillis();
        setTime(time);
        timeForOneFrame = (float) overallTime / (float) parent.getSnapshotCount();
        calculateSuccessiveFrame();
        timer.start();
    }

    public void stop() {
        timer.stop();
        currentFrame = 0;
        nextFrame = 0;
    }

    public void pause() {
        timer.stop();
    }

    public void goToFrame(int frame) {
        currentFrame = frame;
        calculateSuccessiveFrame();
        _fireChangedEvent();
    }

    public void setTime(int time) {
        overallTime = time;
    }

    public int getActualFrame() {
        return currentFrame;
    }

    public int getSuccessiveFrame() {
        return nextFrame;
    }

    private void calculateSuccessiveFrame() {
        nextFrame = currentFrame + 1;
        if (nextFrame >= parent.getSnapshotCount()) {
            nextFrame = 0;
        }
    }

    public int getTime() {
        return overallTime;
    }

    public void actionPerformed(ActionEvent e) {
        interpolationCoef = (float) (System.currentTimeMillis() - interpolStartTime) / timeForOneFrame;
        interpolationCoef *= speed;

        if (interpolationCoef > 1) {
            interpolationCoef = interpolationCoef - (long) interpolationCoef;//fractional part 1.002->0.002
            interpolStartTime = System.currentTimeMillis();

            //prepneme frame
            currentFrame++;
            if (currentFrame >= parent.getSnapshotCount()) {
                currentFrame = 0;
            }
            calculateSuccessiveFrame();
        }
        _fireChangedEvent();
    }

    private void _fireChangedEvent() {
        Iterator<DynamicAdapterEventListener> listeners = _listeners.iterator();
        while (listeners.hasNext()) {
            listeners.next().stateChanged(this);
        }
    }

    public boolean isRunning() {
        return timer.isRunning();
    }

    public void setSpeedMultiplier(float speed) {
        this.speed = speed;
    }

    public float getCoef() {
        return interpolationCoef;
    }

    public void addListener(DynamicAdapterEventListener lst) {
        _listeners.add(lst);
    }

    public void removeListener(DynamicAdapterEventListener lst) {
        _listeners.remove(lst);
    }

    public float getSpeedMultiplier() {
        return speed;
    }
}
