package com.caversoft.loader.command;

import com.caversoft.console.Console;
import com.caversoft.console.command.Command;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import java.io.File;
import java.net.URISyntaxException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import junit.framework.Test;
import org.netbeans.junit.NbModuleSuite;
import org.netbeans.junit.NbTestCase;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.Utilities;
import org.openide.windows.WindowManager;

/**
 * Load command test.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LoadCommandTest extends NbTestCase {
    
    public LoadCommandTest(String name) {
        super(name);
    }
    
    public static Test suite() {
        return NbModuleSuite.create(LoadCommandTest.class, ".*", ".*");
    }
    
    public void testLoadStructure() throws InterruptedException, URISyntaxException {
        // setup load command
        File file = Utilities.toFile(
                getClass().getResource("/com/caversoft/loader/testdata/1cqw.pdb").toURI());
        
        LoadCommand cmd = newCommand(LoadCommand::new, "\"" + file.getPath() + "\"");
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        int sIdx = sc.getStructureCount();
        
        try {
            executeAndWait(cmd);
        } catch (ExecutionException ex) {
            Exceptions.printStackTrace(ex);
            fail("Command execution failed " + ex);
        }
        
        // check structure added
        
        Structure s = sc.getStructures().get(sIdx);
        
        assertNotNull(s);
        assertEquals(s.getName(), "1cqw");
        assertEquals(s.getAtomCount(), 2754);
    }
    
    public void testLoadTwoStructures() throws InterruptedException, URISyntaxException {
        // setup load command
        File file1 = Utilities.toFile(
                getClass().getResource("/com/caversoft/loader/testdata/1cqw.pdb").toURI());
        File file2 = Utilities.toFile(
                getClass().getResource("/com/caversoft/loader/testdata/1cqz.pdb").toURI());
        
        LoadCommand cmd = newCommand(
                LoadCommand::new,
                String.format("\"%s\" \"%s\"", file1.getPath(), file2.getPath()));
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        int before = sc.getStructureCount();
        
        try {
            executeAndWait(cmd);
        } catch (ExecutionException ex) {
            Exceptions.printStackTrace(ex);
            fail("Command execution failed " + ex);
        }
        
        // check structures added
        assertEquals(sc.getStructureCount(), before + 2);
    }
    
    public void testLoadDynamics() throws InterruptedException, URISyntaxException {
        // setup load command
        File topology = Utilities.toFile(
                getClass().getResource("/com/caversoft/loader/testdata/4efk_nowat.psf").toURI());
        File trajectory = Utilities.toFile(
                getClass().getResource("/com/caversoft/loader/testdata/4efk_nowat.dcd").toURI());
        
        LoadCommand cmd = newCommand(
                LoadCommand::new,
                String.format("-charmm \"%s\" \"%s\"", topology.getPath(), trajectory.getPath()));
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        int sIdx = sc.getStructureCount();
        
        try {
            executeAndWait(cmd);
        } catch (ExecutionException ex) {
            Exceptions.printStackTrace(ex);
            fail("Command execution failed " + ex);
        }
        
        // check structure added
        Structure s = sc.getStructures().get(sIdx);
        
        assertNotNull(s);
        assertEquals("4efk_nowat", s.getName());
        assertEquals(s.getAtomCount(), 4204);
        assertEquals(s.getSnapshotCount(), 25);
    }
    
    private static <T extends Command> T newCommand(Supplier<T> factory, String parameters) {
        T cmd = factory.get();
        cmd.setParameters(parameters);
        cmd.clearError();
        cmd.clearOutput();
        return cmd;
    }
    
    private void executeAndWait(Command cmd) throws InterruptedException, ExecutionException {
        // register finished callback
        CompletableFuture<String> finished = new CompletableFuture<>();
        Console c = Lookup.getDefault().lookup(Console.class);
        // TODO replace notifyScriptRun
        c.notifyScriptRun(cmd, new ConsoleComponentCallbackAdapter(finished::complete));
        
        WindowManager wm = WindowManager.getDefault();
        Command.Status s = CompletableFuture
                .supplyAsync(() -> cmd.run(), wm::invokeWhenUIReady)
                .get();

        if (!cmd.getError().isEmpty()) {
            fail("Command to failed: " + cmd.getError());
        }

        // check async execution
        assertEquals(Command.Status.RUNNING, s);

        // wait finished
        finished.get();
    }
    
}
