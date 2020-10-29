/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer;

import cz.caver.raytracer.manager.LightManager;
import cz.caver.raytracer.manager.SceneManager;
import cz.caver.raytracer.primitive.Primitive;
import cz.caver.raytracer.utils.Vector3D;
import java.awt.Color;

/**
 *
 * @author ferco
 */
public class RayCaster {

    public final static SceneManager scene = new SceneManager();
    public final static LightManager lights = new LightManager();
    private int width = RayTracer.settings.getWidth();                          //width of the screen
    private int height = RayTracer.settings.getHeight();                        //height of the screen
    private int[][] pixels = new int[width][height];                            //stores color values of pixels fo screen obtained by raytracing the image
    private Vector3D eyePosition = RayTracer.settings.getCameraPosition();
    // private SceneManager scene = RayTracer.scene;
    private double distance;        //vzdalenost pozorovatele od obrazovky 
    private int fov = RayTracer.settings.getFov();

    public RayCaster() {
        this.distance = (this.height / 2) / Math.tan(Math.PI - 0.00872664625997164788461845384244 * fov);
        this.distance = -this.distance;
        System.out.println("distance: " + distance);
        this.setSquares();
    }

    public String castPrimaryRays() {

        int i = 0;
        int j = 0;

        for (i = 0; i < this.width; i++) {
            for (j = 0; j < this.height; j++) {
                // pixels[i][this.height-1-j] = this.castRay(eyePosition, new Vector3D(i - width/2- 0.5, j - height/2- 0.5, eyePosition.getZ() + distance),1);
                pixels[i][this.height - 1 - j] = this.castAARay(i, j, 1);
            }
        }

        return ("Bylo vystreleno " + i + "x" + j + " paprsku");
    }

    public int castAARay(int x, int y, int reflectionDepth) {

        //uroven antialiasingu pocet paprsku prchayejici pixelem je tedy AA^2
        int AA = RayTracer.settings.getAa();

        //pole smeru paprsku
        Vector3D[] direction = new Vector3D[AA * AA + 1];

        //naplneni pole smeru paprsku. Vsechny smery prochayeji jednim pixelem
        for (float i = 0; i < AA; i++) {
            for (float j = 0; j < AA; j++) {
                direction[(int) (i * AA + j)] = new Vector3D((x - this.width / 2) - 0.5 + j / AA, (y - this.height / 2) - 0.5 + i / AA, ((distance * RayTracer.settings.getCameraDirection()) + eyePosition.getZ())); //(distance + Math.abs(eyePosition.getZ())) * RayTracer.settings.getCameraDirection()
                //  direction[(int)(i*AA+j)].normalize();                
            }
        }

        //vytvoreni pomocnych poli pro vypocet prispevku jednotlivych paprsku
        Color color;
        float[] array = new float[4];
        float[] colorFloat = new float[3];
        colorFloat[0] = 0;
        colorFloat[1] = 0;
        colorFloat[2] = 0;

        //sestroj paprsky skry pixel
        for (int i = 0; i < AA * AA; i++) {

            //this.eyePosition.setZ(distance);  
            //  System.out.println(direction[i]);
            color = new Color(castRay(new Vector3D(direction[i].getX(), direction[i].getY(), eyePosition.getZ()), direction[i], reflectionDepth));
            color.getColorComponents(array);

            //vypocitej pomerny barevny prizpevek paprsku
            for (int j = 0; j < 3; j++) {
                array[j] /= (AA * AA);
            }
            for (int k = 0; k < 3; k++) {
                colorFloat[k] += array[k];
            }
        }

        //vrat barvu pixelu
        return new Color(Math.min(255, colorFloat[0]), Math.min(255, colorFloat[1]), Math.min(255, colorFloat[2])).getRGB();


    }

    public int castRay(Vector3D origin, Vector3D direction, int recursionDepth) {
        //je potreba odecist vektor direction od origin abychom dostali skutecny
        //smer paprsku, ktery je pote potreba normalizovat
        Vector3D dir2 = direction.minusVector(origin);
        dir2.normalize();
        // int intensity = 0;

        Ray ray = new Ray(origin, dir2);

        //vytvor novy pomocny bod pruniku
        Intersection intersection;

        //pro kazdy objekt ve scene zjisti jestli jej paprsek protina
        for (Primitive p : scene.getPrimitives()) {


            intersection = p.findIntersection(ray);

            if (intersection != null) {
                //pokud paprsek objekt protina, zjisti jestli je to nejblizsi
                //prusecik, pokud ano, uloz ho do paprsku
                //intensity++;
                ray.setIntersection(intersection.closerIntersection(ray.getIntersection()));
            }
        }

        //pokud takovy bod existuje pokracuj ve vypoctu barvy, v opacnem pripade
        //vrat predeslou bravu paprsku
        if (ray.getIntersection() != null) {
            intersection = ray.getIntersection();
            intersection.setPoint(ray.getOrigin().plusVector(ray.getDirection().multiplyBy(intersection.getDistance())));

            Primitive p = intersection.getPrimitive();
            //System.out.println(p.toString());
            Vector3D normal;


            normal = p.calculateNormal(intersection.getPoint());


            intersection.setNormal(normal);

            //ziskej objekt se kterym ma paprsek prusecik

            //nastav barvu paprsku podle barvy objektu
            double shadow = lights.calculateShadow(intersection);
            //shadow = 1;
            // int color = (int) Math.round((float) p.getMaterial().getColor()*shadow);
            // ray.setColor(color); 
            // shadow=1;
            ray.setColor(lights.calculatePhong(ray, shadow).getRGB());

            recursionDepth--;
            if (recursionDepth > 0) {
                ray.setColor(this.calculateReflection(ray, recursionDepth).getRGB());
            }
        }


        // return intensity*100;
        return ray.getColor();
    }

    public Color calculateReflection(Ray ray, int recursionDepth) {
        //vypocitej smer odrazu pomoci normaly
        // Vector3D revDir = ray.getDirection().multiplyBy(-1);
        Vector3D reflectVector = ray.getDirection().reflectVector(ray.getIntersection().getNormal());
        reflectVector.normalize();

        //vrhni novy paprsek s pocatkem v pode pruniku a smerem odrazu,
        //zapamatuj si barvu kterou ziska
        Color newColor = new Color(castRay(ray.getIntersection().getPoint().plusVector(reflectVector.multiplyBy(0.1)), reflectVector, recursionDepth - 1));
        Color oldColor = new Color(ray.getColor());
        //pricti barvu odrazeneho paprsku k barve pruseciku,
        //pocita se az na ceste "zpet"
        double index = 1;

        int r = Math.min(255, (int) (newColor.getRed() * index));
        int g = Math.min(255, (int) (newColor.getGreen() * index));
        int b = Math.min(255, (int) (newColor.getBlue() * index));

//        int r = Math.min(255, (int) (oldColor.getRed()+ newColor.getRed() * index));
//        int g = Math.min(255, (int) (oldColor.getGreen()+ newColor.getGreen() * index));
//        int b = Math.min(255, (int) (oldColor.getBlue()+ newColor.getBlue() * index));  
        //nastav upravenou barvu jako barvu paprsku
        return new Color(r, g, b);
    }

    /**
     * Method that set the color of all pixels to one value
     *
     */
    private void clearPixels() {

        for (int i = 0; i < this.width; i++) {
            for (int j = 0; j < this.height; j++) {
                pixels[i][j] = Color.BLUE.getRGB();
            }
        }
    }

    private void setSquares() {

        for (int i = 0; i < this.width; i++) {
            for (int j = 0; j < this.height; j++) {

                if (i < this.width / 2) {
                    if (j < this.height / 2) {
                        pixels[i][j] = Color.BLUE.getRGB();
                    } else {
                        pixels[i][j] = Color.RED.getRGB();
                    }
                } else if (j < this.height / 2) {
                    pixels[i][j] = Color.GREEN.getRGB();
                } else {
                    pixels[i][j] = Color.YELLOW.getRGB();
                }
            }
        }
    }

    /**
     * Returns the pixels
     *
     */
    public int[][] getPixels() {
        return pixels;
    }
}
