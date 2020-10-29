/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */

package com.caversoft.caverapi.caver2.importexport;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author petr
 */
public class ChannelIO {

    /**
     * 
     * @param filename
     * @return 
     */
    public static List<Vector4f> loadTxt(String filename)
    {
        FileReader fr = null;
        List<Vector4f> spheres = new ArrayList<Vector4f>();
        try {
            
            fr = new FileReader(filename);
            BufferedReader input = new BufferedReader(fr);
            String line;
            while ((line = input.readLine()) != null) {
                if (line.length() > 10) {
                    //System.out.println("trying: " + line);
                    String[] values = line.trim().split("\\s+");
                    float x = Float.valueOf(values[0]).floatValue();
                    float y = Float.valueOf(values[1]).floatValue();
                    float z = Float.valueOf(values[2]).floatValue();
                    float r = 1.0f;
                    if (values.length > 3) {
                        r = Float.valueOf(values[3]).floatValue();
                    }
                    Vector4f v = new Vector4f(x, y, z, r);
                    spheres.add(v);
                }
            }
            fr.close();
        } catch (IOException ex) {
            Logger.getLogger(ChannelIO.class.getName()).log(Level.SEVERE, null, ex);
        } finally {
            try {
                fr.close();
            } catch (IOException ex) {
                Logger.getLogger(ChannelIO.class.getName()).log(Level.SEVERE, null, ex);
            }
        }

        return spheres;

    }
    
    /**
     * 
     * @param filename
     * @return 
     */
    public static List<Vector3f> loadTxtCentrelineOnly(String filename)
    {
        FileReader fr = null;
        List<Vector3f> spheres = new ArrayList<Vector3f>();
        try {

            fr = new FileReader(filename);
            BufferedReader input = new BufferedReader(fr);
            String line;
            while ((line = input.readLine()) != null) {
                if (line.length() > 10) {
                    //System.out.println("trying: " + line);
                    String[] values = line.trim().split("\\s+");
                    float x = Float.valueOf(values[0]).floatValue();
                    float y = Float.valueOf(values[1]).floatValue();
                    float z = Float.valueOf(values[2]).floatValue();
                    Vector3f v = new Vector3f(x, y, z);
                    spheres.add(v);
                }
            }
            fr.close();
        } catch (IOException ex) {
            Logger.getLogger(ChannelIO.class.getName()).log(Level.SEVERE, null, ex);
        } finally {
            try {
                fr.close();
            } catch (IOException ex) {
                Logger.getLogger(ChannelIO.class.getName()).log(Level.SEVERE, null, ex);
            }
        }

        return spheres;

    }
}
