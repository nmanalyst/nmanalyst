package com.caversoft.loader.command;

//import com.caversoft.structure.Structure;
//import com.caversoft.structure.controller.StructureController;
//import java.net.URL;
//import org.openide.util.Lookup;
//import static org.testng.Assert.*;
//import org.testng.annotations.BeforeTest;
//import org.testng.annotations.DataProvider;
//import org.testng.annotations.Test;

/**
 * TODO TestNG might be better choice than JUnit, fix NPE in Places.getUserDirectory()
 * 
 * @author xbyska
 */
public class LoadCommandNGTest {

//    private StructureController structureController;
//    
//    @BeforeTest
//    public void setUp() {
//        structureController = Lookup.getDefault().lookup(StructureController.class);
//    }
//
//    /**
//     * Test of run() method of class LoadCommand - using format data.
//     */
//    @Test
//    public void testRun() {
//        System.out.println("Tesing run() method of LoadCommand with invalid data");
//        // create new command instance
//        LoadCommand command = new LoadCommand();
//
//        // set parameters (invalid format)
//        command.setParameters("");
//        // run command
//        command.run();
//        //assertEquals(command.getError(), command.ERR_NOT_FOUND + command.ERR_INVALID_PATH_FORMAT);
//    }
//
//    /**
//     * Test of run() method of class LoadCommand - using format data.
//     */
//    @Test(dataProvider = "testInput")
//    public void testRun(String input, String name, int atomCount) {
//        System.out.println("Tesing run() method of LoadCommand with correct data.");
//
//        // create new command instance
//        LoadCommand command = new LoadCommand();
//        // set parameters (correct format)
//        command.setParameters(input);
//
//        int structureNumber = structureController.getStructures().size();
//
//        // run command that should 
//        try {
//            command.run();
//        } catch (Exception msg) {
//            fail("Exception thrown! " + msg);
//        }
//
//        // test number of loaded structures
//        assertEquals(structureController.getStructures().size(), structureNumber + 1);
//
//        // test the loaded structure
//        Structure structure = structureController.getStructures().get(structureNumber);
//        assertEquals(structure.getAtomCount(), atomCount);
//        assertEquals(structure.getName(), name);
//    }
//
//    @DataProvider(name = "testInput")
//    public Object[][] createTestInput() {
//        URL location = LoadCommandNGTest.class.getResource("/com/caversoft/loader/testdata/");
//        String path = location.getPath().replaceAll("%20", " ").replaceFirst("/", "");
//        return new Object[][]{
//            {"\"" + path + "1cqw.pdb\"", "1cqw", 2754},
//            {"\"" + path + "1cqz.pdb\"", "1cqz", 8218}
//        };
//    }
}