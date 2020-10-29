/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.io.File;
import java.io.FileNotFoundException;
import javax.vecmath.Vector4f;

/**
 * This class exports tunnels into PyMol scripts. It is necessary to provide Result 
 * first (setResult) before starting any export process. For every tunnel one 
 * .py script is supposed to be created. It means that if a set of tunnels is to
 * be exported, for each tunnel from the set the appropriate procedure should
 * be run. Then, the previously created scripts might be all imported directly
 * into PyMOL (File->Run).
 * 
 * @author Petr Benes <author17@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PyMolExporter extends Exporter {
    
    /**
     * Result from {@link ChannelComputation.compute() } method.
     */
    private TunnelResult result = null;

    /**
     * 
     */
    public static final String[] colors = {"red", "green","blue","cyan","magenta","yellow","brown","brightorange",
        "lightteal","limon","darksalmon","lime","purpleblue"};
    
    /**
     * Sets the Result from which channels will be exported.
     * @param result 
     */
    public void setResult(TunnelResult result) {
        this.result = result;
    }

    /**
     * 
     * @param filename Target filename.
     * @throws FileNotFoundException 
     */
    public PyMolExporter(String filename) throws FileNotFoundException {
        super(filename);
    }
    
    /**
     * 
     * @param file
     * @throws FileNotFoundException 
     */
    public PyMolExporter(File file) throws FileNotFoundException {
        super(file);
    }
    
    private static final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    
    /**
     * Method converts number to a character of the alphabet.
     * @param number
     * @return 
     */
    public static String number2alphabet(int number)
    {
        String result = "";
        int letters = alphabet.length();
        int start = number;
        while (start != 0)
        {
            result += alphabet.charAt(start % letters);
            start = start / letters;
        }
        //System.out.println("result: " + result);
        return result;
    }
    
    /**
     * Method exports all channels from result to a target directory. Every file
     * will be prefixed by filePrefix.
     * @param directory Target directory.
     * @param filePrefix Prefix of every channel.
     * @param result Result being exported.
     * @throws FileNotFoundException 
     */
    public void exportTunnels(String directory, String filePrefix, TunnelResult result) throws FileNotFoundException {
    
        int counter = 0;
        for(int i = 0; i < result.getTunnelCount(); i++) {
            Tunnel rg = result.getTunnel(i);
            
            for(int c = 0; c < rg.getTunnelSnapshots().size(); c++) {
                this.init(directory + "/" + filePrefix + "_" + counter + ".py");
                this.exportChannel(rg.getTunnelSnapshotByIndex(c), c, i);                
                this.close();
            }
        }
    }
    
    /**
     * Exports a channel.
     * @param ch Channel being exported. 
     */
    public void exportChannel(TunnelSnapshot ch) {
       this.exportChannel(ch, ch.getId(), ch.getSnapshotId()); 
    }
    
    /**
     * Exports channel.
     * @param ch Channel to be exported.
     * @param id ID of the channel. It may be different to ch.getID().
     * @param snapNum The number of snapshot. It may be different to ch.getSnapshotID().
     */
    public void exportChannel(TunnelSnapshot ch, int id, int snapNum) {
         //int size = this.getSize();
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for(int i = 0; i < ch.getSphereCount(); i++)
        {

            float sphx = ch.getSphere(i).x;
            float sphy = ch.getSphere(i).y;
            float sphz = ch.getSphere(i).z;
            float sphrad = ch.getSphere(i).w;

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sphrad <= 0.1f) {
                sphrad = 0.1f;
            }

            stream.println("at=Atom()");
            stream.println("at.name=\"X"+ (i+1) +"\"");
            //p.println("at.name=\"X"+ (i+1) + "T" + tunNumber + "S" + snapNumber +"\"");
            //p.println("at.name=\"X"+ letters[i%letters.length] + "" + letters[tunNumber%letters.length] + "S" + snapNumber +"\"");
            stream.println("at.vdw="+(sphrad>=3.0f?"3.0":sphrad)+"");
            stream.println("at.coord=["+sphx+", "+sphy+", "+sphz+"]");
            stream.println("model.atom.append(at)");
        }


        stream.println("for a in range(1," + ch.getSphereCount() + "):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_" + id + "\"," + snapNum + ")");
        stream.println("cmd.label(\"xtunnel_" + id + "\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"xtunnel_" + id + "\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");                
    }
    
    
    /**
     * Exports channel into PyMol script.
     * @param tunNumber Id of exported channel.
     * @param snapNumber The number of snapshot.
     * @param color Color of the tunnel for further viewing in PyMol.
     */
    public void exportPyMolMovieReversed(int tunNumber, int snapNumber, int color) {

        //int size = this.getSize();
        int group = snapNumber;
        int size = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount();
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for(int i = size -1; i >= 0; i--)
        {

            float sphx = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).x;
            float sphy = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).y;
            float sphz = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).z;
            float sphrad = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).w;

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sphrad <= 0.1f)
                sphrad = 0.1f;

            stream.println("at=Atom()");
            stream.println("at.name=\"X"+ (i+1) +"\"");
            //p.println("at.name=\"X"+ (i+1) + "T" + tunNumber + "S" + snapNumber +"\"");
            //p.println("at.name=\"X"+ letters[i%letters.length] + "" + letters[tunNumber%letters.length] + "S" + snapNumber +"\"");
            stream.println("at.vdw="+(sphrad>=3.0f?"3.0":sphrad)+"");
            stream.println("at.coord=["+sphx+", "+sphy+", "+sphz+"]");
            stream.println("model.atom.append(at)");
        }


        stream.println("for a in range(1,"+size+"):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_"+tunNumber+"\","+ snapNumber +")");
        stream.println("cmd.label(\"xtunnel_"+tunNumber+"\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"xtunnel_"+tunNumber+"\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");
        if (color < colors.length)
        {
            stream.println("cmd.color(\""+colors[color]+"\",\"xtunnel_"+tunNumber+"\")");
        }


        stream.close();        
    }

    /**
     * 
     * @param tunNumber
     * @param snapNumber 
     */
    public void exportPyMolMovieReversed(int tunNumber, int snapNumber) {
        this.exportPyMolMovieReversed(tunNumber, snapNumber, Integer.MAX_VALUE);
    }


    /**
     * 
     * @param tunNumber
     * @param snapNumber
     * @param color 
     */
    public void exportPyMolMovieNonReversed(int tunNumber, int snapNumber, int color) {

        //int size = this.getSize();
        int group = snapNumber;
        int size = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount();
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for(int i = 0; i < size; i++)
        {

            //float sphx = this.getSphereX(i);
            //float sphy = this.getSphereY(i);
            //float sphz = this.getSphereZ(i);
            //float sphrad = this.getSphereRadius(i);
            float sphx = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).x;
            float sphy = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).y;
            float sphz = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).z;
            float sphrad = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i).w;

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sphrad <= 0.1f)
                sphrad = 0.1f;

            stream.println("at=Atom()");
            stream.println("at.name=\"X"+ (i+1) +"\"");
            //p.println("at.name=\"X"+ (i+1) + "T" + tunNumber + "S" + snapNumber +"\"");
            //p.println("at.name=\"X"+ letters[i%letters.length] + "" + letters[tunNumber%letters.length] + "S" + snapNumber +"\"");
            stream.println("at.vdw="+(sphrad>=3.0f?"3.0":sphrad)+"");
            stream.println("at.coord=["+sphx+", "+sphy+", "+sphz+"]");
            stream.println("model.atom.append(at)");
        }


        stream.println("for a in range(1,"+size+"):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_"+tunNumber+"\","+ snapNumber +")");
        stream.println("cmd.label(\"xtunnel_"+tunNumber+"\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"xtunnel_"+tunNumber+"\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");
        if (color < colors.length)
        {
            stream.println("cmd.color(\""+colors[color]+"\",\"xtunnel_"+tunNumber+"\")");
        }
       
    }

    /**
     * 
     * @param tunNumber
     * @param snapNumber
     * @param tunName 
     */  
    public void exportPyMolWithName(int tunNumber, int snapNumber, String tunName) {
        
        int group = snapNumber;
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for (int i = 0; i < result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount(); i++) {

            Vector4f sph = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);
            stream.println("at=Atom()");
            stream.println("at.name=\"X" + (i + 1) + "\"");
            stream.println("at.vdw=" + sph.w + "");
            stream.println("at.coord=[" + sph.x + ", " + sph.y + ", " + sph.z + "]");
            stream.println("model.atom.append(at)");
        }

        String printSnapNumber = (snapNumber > 0) ? (snapNumber + "_") : "";
        String twidth = String.format("%.2f", result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getBottleneckRadius());
        //String twidth = String.format("%.2f", this.getWidth());
//        System.out.println("1: " + twidth);
        twidth = twidth.replace(',', '.');
//        System.out.println("2: " + twidth);

        stream.println("for a in range(1," + result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount() + "):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");
        stream.println("cmd.delete(\"" + tunName + "_" + printSnapNumber + tunNumber + "_" + twidth + "\")");
        stream.println("cmd.load_model(model,\"" + tunName + "_" + printSnapNumber + tunNumber + "_" + twidth + "\",0)");
        stream.println("cmd.label(\"" + tunName + "_" + printSnapNumber + tunNumber + "_" + twidth + "\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"" + tunName + "_" + printSnapNumber + tunNumber + "_" + twidth + "\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");



        stream.close();        
    }

    /**
     * 
     * @param codename
     * @param snapNumber 
     */ 
    public void exportPyMolMovieCodename(String codename, int snapNumber) {

        int group = snapNumber;
        int tunNumber = 0;
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for (int i = 0; i < result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount(); i++) {

            Vector4f sph = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sph.w <= 0.1f) {
                sph.w = (0.1f);
            }

            stream.println("at=Atom()");
            stream.println("at.name=\"X" + number2alphabet(snapNumber) + "" + (i + 1) + "\"");
            stream.println("at.vdw=" + (sph.w >= 3.0f ? "3.0" : sph.w) + "");
            stream.println("at.coord=[" + sph.x + ", " + sph.y + ", " + sph.z + "]");
            stream.println("model.atom.append(at)");
        }


        stream.println("for a in range(1," + result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount() + "):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"tr_" + codename + "\"," + snapNumber + ")");
        stream.println("cmd.label(\"tr_" + codename + "\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"tr_" + codename + "\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");



        stream.close();        
    }       
    
    /**
     * 
     * @param tunNumber
     * @param snapNumber 
     */
    public void exportPyMolMovie(int tunNumber, int snapNumber) {

        int group = snapNumber;
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for (int i = 0; i < result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount(); i++) {

            Vector4f sph = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sph.w <= 0.1f) 
                sph.w = (0.1f);

            stream.println("at=Atom()");
            stream.println("at.name=\"X" + number2alphabet(snapNumber) + "" + (i + 1) + "\"");
            stream.println("at.vdw=" + (sph.w >= 3.0f ? "3.0" : sph.w) + "");
            stream.println("at.coord=[" + sph.x + ", " + sph.y + ", " + sph.z + "]");
            stream.println("model.atom.append(at)");
        }

        stream.println("for a in range(1," + result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount() + "):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_" + tunNumber + "\"," + snapNumber + ")");
        stream.println("cmd.label(\"xtunnel_" + tunNumber + "\",\"name\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        stream.println("cmd.show(\"surface\",\"xtunnel_" + tunNumber + "\")");
        stream.println("cmd.set(\"surface_mode\",1)");
        stream.println("cmd.set(\"mesh_mode\",1)");



        stream.close();        
    }

    /**
     * 
     * @param tunNumber
     * @param snapNumber 
     */
    public void exportPyMolMovieSimple(int tunNumber, int snapNumber) {

        int group = snapNumber;
        
        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");

        for (int i = 0; i < result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount(); i++) {

            Vector4f sph = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sph.w <= 0.1f) 
                sph.w = (0.1f);

            stream.println("at=Atom()");
            stream.println("at.name=\"X" + snapNumber + "" + "\"");
            stream.println("at.vdw=" + (sph.w >= 3.0f ? "3.0" : sph.w) + "");
            stream.println("at.coord=[" + sph.x + ", " + sph.y + ", " + sph.z + "]");
            stream.println("model.atom.append(at)");
        }


        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_" + tunNumber + "\"," + snapNumber + ")");
        stream.println("cmd.label(\"xtunnel_" + tunNumber + "\",\"name\")");

        stream.close();        
    }

    /**
     * 
     * @param number 
     */
    public void exportPQR(int number) {
        exportPQR(number, 0);
    }
    
    /**
     * 
     * @param tunNumber
     * @param snapNumber 
     */
    public void exportPQR(int tunNumber, int snapNumber) {
        int group = snapNumber;
        
        for (int i = 0; i < result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount(); i++) {

            Vector4f sph = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);
//ATOM      1  C1  DCL   291     -10.064  -3.060 -20.224  0.00  0.00           C
//         1         2         3         4         5         6         7         8
//12345678901234567890123456789012345678901234567890123456789012345678901234567890
//ATOM    145  N   VAL A  25      32.433  16.336  57.540  1.00 11.92      A1   N
/*
            1 -  6        Record name     "ATOM  "
            7 - 11        Integer         Atom serial number.
            13 - 16        Atom            Atom name.
            17             Character       Alternate location indicator.
            18 - 20        Residue name    Residue name.
            22             Character       Chain identifier.
            23 - 26        Integer         Residue sequence number.
            27             AChar           Code for insertion of residues.
            31 - 38        Real(8.3)       Orthogonal coordinates for X in Angstroms.
            39 - 46        Real(8.3)       Orthogonal coordinates for Y in Angstroms.
            47 - 54        Real(8.3)       Orthogonal coordinates for Z in Angstroms.
            55 - 60        Real(6.2)       Occupancy.
            61 - 66        Real(6.2)       Temperature factor (Default = 0.0).
            73 - 76        LString(4)      Segment identifier, left-justified.
            77 - 78        LString(2)      Element symbol, right-justified.
            79 - 80        LString(2)      Charge on the atom.
             */
            String s_id = String.format("%5d", i);
            String s_x = String.format("%8.3f", sph.x);
            String s_y = String.format("%8.3f", sph.y);
            String s_z = String.format("%8.3f", sph.z);
            String s_r = String.format("%6.2f", sph.w);

            String result = "ATOM  " + s_id + "  X   XXX X   1    " + s_x + "" + s_y + "" + s_z + "      " + s_r + "           X";
            stream.println(result);

        }
        stream.close();        
    }

    /**
     * 
     * @param tunNumber
     * @param snapNumber 
     */
    public void exportPyMolMovieNonReversed(int tunNumber, int snapNumber) {
        this.exportPyMolMovieNonReversed(tunNumber, snapNumber, Integer.MAX_VALUE);
    }


    /**
     * 
     * @param tunDynNumber
     * @param tunNumber
     * @param snapNumber
     * @param color 
     */
    public void exportPyMolMovieReversedTonda(int tunDynNumber, int tunNumber, int snapNumber, int color) {

        int group = snapNumber;
        int size = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphereCount();

        stream.println("from chempy.models import Indexed");
        stream.println("from chempy import Bond, Atom");
        //p.println("from whrandom import random");
        stream.println("from pymol import cmd");
        stream.println("model = Indexed()");
        for (int i = size - 1; i >= 0; i--) {

            Vector4f sphere = result.getTunnel(group).getTunnelSnapshotByTunnelId(tunNumber, snapNumber).getSphere(i);
            float sphx = sphere.x;
            float sphy = sphere.y;
            float sphz = sphere.z;
            float sphrad = sphere.w;

            //POZOR: pyMol vizualizuje koule o polomeru 0.0 jako velke!!!
            if (sphrad <= 0.1f) {
                sphrad = 0.1f;
            }

            stream.println("at=Atom()");
            stream.println("at.name=\"X" + (i + 1) + "\"");
            //p.println("at.resi=\"" + tunNumber + "\"");

            stream.println("at.vdw=" + (sphrad >= 3.0f ? "3.0" : sphrad) + "");
            stream.println("at.coord=[" + sphx + ", " + sphy + ", " + sphz + "]");
            stream.println("model.atom.append(at)");
        }


        stream.println("for a in range(1," + size + "):");
        stream.println("   bd = Bond()");
        stream.println("   bd.index = [a-1,a] # zero-based indices!");
        stream.println("   model.bond.append(bd)");

        //p.println("cmd.delete(\"xtunnel"+snapNumber+"_"+tunNumber+"_"+this.getWidth()+"\")");
        stream.println("cmd.load_model(model,\"xtunnel_" + tunDynNumber + "\"," + snapNumber + ")");
        //p.println("cmd.label(\"xtunnel_" + tunDynNumber + "\",\"name\")");
        //p.println("cmd.label(\"xtunnel_" + tunDynNumber + "\",\"resi\")");
        stream.println("cmd.set(\"mouse_selection_mode\",0)");
        //p.println("cmd.show(\"lines\",\"xtunnel_" + tunDynNumber + "\")");
        //p.println("cmd.show(\"surface\",\"xtunnel_" + tunDynNumber + "\")");
        //p.println("cmd.set(\"surface_mode\",1)");
        //p.println("cmd.set(\"mesh_mode\",1)");
        if (color < colors.length) {
            stream.println("cmd.color(\"" + colors[color] + "\",\"xtunnel_" + tunDynNumber + "\")");
        }
        stream.close();        
    }
}