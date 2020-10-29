package com.caversoft.loader;

/**
 * Structure downloader listener.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface StructureDownloaderListener {
    
    void structureDownloaded();
    
    void structureDownloadFailed(Throwable cause);
    
}
