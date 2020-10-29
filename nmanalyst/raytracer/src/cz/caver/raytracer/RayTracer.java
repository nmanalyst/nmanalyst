/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer;

import cz.caver.raytracer.manager.ImageManager;
import cz.caver.raytracer.manager.Performance;
import cz.caver.raytracer.manager.SettingManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import org.openide.util.Lookup;

/**
 *
 * @author ferco
 */
public class RayTracer {   
       
public final static SettingManager settings = new SettingManager();
//    /**
//     * @param args the command line arguments
//     */
//    public static void main(String[] args) {
//        //start performance metter
//        Performance performance = new Performance(); 
//        performance.measureTime("Start");  
//        
//        ImageManager iManager = new ImageManager();
//        RayCaster rayCaster = new RayCaster();
//        performance.measureTime("Creating managers");  
//        
//        System.out.println(rayCaster.castPrimaryRays());
//        performance.measureTime("Cast rays"); 
//        System.out.println(iManager.createImage(rayCaster.getPixels()));
//        performance.measureTime("Draw pixels");  
//        
//        System.out.println(iManager.showImage());
//        
//        System.out.println(iManager.saveImage(System.currentTimeMillis() + ".png"));
//        
//        
//        performance.measureTime("Final time");      
//        
//        
//    }
    
    public static void run(){
        //start performance metter
        Performance performance = new Performance(); 
        performance.measureTime("Start");  
        
         DisplayManager dm;
        dm = Lookup.getDefault().lookup(DisplayManager.class);
        
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        System.out.println("Camera: " + camera.getPos().toString());
        
        settings.getCameraPosition().setX(camera.getPos().getX());
        settings.getCameraPosition().setY(camera.getPos().getY());
        settings.getCameraPosition().setZ(camera.getPos().getZ());
        
        ImageManager iManager = new ImageManager();
        RayCaster rayCaster = new RayCaster();
        performance.measureTime("Creating managers");  
        
        System.out.println(rayCaster.castPrimaryRays());
        performance.measureTime("Cast rays"); 
        System.out.println(iManager.createImage(rayCaster.getPixels()));
        performance.measureTime("Draw pixels");  
        
       // iManager.showImage();
       // System.out.println(iManager.showImage());
        
        //System.out.println(iManager.saveImage(System.currentTimeMillis() + ".png"));
        
        
       // performance.measureTime("Final time"); 
    }
}
