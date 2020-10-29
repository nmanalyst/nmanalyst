/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

/**
 *
 * @author ferco
 * 
 * Class for observing the performance of the ray tracer
 * Measures partial time of ray tracer's steps
 */
public class Performance {
    
    //Variables
    private Long startTime;
    private Long lastTime;

    
    //Constructor set up a start time to the value of creating of the performance object
    public Performance() {
        startTime = System.currentTimeMillis();
        lastTime = startTime;
    }

    //Return start time
    public Long getStartTime() {
        System.out.println(startTime);
        return startTime;
    }
    
    public Long measureTime(String message){
        
        Long time = System.currentTimeMillis();
        System.out.println("Time from start: " + (time - startTime) + ". Time from last measure: " + (time - lastTime) + " --" + message);
        lastTime = time;
        return time;
    }
    
    
    //@return time from the creation of performance object till now in miliseconds
    public Long getTimeFromStart(){    
        Long time = System.currentTimeMillis()-startTime;
        System.out.println(time);
        return time;
    }
    
    
    
    
}
