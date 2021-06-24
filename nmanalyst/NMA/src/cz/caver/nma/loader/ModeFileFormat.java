package cz.caver.nma.loader;

/**
 * Known structure file formats.
 *
 */
public enum ModeFileFormat {

    /**
     * Protein database structure file.
     */
    /**
     * Protein database structure file.
     */
    WEBNMA("WEBNMA");

    private final String name;
    private final boolean dynamics;

    private ModeFileFormat(String name) {
        this(name, false);
    }

    private ModeFileFormat(String name, boolean dynamics) {
        this.name = name;
        this.dynamics = dynamics;
    }

    public String getName() {
        return name;
    }

    public boolean isDynamics() {
        return dynamics;
    }

}
