package cz.caver.renderer;

import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Marker interface which is implemented by enums that identify a rendering type
 * of a {@link renderable.Renderable}. The rendering type is then rendered by a
 * {@link strategy.RenderingStrategy} which is registered using
 * {@link RenderManager}.
 * 
 * @author xsustr
 */
@WorkspaceType(uuid = "eaea3df1-06ad-4732-be70-3d5be334265b")
public interface RenderingType {
}
