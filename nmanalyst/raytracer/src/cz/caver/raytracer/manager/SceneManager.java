/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

import cz.caver.raytracer.primitive.Cylinder;
import cz.caver.raytracer.primitive.Light;
import cz.caver.raytracer.primitive.Material;
import cz.caver.raytracer.primitive.Primitive;
import cz.caver.raytracer.primitive.Sphere;
import cz.caver.raytracer.primitive.Triangle;
import cz.caver.raytracer.utils.Vector3D;
import java.awt.Color;
import java.util.ArrayList;

/**
 *
 * @author ferco
 * Class representing scene, used for storing all objects that need to be raitraced
 */
public class SceneManager {
    
    
    //deklarace promennych
    //svetla a primitiva jsou oddeleny pro rychlejsi vyhledavani..problem..co,kdyz paprsek trefi svetlo
    private ArrayList<Primitive> primitives = new ArrayList<Primitive>();
    private ArrayList<Light> lights = new ArrayList<Light>();

    public SceneManager() {
        this.createScene();
    }

    public void ResetScene(){
        this.primitives = new ArrayList<Primitive>();
        this.lights = new ArrayList<Light>();
    }

    
    /**
     *Prida primitive do kolekce
     *@param primitive pridavany objekt sveta
     */
    public void addPrimitive(Primitive primitive){

        primitives.add(primitive);
    }

    /**
     *Odebere primitive z kolekce
     *@param primitive odebirany objekt sveta
     */
    public void deletePrimitive(Primitive primitive){

        primitives.remove(primitive);
    }

    /**
     *Vrati vsechnz primitiva
     *@return ArrayList<Primitive>
     */
    public ArrayList<Primitive> getPrimitives(){
        return primitives;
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

    /**
     *Vrati vsechny svetla
     *@return ArrayList<Light>
     */
    public ArrayList<Light> getLights() {
        return lights;
    }

    /**
     * Vytvori demo scenu
     */
    private void createScene(){
// pymol, pdb.org, 1CQW, pdb id list
        Vector3D ambient = new Vector3D(1, 1, 1);
        Vector3D diffuse = new Vector3D(1, 1, 1);
        Vector3D specular = new Vector3D(1, 1, 1);

       this.addPrimitive(new Sphere(new Vector3D(   0,  0, 0 ), 2, new Material(Color.green.getRGB(), ambient, diffuse, specular)));
       // this.addPrimitive(new Sphere(new Vector3D(  1500,   0, -100000 ), 1, new Material(Color.red.getRGB(), ambient, diffuse, specular)));
       // this.addPrimitive(new Sphere(new Vector3D( -1500,   0, -100000), 1, new Material(Color.blue.getRGB(), ambient, diffuse, specular)));
      //  this.addPrimitive(new Sphere(new Vector3D(   0,   0, 0 ), 100, new Material(Color.yellow.getRGB(), ambient, diffuse, specular)));
    //  this.addLight(new Light(new Vector3D( 100, 0, 200), Color.WHITE.getRGB()));
       // this.addPrimitive(new Sphere(new Vector3D( 80,  0, 150 ), 100, new Material(Color.yellow.getRGB(), ambient, diffuse, specular)));
      //  this.addPrimitive(new Sphere(new Vector3D(   0,   80, 0 ), 80, new Material(Color.red.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Sphere(new Vector3D(   0,   -80, 0 ), 80, new Material(Color.red.getRGB(), ambient, diffuse, specular)));
//        
//        this.addPrimitive(new Sphere(new Vector3D(-250,  200, 150 ), 100, new Material(Color.blue.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Sphere(new Vector3D(-250,  0, 150 ), 100, new Material(Color.white.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Sphere(new Vector3D(-250,  -200, 150 ), 100, new Material(Color.orange.getRGB(), ambient, diffuse, specular)));
//        
//       this.addPrimitive(new Cylinder(new Vector3D( 80,  0, 150 ), 80, 160, new Material(Color.yellow.getRGB(), ambient, diffuse, specular))); 
//        
//        this.addPrimitive(new Triangle(new Vector3D(-1500,-200,1500), new Vector3D(1500,-200,1500), new Vector3D(0,-200,-1500),new Material(Color.gray.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Triangle(new Vector3D(-1500,-200,1500), new Vector3D(0,-200,-1500), new Vector3D(0,1500,-1500),new Material(Color.white.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Triangle(new Vector3D(0,-200,-1500), new Vector3D(1500,-200,1500), new Vector3D(0,1500,-1500),new Material(Color.white.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Triangle(new Vector3D(100,-200,200), new Vector3D(150,-200,400), new Vector3D(200,150,150),new Material(Color.yellow.getRGB(), ambient, diffuse, specular)));
//        this.addPrimitive(new Triangle(new Vector3D(150,-200,400), new Vector3D(300,-200,200), new Vector3D(200,150,150),new Material(Color.green.getRGB(), ambient, diffuse, specular)));
    }
    
}
