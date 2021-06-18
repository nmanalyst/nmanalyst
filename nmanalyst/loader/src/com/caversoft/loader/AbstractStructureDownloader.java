package com.caversoft.loader;

import com.caversoft.core.utilities.CompletionUtils;
import com.caversoft.loader.exception.StructureDownloadException;
import com.caversoft.loader.exception.StructureIdException;
import com.caversoft.log.Log;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import org.openide.util.RequestProcessor;

/**
 * Abstract structure downloader.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractStructureDownloader implements StructureDownloader {

    /**
     * Log.
     */
    protected final Log log = new Log(getClass().getName());
    /**
     * Listeners.
     */
    protected List<StructureDownloaderListener> listeners = new ArrayList<>();
    /**
     * Background processing support.
     */
    protected static RequestProcessor rp = new RequestProcessor("CA-Downloader", 1, true);

    @Override
    public Promise<File> downloadStructure(String structureId, File file) {
        Promise<File> downloaded = CompletableTask
                .supplyAsync(
                    CompletionUtils.wrapThrowableSupplier(
                        () -> downloadStructureImpl(structureId, file)
                    ), rp);
        
        // branch deletion as it must not be cancelled by cancelling downloaded
        downloaded.whenComplete(
                (f, ex) -> {
                    if (ex != null && ex instanceof CancellationException) {
                        // delete file when download cancelled
                        file.delete();
                    }
                });
        
        return downloaded;
    }
    
    protected abstract File downloadStructureImpl(String structureId, File file)
            throws StructureIdException, StructureDownloadException, InterruptedException;
    
}
