/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.tunnelgraph.jfreechart;

/**
 *
 * @author Mephysto
 */
public interface DynamicAdapter {

    void play(int time);

    void stop();

    void pause();

    void setTime(int time);

    int getTime();

    boolean isRunning();

    void setSpeedMultiplier(float speed);

    float getSpeedMultiplier();

    void goToFrame(int frame);

    int getActualFrame();

    int getSuccessiveFrame();

    float getCoef();

    void addListener(DynamicAdapterEventListener lst);

    void removeListener(DynamicAdapterEventListener lst);
}
