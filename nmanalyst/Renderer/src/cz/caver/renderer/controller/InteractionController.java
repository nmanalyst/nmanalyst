package cz.caver.renderer.controller;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * This component enables interaction with 3D objects. When installed by
 * {@link InteractionManager}, the controller will listen to events of the
 * 3D display component.
 * <p>
 * Regarding specific display events, see interfaces:
 * <ul>
 *   <li>{@link KeyboardInteractionController}</li>
 *   <li>{@link MouseInteractionController}</li>
 * </ul>
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface InteractionController {
    
    /**
     * Returns whether the controller is active.
     * 
     * @return {@code true} if the controller is active, {@code false} otherwise
     */
    boolean isActive();
    
    /**
     * Invoked when this interaction controller is installed within the
     * {@link InteractionManager}, i.e., one of its shortcuts become active.
     */
    void installed();
    
    /**
     * Invoked when this interaction controller is uninstalled from the
     * {@link InteractionManager}, i.e., none of its shortcuts remain active.
     */
    void unistalled();
    
    public static Set<Integer> keySet(int... keys) {
        return IntStream.of(keys)
                .boxed()
                .collect(Collectors.toSet());
    }
    
    /**
     * Keyboard shortcut representation, .e.g, CTRL or CTRL+SHIFT.
     */
    public static class Shortcut {
        
        private final Set<Integer> keys;

        public static Shortcut noKeys() {
            return new Shortcut(Collections.emptySet());
        }
        
        public Shortcut(int... keys) {
            this.keys = Collections.unmodifiableSet(keySet(keys));
        }

        private Shortcut(Set<Integer> keys) {
            this.keys = keys;
        }
        
        public Set<Integer> getKeys() {
            return keys;
        }

        @Override
        public int hashCode() {
            int hash = 3;
            hash = 41 * hash + Objects.hashCode(this.keys);
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final Shortcut other = (Shortcut) obj;
            return Objects.equals(this.keys, other.keys);
        }
        
    }
    
}
