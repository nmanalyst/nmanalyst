package cz.caver.renderer.strategy;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureEvent;
import com.jogamp.opengl.GL2;
import javax.vecmath.Vector4f;
import static org.testng.Assert.*;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 *
 * @author xbyska
 */
public class PoreAxisStrategyNGTest {
    
    public PoreAxisStrategyNGTest() {
    }

    @BeforeClass
    public static void setUpClass() throws Exception {
    }

    @AfterClass
    public static void tearDownClass() throws Exception {
    }

    @BeforeMethod
    public void setUpMethod() throws Exception {
    }

    @AfterMethod
    public void tearDownMethod() throws Exception {
    }

    /**
     * Test of generateGeomBuffers method, of class PoreAxisStrategy.
     */
    @Test
    public void testGenerateGeomBuffers() {
        System.out.println("generateGeomBuffers");
        GL2 gl = null;
        PoreAxisStrategy instance = null;
        instance.generateGeomBuffers(gl);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of generateShaders method, of class PoreAxisStrategy.
     */
    @Test
    public void testGenerateShaders() {
        System.out.println("generateShaders");
        GL2 gl = null;
        PoreAxisStrategy instance = null;
        instance.generateShaders(gl);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of clear method, of class PoreAxisStrategy.
     */
    @Test
    public void testClear() {
        System.out.println("clear");
        Structure structure = null;
        PoreAxisStrategy instance = null;
        instance.clear(structure);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of addPoint method, of class PoreAxisStrategy.
     */
    @Test
    public void testAddPoint() {
        System.out.println("addPoint");
        Structure structure = null;
        Vector4f point = null;
        Color color = null;
        PoreAxisStrategy instance = null;
        instance.addPoint(structure, point, color);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of render method, of class PoreAxisStrategy.
     */
    @Test
    public void testRender() {
        System.out.println("render");
        GL2 gl = null;
        PoreAxisStrategy instance = null;
        instance.render(gl);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of structureAdded method, of class PoreAxisStrategy.
     */
    @Test
    public void testStructureAdded() {
        System.out.println("structureAdded");
        StructureEvent e = null;
        PoreAxisStrategy instance = null;
        instance.structureAdded(e);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of structureRemoved method, of class PoreAxisStrategy.
     */
    @Test
    public void testStructureRemoved() {
        System.out.println("structureRemoved");
        StructureEvent e = null;
        PoreAxisStrategy instance = null;
        instance.structureRemoved(e);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }

    /**
     * Test of structureChanged method, of class PoreAxisStrategy.
     */
    @Test
    public void testStructureChanged() {
        System.out.println("structureChanged");
        StructureEvent e = null;
        PoreAxisStrategy instance = null;
        instance.structureChanged(e);
        // TODO review the generated test code and remove the default call to fail.
        fail("The test case is a prototype.");
    }
    
}
