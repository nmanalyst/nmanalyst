package cz.caver.nma;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import java.lang.reflect.Field;

/**
 * A render manager with nothing to draw, for tests that fire a controller event.
 * <p>
 * Since SuiteBootstrapTest no test boots the NetBeans module system, so the lookup of RenderManager in
 * the NMAController constructor answers null. Every activeNMACombinationsChanged event ends in
 * NMAController.changedRenderManager, which asks the render manager; with none the event throws a
 * NullPointerException after its listeners, which ends the setter that fired it before its remaining
 * statements (removeActiveCombination fires before it refreshes the header marks), a state no
 * application run leaves. A test that fires an event gives its controller this stand-in instead.
 * <p>
 * The real constructor needs the OpenGL display, so the stand-in is allocated without it; only the
 * question changedRenderManager asks is answered (no structure has any rendering type), so it
 * deactivates nothing.
 */
public final class NoRenderManager extends RenderManager {

    @Override
    public boolean isStructureRenderingTypePresent(RenderingType type) {
        return false;
    }

    /**
     * Puts a stand-in into the controller's render manager field.
     *
     * @param controller the controller of the test (a subclass is fine)
     */
    public static void installOn(NMAController controller) throws ReflectiveOperationException {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object standIn = ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(NoRenderManager.class);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        renderManager.set(controller, standIn);
    }
}
