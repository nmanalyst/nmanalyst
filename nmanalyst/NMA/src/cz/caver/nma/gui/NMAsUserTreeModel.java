package cz.caver.nma.gui;


import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAs;
import java.util.ArrayList;
import java.util.List;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

public class NMAsUserTreeModel implements TreeModel
{
    private String root;
    private ArrayList<NMAs> nmass = new ArrayList<NMAs>();
    private List<TreeModelListener> listeners = new ArrayList<TreeModelListener>();

    public NMAsUserTreeModel() {
        
    }
    
    public NMAsUserTreeModel(String root)
    {
        this.root = root;
    }

    @Override
    public Object getRoot()
    {
        return root;
    }

    private void fireTreeStructureChanged()
    {
        Object[] o = {root};
        TreeModelEvent e = new TreeModelEvent(this, o);
        for(TreeModelListener l : listeners)
            l.treeStructureChanged(e);
    }

    public void addNMAs(NMAs nmas)
    {
        nmass.add(nmas);
        fireTreeStructureChanged();
    }

    public void addNMA(NMAs nmas, NMA nma)
    {
        NMAs g = nmass.get(nmass.indexOf(nmas));
        g.getNMAList().add(nma);
        TreePath p = new TreePath(new Object[]{g});
        this.fireTreeStructureChanged();
    }

    public void clean()
    {
        nmass.clear();
        this.fireTreeStructureChanged();
    }

    public void removeNMAs(NMAs nmas)
    {
        if(!nmass.remove(nmas))
            throw new NullPointerException("NMAs: "+nmas+" inexistente na Tree");
        this.fireTreeStructureChanged();
    }

    public ArrayList<NMAs> getNMAss()
    {
        return this.nmass;
    }

    public void setNMAss(ArrayList<NMAs> nmass)
    {
        this.nmass = nmass;
        this.fireTreeStructureChanged();
    }

    public List<NMA> getNMAs(NMAs nmas)
    {
        NMAs g = nmass.get(nmass.indexOf(nmas));
        return g.getNMAList();
    }

    public void removeNMA(NMAs nmas, NMA nma)
    {
        NMAs g = nmass.get(nmass.indexOf(nmas));
        if(!(g.getNMAList()).remove(nma))
            throw new NullPointerException("NMA: "+nma+" inexistente no NMAs: "+
                    nmas+" na Tree");
        TreePath p = new TreePath(new Object[]{g});
        this.fireTreeStructureChanged();
    }

    
    @Override
    public Object getChild(Object parent, int index)
    {
        if(parent == root)
        {
            return nmass.get(index);
        }
        if(parent instanceof NMAs)
        {
            NMAs g = nmass.get(nmass.indexOf(parent));
            return g.getNMAList().get(index);
        }
        throw new IllegalArgumentException("IllegalArgumentException");
    }

    @Override
    public int getChildCount(Object parent)
    {
        if(parent == root)
            return nmass.size();
        if(parent instanceof NMAs)
        {
            NMAs g = nmass.get(nmass.indexOf(parent));
            return g.getNMAList().size();
        }
        throw new IllegalArgumentException("IllegalArgumentException");
    }

    @Override
    public boolean isLeaf(Object node)
    {
        return node instanceof NMA;
    }

    @Override
    public void valueForPathChanged(TreePath path, Object newValue)
    {

    }

    @Override
    public int getIndexOfChild(Object parent, Object child)
    {
        if(parent == root)
            return nmass.indexOf(child);
        if(parent instanceof NMAs)
            return nmass.get(nmass.indexOf(child)).getNMAList().size();
        return 0;
    }

    @Override
    public void addTreeModelListener(TreeModelListener l)
    {
        listeners.add(l);
    }

    @Override
    public void removeTreeModelListener(TreeModelListener l)
    {
        listeners.remove(l);
    }
}