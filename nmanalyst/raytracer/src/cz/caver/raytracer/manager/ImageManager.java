/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

import cz.caver.raytracer.RayTracer;
import java.awt.Color;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 *
 * @author ferco
 * Class that crate and set up an image used to store raytraced image
 */
public class ImageManager {
    
    //variables
    private static BufferedImage screen = new BufferedImage(RayTracer.settings.getWidth(), RayTracer.settings.getHeight(), BufferedImage.TYPE_INT_RGB);   
    

    public ImageManager() {
        
       // class, which extends the Image class to allow the application to 
       // operate directly with image data (for example, retrieving or setting 
       // up the pixel color). Applications can directly construct 
       // instances of this class.
       // screen = new BufferedImage(RayTracer.settings.getWidth(), RayTracer.settings.getHeight(), BufferedImage.TYPE_INT_RGB);
        //this.clearImage();       
    }

    public static BufferedImage getScreen() {
        return screen;
    }   
    
    public String createImage(int[][] pixels){
    
        for (int i = 0; i < pixels.length; i++){
            for (int j = 0; j < pixels[0].length; j++) {
                    screen.setRGB(i, j, pixels[i][j]);                    
            }
      }
        return "Image was created";
    }
    public String showImage(){
        FrameManager fManager = new FrameManager();      
        fManager.AddImage(screen);       
        fManager.ShowFrame();
        
        return "Image was shown";
    };
    
    public String saveImage(String fileName){
    try {
            //new File(name);
            ImageIO.write(screen, "png", new File(fileName));
        } catch (IOException ex) {
            System.out.print(ex);
        }
        
        return "image was saved";
    }
    
    public void clearImage(){

      for (int i = 0; i < screen.getWidth(); i++){
            for (int j = 0; j < screen.getHeight(); j++) {
                    screen.setRGB(i, j, Color.RED.getRGB());                    
            }
        }
  }
    
    
}
