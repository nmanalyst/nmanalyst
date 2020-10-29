/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

import cz.caver.raytracer.Intersection;
import cz.caver.raytracer.Ray;
import cz.caver.raytracer.RayCaster;
import cz.caver.raytracer.RayTracer;
import cz.caver.raytracer.primitive.Light;
import cz.caver.raytracer.primitive.Primitive;
import cz.caver.raytracer.utils.Vector3D;
import java.awt.Color;
import java.util.ArrayList;

/**
 *
 * @author ferco
 */
public class LightManager {
    
    //kolekce svetel ve scene
    private ArrayList<Light> lights = new ArrayList<Light>();
   // private Light light;

    public LightManager() {
        
        lights.add(new Light(new Vector3D(300, 300, 500), Color.WHITE.getRGB()));
        lights.add(new Light(new Vector3D(-300, 300, 500), Color.WHITE.getRGB()));
        
    }
    
    
    public Color calculatePhong(Ray ray, double shadow){

        Vector3D materialAmbient = ray.getIntersection().getPrimitive().getMaterial().getAmbient();
        Vector3D materialDiffuse = ray.getIntersection().getPrimitive().getMaterial().getAmbient();
        Vector3D materialSpecular = ray.getIntersection().getPrimitive().getMaterial().getSpecular();
        
        Vector3D lightColor = new Vector3D(1, 1, 1);
        
        Color finalColor = new Color(0);
        
        for (Light light:this.lights){
            
        Vector3D vectorToLight = light.getPosition().minusVector(ray.getIntersection().getPoint());
        vectorToLight.normalize();
        Vector3D reflectLightVector = vectorToLight.reflectVector(ray.getIntersection().getNormal());
        //Vector3D reflectLightVector = vectorToLight.minusVector(normal.multiplyBy(2*vectorToLight.dot(normal)));

        reflectLightVector.normalize();

        Vector3D ambient = new Vector3D(0, 0, 0);
        
            ambient.setX(materialAmbient.getX()*lightColor.getX()*0.1);
            ambient.setY(materialAmbient.getY()*lightColor.getY()*0.1);
            ambient.setZ(materialAmbient.getZ()*lightColor.getZ()*0.1);
        

        Vector3D diffuse = new Vector3D(0, 0, 0);
       
            double diffCoef = vectorToLight.dot(ray.getIntersection().getNormal());
                        if (diffCoef < 0){
                diffCoef = 0;
            }
            diffuse.setX(materialDiffuse.getX()*lightColor.getX() * diffCoef);
            diffuse.setY(materialDiffuse.getY()*lightColor.getY() * diffCoef);
            diffuse.setZ(materialDiffuse.getZ()*lightColor.getZ() * diffCoef);
        

        Vector3D specular = new Vector3D(0,0,0);
       
            double specDot = reflectLightVector.dot(ray.getDirection());
            if (specDot < 0){
                specDot = 0;
            }
            double specCoef = Math.pow(specDot, 50);

            specular.setX(materialSpecular.getX()*lightColor.getX() * specCoef);
            specular.setY(materialSpecular.getY()*lightColor.getY() * specCoef);
            specular.setZ(materialSpecular.getZ()*lightColor.getZ() * specCoef);

        

       // System.out.println(shadow);    
        Vector3D color1 = (diffuse.plusVector(specular)).multiplyBy(shadow);
        Vector3D color = ambient.plusVector(color1);

        
        //color = diffuse;
        int r = Math.min(255,(int) ((finalColor.getRed() + color.getX())/2));
        int g = Math.min(255,(int) ((finalColor.getGreen() +color.getY())/2));
        int b = Math.min(255,(int) ((finalColor.getBlue() +color.getZ())/2));

       
        finalColor = new Color(r,g,b);
        }
        return finalColor;
            
        
    }
    
    
    public double calculateShadow(Intersection intersection){

        double shadow = 1;
        
        for(Light light: this.lights){
        Vector3D vectorToLight = light.getPosition().minusVector(intersection.getPoint());
       // Vector3D vectorToLight = intersection.getPoint().minusVector(light.getPosition());
        vectorToLight.normalize();
        
        // vytvor stinovy paprsek
      //  Ray shadowRay = new Ray(intersection.getPoint().plusVector(vectorToLight.multiplyBy(0.00002)), vectorToLight);
        Ray shadowRay = new Ray(intersection.getPoint(), vectorToLight);
        
        //vytvor stinovy prusecik
        Intersection shadowIntersection;
        //zjisti zda stinovy paprsek prochazi nekterym telesem
        for (Primitive sp : RayCaster.scene.getPrimitives()){
            
            if(!sp.equals(intersection.getPrimitive())){
            
            shadowIntersection = sp.findIntersection(shadowRay);
            //v pripade, ze prusecik existuje a nejedna se o stejny objekt ze 
            //ktereho stinovy paprsek sestrojujeme, nastav hodnotu stinu na 
            //hodnotu nastavenou v CAVER Analystu
            
//            System.out.println(shadowIntersection != null);
//            System.out.println(!intersection.getPrimitive().equals(sp));
//            System.out.println(shadowIntersection != null && !intersection.getPrimitive().equals(sp));
//            System.out.println();
           // System.out.println(sp.toString());
           // System.out.println();
            if (shadowIntersection != null){
               // System.out.println(intersection.getPrimitive().toString());
               // System.out.println(sp.toString());
               // System.out.println();
               // System.out.println(!intersection.getPrimitive().equals(sp));
               // if( !intersection.getPrimitive().equals(shadowIntersection.getPrimitive())) {
               // System.out.println("shadooooooow");
               // shadow = shadow * raytracer.RayTracer.settings.getShadow();
                shadow = RayTracer.settings.getShadow();
        //}
            }
        }
        }
        }
        //pokud prusecik neexistuje vrat hodnotu 1
        
        
        return shadow;
    }
    /**
     *Prida svetlo do kolekce
     *@param light pridavane svetlo
     */
    public void addLight(Light light){

        lights.add(light);
    }

    /**
     *Odebere svetlo z kolekce
     *@param light odebirane svetlo
     */
    public void deleteLight(Light light){

        lights.remove(light);
    }
    
    public ArrayList<Light> getLights() {
        return lights;
    }

    public void setLights(ArrayList<Light> lights) {
        this.lights = lights;
    }
    
    
    
}
