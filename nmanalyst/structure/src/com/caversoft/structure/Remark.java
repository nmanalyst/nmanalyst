package com.caversoft.structure;

/**
 * Representation of a single structure remark record.
 *
 * @author Henrich Lauko <author22@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class Remark {

    /**
     * Remark identification number.
     */
    private int remarkId;
    /**
     * Remark text content.
     */
    private String text;

    public Remark(int remarkId, String text) {
        this.remarkId = remarkId;
        this.text = text;
    }

    public Remark() {
    }

    public int getRemarkId() {
        return remarkId;
    }

    public void setRemarkId(int remarkId) {
        this.remarkId = remarkId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
