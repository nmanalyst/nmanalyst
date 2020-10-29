package cz.caver.renderer.controller;

import com.caversoft.log.Log;
import com.jogamp.opengl.awt.GLJPanel;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.controller.InteractionController.Shortcut;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import net.java.sezpoz.Index;
import net.java.sezpoz.IndexItem;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;

/**
 * Manages interaction with the objects in the scene by enabling specific interaction controllers to be installed and
 * uninstalled by their keyboard shortcuts.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = InteractionManager.class)
public class InteractionManager {

    /**
     * Log.
     */
    private Log log = new Log(InteractionManager.class);
    /**
     * Keyboard sub-manager.
     */
    private Keyboard keyboard = new Keyboard();
    /**
     * Mouse sub-manager.
     */
    private Mouse mouse = new Mouse();

    /**
     * Creates an instance of the {@link InteractionManager}, and finds and adds all declared
     * {@link InteractionController}-s. The interaction controllers can be auto-added using the following annotations:
     * <ul>
     * <li>{@link KeyboardController}</li>
     * <li>{@link MouseController}</li>
     * </ul>
     */
    public InteractionManager() {
        // find and add controllers
        findControllers();
    }

    /**
     * Adds a {@link KeyboardInteractionController} to this manager and enables it for installation within the system.
     *
     * @param shortcut   keyboard shortcut
     * @param controller interaction controller
     */
    public void addKeyboardController(Shortcut shortcut, KeyboardInteractionController controller) {
        keyboard.addController(new Shortcut[]{shortcut}, controller);
    }

    /**
     * Adds a {@link KeyboardInteractionController} to this manager and enables it for installation within the system.
     *
     * @param shortcuts  keyboard shortcuts, e.g., multiple alterative shortcuts
     * @param controller interaction controller
     */
    public void addKeyboardController(Shortcut[] shortcuts, KeyboardInteractionController controller) {
        keyboard.addController(shortcuts, controller);
    }

    /**
     * Adds a {@link KeyboardInteractionController} factory to this manager and enables a controller class to be
     * instantiated and installation within the system.
     *
     * @param shortcut keyboard shortcut
     * @param factory  interaction controller factory
     */
    public void addKeyboardController(Shortcut shortcut, Supplier<KeyboardInteractionController> factory) {
        keyboard.addController(new Shortcut[]{shortcut}, factory);
    }

    /**
     * Adds a {@link KeyboardInteractionController} factory to this manager and enables a controller class to be
     * instantiated and installation within the system.
     *
     * @param shortcuts keyboard shortcuts, e.g., multiple alterative shortcuts
     * @param factory   factory
     */
    public void addKeyboardController(Shortcut[] shortcuts, Supplier<KeyboardInteractionController> factory) {
        keyboard.addController(shortcuts, factory);
    }

    /**
     * Removes a {@link KeyboardInteractionController} from the manager.
     *
     * @param shortcuts keyboard shortcuts, e.g., multiple alterative shortcuts
     */
    public void removeKeyboardController(Shortcut[] shortcuts) {
        keyboard.removeController(shortcuts);
    }

    /**
     * Adds a {@link MouseInteractionController} to this manager and enables it for installation within the system.
     *
     * @param shortcuts  keyboard shortcuts, e.g., multiple alterative shortcuts
     * @param controller interaction controller
     */
    public void addMouseController(Shortcut[] shortcuts, MouseInteractionController controller) {
        mouse.addController(shortcuts, controller);
    }

    /**
     * Adds a {@link MouseInteractionController} factory to this manager and enables a controller class to be
     * instantiated and installation within the system.
     *
     * @param shortcut keyboard shortcut
     * @param factory  interaction controller factory
     */
    public void addMouseController(Shortcut shortcut, Supplier<MouseInteractionController> factory) {
        mouse.addController(new Shortcut[]{shortcut}, factory);
    }

    /**
     * Adds a {@link MouseInteractionController} factory to this manager and enables a controller class to be
     * instantiated and installation within the system.
     *
     * @param shortcuts keyboard shortcuts, e.g., multiple alterative shortcuts
     * @param factory   factory
     */
    public void addMouseController(Shortcut[] shortcuts, Supplier<MouseInteractionController> factory) {
        mouse.addController(shortcuts, factory);
    }

    /**
     * Removes a {@link MouseInteractionController} from the manager.
     *
     * @param shortcuts keyboard shortcuts
     */
    public void removeMouseController(Shortcut[] shortcuts) {
        mouse.removeController(shortcuts);
    }

    private void findControllers() {
        // found instances
        Map<String, InteractionController> instances = new HashMap<>();

        // find keyboard controllers
        findControllers(KeyboardController.class, KeyboardInteractionController.class,
                this::shortcuts, this::addKeyboardController, instances);

        // find mouse controllers
        findControllers(MouseController.class, MouseInteractionController.class,
                this::shortcuts, this::addMouseController, instances);
    }

    private <A extends Annotation, C extends InteractionController> void findControllers(
            Class<A> annotationType, Class<C> controllerType,
            Function<A, Shortcut[]> shortcutsFn, BiConsumer<Shortcut[], C> addition,
            Map<String, InteractionController> instances) {

        // use system class loader
        // alternatively, generate registraction method (class) for each module
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);

        // find controllers
        Index<A, C> controllers = Index.load(annotationType, controllerType, cl);

        // add controllers
        for (IndexItem<A, C> c : controllers) {
            try {
                log.debug("Adding interaction controller: " + c.className());
                Shortcut[] shortcuts = shortcutsFn.apply(c.annotation());
                // get controller instance
                C controller
                        = getInstance(instances, controllerType, c.className(), c::instance);
                // add controller
                addition.accept(shortcuts, controller);
            } catch (InstantiationException ex) {
                log.error("Failed to add interaction controller: " + c.className(), ex);
            }
        }
    }

    private Shortcut[] shortcuts(KeyboardController annotation) {
        return Arrays.stream(annotation.value())
                .map(s -> new Shortcut(s.value()))
                .toArray(Shortcut[]::new);
    }

    private Shortcut[] shortcuts(MouseController annotation) {
        return Arrays.stream(annotation.value())
                .map(s -> new Shortcut(s.value()))
                .toArray(Shortcut[]::new);
    }

    private <C extends InteractionController> C getInstance(
            Map<String, InteractionController> instances, Class<C> controllerType,
            String controllerImplType, Factory<C> factory)
            throws InstantiationException {

        InteractionController ic = instances.get(controllerImplType);
        if (ic != null) {
            return controllerType.cast(ic);
        }

        C instance = factory.instance();
        instances.put(controllerImplType, instance);

        return instance;
    }

    @FunctionalInterface
    private static interface Factory<C> {

        C instance() throws InstantiationException;

    }

    private static class Keyboard
            extends AbstractInteractionManager<KeyboardInteractionController> {

        Keyboard() {
            // install interaction manager with key listener
            install(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    handleEvent(KeyboardInteractionController::keyPressed, e);
                }

                @Override
                public void keyReleased(KeyEvent e) {
                    handleEvent(KeyboardInteractionController::keyReleased, e);
                }
            }, false);
        }

    }

    private static class Mouse
            extends AbstractInteractionManager<MouseInteractionController> {

        Mouse() {
            // install interaction manager without key listener
            install(null, true);

            // listen display's mouse events
            GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);

            MouseAdapter dml = new MouseAdapter() { // display mouse listener
                @Override
                public void mouseClicked(MouseEvent e) {
                    handleEvent(MouseInteractionController::mouseClicked, e);
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    handleEvent(MouseInteractionController::mouseDragged, e);
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    handleEvent(MouseInteractionController::mouseMoved, e);
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    handleEvent(MouseInteractionController::mousePressed, e);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    handleEvent(MouseInteractionController::mouseReleased, e);
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    handleEvent(MouseInteractionController::mouseWheelMoved, e);
                }
            };

            panel.addMouseListener(dml);
            panel.addMouseMotionListener(dml);
            panel.addMouseWheelListener(dml);
        }

    }

    private static abstract class AbstractInteractionManager<C extends InteractionController> {

        /**
         * Log.
         */
        Log log = new Log(getClass().getName());
        /**
         * Display manager.
         */
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        /**
         * Top component registry.
         */
        TopComponent.Registry tcr = Lookup.getDefault().lookup(TopComponent.Registry.class);
        /**
         * Scene controllers.
         */
        Map<Set<Integer>, C> controllers = new HashMap<>();
        /**
         * Scene controller factories.
         */
        Map<Set<Integer>, Supplier<C>> factories = new HashMap<>();
        /**
         * Installed scene controller.
         */
        C installed;
        /**
         * Shortcut keys.
         */
        Set<Integer> shortcutKeys = new HashSet<>();
        /**
         * Pressed shortcut keys.
         */
        Set<Integer> pressedKeys = new HashSet<>();

        WindowListener windowActivation = new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent e) {
                // reset pressedKeys, Java does not know what keys are pressed
                log.debug("Clearing pressedKeys on main window activation");
                pressedKeys.clear();
                reinstallController();
            }
        };

        /**
         * Creates an {@link InteractionManager}'s instance. A shared instance is installed using
         * {@link ServiceProvider} and can be obtained using {@link Lookup}.
         *
         * @param kl       key listener
         * @param inactive whether the manager will be enabled also when the ancestor top component is not active
         */
        void install(KeyListener kl, boolean inactive) {
            // listen to hierarchy events
            GLJPanel display = dm.getGLPanel(DisplayType.DEFAULT);
            display.addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) != 0) {
                    Window changed = SwingUtilities.getWindowAncestor(e.getChangedParent());
                    Window parent = SwingUtilities.getWindowAncestor(display);
                    if (changed == parent) { // window did not change or both null
                        return;
                    }
                    // remove listener from old window ancestor
                    if (changed != null) {
                        changed.removeWindowListener(windowActivation);
                    }
                    // add listener to parent window, prevent multi addition
                    if (parent != null) {
                        // listen to window events
                        parent.removeWindowListener(windowActivation);
                        parent.addWindowListener(windowActivation);
                    }
                }
            });

            // listen to global key events
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
                // check any dialog is showing
                Window w = SwingUtilities.getWindowAncestor(display);
                if (w == null || !w.isActive()) {
                    // false == continue dispatching event, see KeyEventDispatcher doc
                    return false;
                }

                // check ancestor top component active if not inactive enabled
                if (!inactive) {
//                    GLJPanel display = dm.getGLPanel(DisplayType.DEFAULT);
                    Container topComponent = SwingUtilities.getAncestorOfClass(TopComponent.class, display);
                    if (topComponent != tcr.getActivated()) {
                        // false == continue dispatching event, see KeyEventDispatcher doc
                        return false;
                    }
                }

                handleKeyEvent(e, kl);

                // false == continue dispatching event, see KeyEventDispatcher doc
                return false;
            });
        }

        /**
         * Adds an {@link AbstractInteractionController} to this manager and enables it for installation within the
         * system.
         *
         * @param controller interaction controller
         */
        void addController(Shortcut[] shortcuts, C controller) {
            if (Arrays.stream(shortcuts)
                    .anyMatch(this::hasController)) {
                throw new IllegalArgumentException("Controller with specified shortcut already added");
            }

            Arrays.stream(shortcuts).forEach(s -> {
                controllers.put(s.getKeys(), controller);
                shortcutKeys.addAll(s.getKeys());
            });

            reinstallController();
        }

        /**
         * Adds an {@link AbstractInteractionController} factory to this manager and enables a controller class to be
         * instantiated and installation within the system.
         *
         * @param shortcuts keyboard shortcuts, e.g., multiple alterative shortcuts
         * @param factory   factory
         */
        void addController(Shortcut[] shortcuts, Supplier<C> factory) {
            if (Arrays.stream(shortcuts)
                    .anyMatch(this::hasController)) {
                throw new IllegalArgumentException("Controller with specified shortcut already added");
            }

            Arrays.stream(shortcuts).forEach(s -> {
                factories.put(s.getKeys(), factory);
                shortcutKeys.addAll(s.getKeys());
            });

            reinstallController();
        }

        boolean hasController(Shortcut s) {
            return controllers.containsKey(s.getKeys()) || factories.containsKey(s.getKeys());
        }

        /**
         * Removes an {@link AbstractInteractionController} from the manager.
         *
         * @param controller interaction controller
         */
        void removeController(Shortcut[] shortcuts) {
            Arrays.stream(shortcuts)
                    .forEach(this::removeController);
        }

        /**
         * Removes an {@link AbstractInteractionController} from the manager according to the {@code shortcut}
         * specified.
         *
         * @param shortcut keyboard shortcut
         */
        void removeController(Shortcut shortcut) {
            controllers.remove(shortcut.getKeys());
            factories.remove(shortcut.getKeys());
        }

        void reinstallController() {
            // find controller (or factory) for shortcut
            C controller = controllers.get(pressedKeys);
            if (controller == null) {
                Supplier<C> factory = factories.get(pressedKeys);
                if (factory != null) {
                    controller = factory.get();
                }
            }

            if (controller != null) {
                // install controller
                if (installed == null || !installed.isActive()) {
                    if (installed != null) {
                        // uninstall inactive controller
                        uninstallController();
                    }

                    log.debug("Installing interaction controller: " + controller.getClass().getName());

                    // install and notify
                    installed = controller;
                    installed.installed();
                }
            } else {
                // uninstall active controller
                if (installed != null && !installed.isActive()) {
                    uninstallController();
                }
            }
        }

        void uninstallController() {
            log.debug("Uninstalling interaction controller: " + installed.getClass().getName());

            C uninstalled = installed;
            installed = null;
            // notify uninstalled
            uninstalled.unistalled();
        }

        void handleKeyEvent(KeyEvent e, KeyListener kl) {
            // handle shorcut key events
            int key = e.getKeyCode();
            if (shortcutKeys.contains(key)) {
                boolean changed = false;
                if (e.getID() == KeyEvent.KEY_PRESSED) {
                    changed = pressedKeys.add(key);
                } else if (e.getID() == KeyEvent.KEY_RELEASED) {
                    changed = pressedKeys.remove(key);
                }
                if (changed) {
                    reinstallController();
                }
            }

            // handle key event
            if (kl != null) {
                if (e.getID() == KeyEvent.KEY_PRESSED) {
                    kl.keyPressed(e);
                } else if (e.getID() == KeyEvent.KEY_RELEASED) {
                    kl.keyReleased(e);
                }
            }
        }

        <E> void handleEvent(BiPredicate<C, E> handler, E e) {
            if (installed == null) {
                return;
            }

            boolean wasActive = installed.isActive();
            boolean refresh = handler.test(installed, e);
            if (wasActive && !installed.isActive()) {
                // immediate re-installation or uninstall
                reinstallController();
            }

            if (refresh) {
                RenderingRefresher.requestRefresh();
            }
        }

    }

}
