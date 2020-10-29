package cz.caver.video;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface VideoCaptureListener {
    
    void videoCapturePaused();
    
    void videoCaptureStopped();
    
    void videoEncodingFinished();
    
}
