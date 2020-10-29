/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

import cz.caver.raytracer.RayTracer;
import java.awt.Image;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;

/**
 *
 * @author ferco
 * Class for initializing of frame, window and picture that will be used to draw and display the scene
 */
public class FrameManager {
    
    //variables
    JFrame frame = new JFrame("Raytraced picture");
    JLabel imageLabel = new JLabel();

    public FrameManager() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(RayTracer.settings.getWidth(), RayTracer.settings.getHeight()); 
        frame.add(imageLabel);
    }
    
    public void AddImage(Image image){
        this.imageLabel.setIcon(new ImageIcon(image, "raytraced image"));        
        frame.repaint();
    }

    public JFrame getFrame() {
        return frame;
    }

    public JLabel getImageLabel() {
        return imageLabel;
    }
    
    
    
    public void ShowFrame(){
        frame.setVisible(true);
    }
    
    
    
}
