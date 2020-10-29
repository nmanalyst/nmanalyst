package com.caversoft.log;

/**
 * Application log kept for reporting after errors.
 *
 * @author Katarina Furmanova <author03@nmanalyst.invalid>
 */
public class ReportLog implements LogListener {

    private StringBuilder log;
    private String editedLog;
    private boolean edited;

    public String getLog() {
        return log.toString();
    }

    @Override
    public void messageLogged(String message, SeverityLevel level) {
        if (log == null) {
            log = new StringBuilder(message);
        } else {
            log.append(message);
        }
    }

    public String getEditedLog() {
        return editedLog;
    }

    public void setEditedLog(String editedLog) {
        this.editedLog = editedLog;
    }

    public boolean isEdited() {
        return edited;
    }

    public void setEdited(boolean edited) {
        this.edited = edited;
    }

}
