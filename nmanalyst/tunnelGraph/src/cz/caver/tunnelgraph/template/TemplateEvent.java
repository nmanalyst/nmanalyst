package cz.caver.tunnelgraph.template;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>

 */
public class TemplateEvent {

    private final Template template;

    public TemplateEvent(Template template) {
        this.template = template;
    }

    public Template getTemplate() {
        return template;
    }
}
