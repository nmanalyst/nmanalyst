package cz.caver.asymmetric.renderer;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Point3f;
import cz.caver.renderer.glsl.GLSLProgram;
import healpix.essentials.HealpixMapFloat;

/**
 *
 * @author Jan Byška (author01@nmanalyst.invalid)
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelHealPixStrategy extends TunnelRenderingStrategy {

    protected Map<Tunnel, HealpixMapFloat[]> healpixes;
    int uniformColorLocation;

    /**
     * Strategy for rendering a real tunnel surface.
     */
    public TunnelHealPixStrategy() {
        healpixes = new HashMap<>();
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/basic.vert",
                "/resources/shaders/basicColor.frag");
        GLSLProgram program = pg.getDebugProgram(gl, "HealPix: basic");
        
        uniformColorLocation = program.getUniformLocation("color");
        
        return program;
    }

    /**
     * MacroGrid rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("TunnelAsymmetricStrategy not ported to modern GL yet");
//        int keyframe = tunnel.getStructure().getCurrentKeyframe();
//
//        prepareRendering(gl);
//
//        // draw helpixes
//        if (healpixes.containsKey(tunnel) && healpixes.get(tunnel) != null) {
//            HealpixMapFloat[] maps = healpixes.get(tunnel);
//            for (int index = 0; index < tunnel.getTunnelSnapshot(keyframe).getSphereCount(); index++) {
//                HealpixMapFloat map = maps[index];
//                Vector4f sphere = tunnel.getTunnelSnapshot(keyframe).getSphere(index);
//                if (map != null) {
//                    for (int pixel = 0; pixel < map.getNpix(); pixel++) {
//                        try {
//                            if (map.getPixel(pixel) == LiningResidues.PT_NOTHING_VISIBLE) {
//                                gl.glUniform3f(uniformColorLocation, 0.8f, 0.f, 0.f);
//                            } else if (map.getPixel(pixel) == LiningResidues.PT_FILTER_SURFACE) {
//                                gl.glUniform3f(uniformColorLocation, 1.f, 1.f, 0.f);
//                            } else if (map.getPixel(pixel) == LiningResidues.PT_FILTER_CONE) {
//                                gl.glUniform3f(uniformColorLocation, 0.5f, 0.5f, 1.0f);
//                            } else if (map.getPixel(pixel) == LiningResidues.PT_RESIDUE) {
//                                gl.glUniform3f(uniformColorLocation, 1.f, 1.f, 1.f);
//                            } else if (map.getPixel(pixel) == LiningResidues.PT_FILTER_NOT_MOLE) {
//                                gl.glUniform3f(uniformColorLocation, 1.f, 0.f, 1.f);
//                            } else {
//                                gl.glUniform3f(uniformColorLocation, 0.f, 1.f, 0.f);
//                            }
//                            Vec3 vec = map.pix2vec(pixel);
//                            vec.normalize();
//                            vec.scale(sphere.w);
//                            Point3f point = new Point3f(sphere.x + (float) vec.x, sphere.y + (float) vec.y, sphere.z + (float) vec.z);
//
//                            if (map.getPixel(pixel) > LiningResidues.PT_INSIDE) {
//                                renderPoint(gl, point);
//                            }
//                        } catch (Exception ex) {
//                            Exceptions.printStackTrace(ex);
//                        }
//                    }
//                }
//            }
//        } else {
//            // compute mask atoms
//            String molecule = tunnel.getName().substring(0, 4).trim();
//            String cavity = tunnel.getName().substring(4, tunnel.getName().length()).trim();
//
//            File file = new File(FileUtilities.CAVER_HOME_FOLDER + "/CAVER TESTS/Mole Test Data/" + molecule + "/resid " + molecule + " " + cavity + ".txt");
//
//            Set<Atom> atoms = new HashSet<>();
//            try {
//                BufferedReader reader = new BufferedReader(new FileReader(file));
//                String line;
//                while ((line = reader.readLine()) != null) {
//                    for (Residue r : tunnel.getStructure().getResidues()) {
//                        if (r.getSequenceIdef().equals(line.substring(0, 3).trim())) {
//                            atoms.addAll(r.getAtoms());
//                            break;
//                        }
//                    }
//                }
//            } catch (Exception ex) {
//            }
//
//
//            LiningResidues liningResidues = new LiningResidues();
//            //liningResidues.setMask(atoms);
//            
//            List<SearchResult> liningAtoms = liningResidues.getAtomSearchResults(tunnel.getStructure(), tunnel, keyframe);
//            //liningResidues.writeHelpixesPoints(tunnel.getStructure(), "OUR 2.0");
//            healpixes.put(tunnel, liningResidues.getHealpixes());
//        }
    }

    private void renderPoint(GL2 gl, Point3f point) {
        gl.glPointSize(10.0f);
        gl.glBegin(GL2.GL_POINTS);
        gl.glVertex3f(point.x, point.y, point.z);
        gl.glEnd();
        gl.glPointSize(1.0f);
    }

    public void clear() {
        healpixes.clear();
    }
}