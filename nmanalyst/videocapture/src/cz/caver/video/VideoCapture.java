package cz.caver.video;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.FBObject;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLFBODrawable;
import com.jogamp.opengl.awt.GLJPanel;
import com.xuggle.xuggler.ICodec;
import com.xuggle.xuggler.IContainer;
import com.xuggle.xuggler.IPacket;
import com.xuggle.xuggler.IPixelFormat;
import com.xuggle.xuggler.IRational;
import com.xuggle.xuggler.IStream;
import com.xuggle.xuggler.IStreamCoder;
import com.xuggle.xuggler.IVideoPicture;
import com.xuggle.xuggler.video.ConverterFactory;
import com.xuggle.xuggler.video.IConverter;
import cz.caver.renderer.RenderingPostProcessor;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.display.background.BackgroundColorController;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * Video capture component which employs {@link RenderingPostProcessor} API.
 * 
 * @author Juraj Páleník <author28@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = VideoCapture.class)
public class VideoCapture implements RenderingPostProcessor {

    private static final int FPS = 30;
    private static final long FRAME_TIME = 1000000000L / FPS;
    private static final int MAX_BITRATE = 12000 * 1000; // 12000 kbps (rises up to 20 Mbps)
    
    private Log log = new Log(VideoCapture.class);
    
    private BackgroundColorController bcc = Lookup.getDefault().lookup(BackgroundColorController.class);
    
    private int width;
    private int height;
    private boolean capturing = false;
    private boolean starting;
    private boolean pausing;
    private boolean paused = false;
    private boolean stopping;
    private boolean encoding = false;
    private File tmp;
    private long lastTime = System.nanoTime();
    
    // GL pixel buffers
    private int current = 0;
    private Frame[] workingFrames = new Frame[2];
    private PixelBuffer[] pixelBuffers = new PixelBuffer[2];
    
    // NIO buffer
    private int imageBufferWidth;
    private int imageBufferHeight;
    private IntBuffer imageBuffer;
    
    private Streaming streamer;
    private Encoding encoder;
    private BlockingQueue<Frame> frames;
    
    private VideoCaptureListener listener;
    
    // debug statistics
    private long minReadPixels;
    private long maxReadPixels;
    private long avgReadPixels;
    private long minReadFramebuffer;
    private long maxReadFramebuffer;
    private long avgReadFramebuffer;
    private long minPostProcess;
    private long maxPostProcess;
    private long avgPostProcess;
    private int count = 0;
    
    public void start() {
        if (capturing && !paused) {
            return;
        }
        
        if (paused) {
            paused = false;
            starting = true;
            lastTime = System.nanoTime();
            RenderingRefresher.requestRefresh();
            return;
        } else {
            // debug, clear performance counters
            minReadPixels = Long.MAX_VALUE;
            maxReadPixels = 0;
            avgReadPixels = 0;
            minReadFramebuffer = Long.MAX_VALUE;
            maxReadFramebuffer = 0;
            avgReadFramebuffer = 0;
            minPostProcess = Long.MAX_VALUE;
            maxPostProcess = 0;
            avgPostProcess = 0;
            count = 0;
        }
        
        width = 0;
        height = 0;
        File tempDir = new File(System.getProperty("java.io.tmpdir"));

        String uuid = UUID.randomUUID().toString().replace("-", "");

        tmp = new File(tempDir, "ca-video-" + uuid);
        frames = new LinkedBlockingQueue<>();
        streamer = new Streaming(tmp, frames);
        
        new Thread(streamer).start();

        current = 0;
        Arrays.fill(workingFrames, null);
        Arrays.fill(pixelBuffers, null);
        lastTime = System.nanoTime();
        capturing = true;
        
        // capture first frame
        starting = true;
        pausing = false;
        stopping = false;
        RenderingRefresher.requestRefresh();
    }
    
    public void pause() {
        if (!capturing) {
            return;
        }
        
        // capture keyframe before pause, otherwise duration of last frame is lost
        pausing = true;
        RenderingRefresher.requestRefresh();
    }
    
    public void stop() {
        if (!capturing && !paused){
            return;
        }
        
        // force processing of remaining frames, otherwise they are lost
        stopping = true;
        RenderingRefresher.requestRefresh();
    }
    
    private Runnable pauseImpl = this::fireCapturePaused;
    
    private Runnable stopImpl = () -> {
        streamer.stop();
        capturing = false;
        paused = false;

        log.debug("Post process Min: " + minPostProcess);
        log.debug("Post process Max: " + maxPostProcess);
        log.debug("Post process Avg: " + avgPostProcess / (float) count);
        log.debug("PBO readback Min: " + minReadPixels);
        log.debug("PBO readback Max: " + maxReadPixels);
        log.debug("PBO readback Avg: " + avgReadPixels / (float) count);
        log.debug("FBO copy Min: " + minReadFramebuffer);
        log.debug("FBO copy Max: " + maxReadFramebuffer);
        log.debug("FBO copy Avg: " + avgReadFramebuffer / (float) count);

        fireCaptureStopped();    
    };
    
    public boolean isCapturing() {
        return capturing;
    }
    
    public boolean isPaused() {
        return paused;
    }
    
    public void cleanUp() {
        if (!capturing && !encoding) {
            tmp.delete();
            tmp = null;
        }
    }
    
    @Override
    public void postProcess(GL2GL3 gl) {
        if (!capturing || (paused && !stopping)) {
            return;
        }
        
        // skip frame if FPS is too high
        long time = System.nanoTime() - lastTime;
        long frameTime = 1000000000L / FPS; // 1s / FPS
        if (!starting && time < frameTime) {
            return;
        }
        starting = false;
        
        long elapsed = System.nanoTime();
        
        // read previous pixels
        Frame working = workingFrames[current];
        PixelBuffer pixelBuffer = pixelBuffers[current];
        if (working != null) {
            // add frame to be written by Writer thread to temp file
            Frame frame = readPixels(gl, working, pixelBuffer);
            addFrame(frame);
            workingFrames[current] = null;
        }
        
        // init GL pixel buffer
        if (pixelBuffer == null) {
            pixelBuffer = new PixelBuffer();
            pixelBuffer.init(gl);
            pixelBuffers[current] = pixelBuffer;
        }
        
        // get rendered image
        if (!paused) { // stopping when paused
            workingFrames[current] = readFramebuffer(gl, pixelBuffer, time);
        }
        
        // prepare for next frame (switch GL pixel buffers)
        current = 1 - current;
        lastTime = System.nanoTime();
        
        elapsed = lastTime - elapsed;
        minPostProcess = Math.min(elapsed, minPostProcess);
        maxPostProcess = Math.max(elapsed, maxPostProcess);
        avgPostProcess += elapsed;
        
        // handle pausing or stopping
        if (pausing) {
            // pause outside of rendering
            pausing = false;
            paused = true;
            WindowManager.getDefault().invokeWhenUIReady(pauseImpl);
        } else if (stopping) {
            // read remaining frames
            for (int i = 0; i < workingFrames.length; i++) {
                if (workingFrames[i] != null) {
                    Frame frame = readPixels(gl, workingFrames[i], pixelBuffers[i]);
                    addFrame(frame);
                }
            }
            // do stop outside of rendering
            stopping = false;
            WindowManager.getDefault().invokeWhenUIReady(stopImpl);
        }
    }
    
    private void addFrame(Frame frame) {
        // resize video if needed
        if (frame.width > width || frame.height > height) {
            width = frame.width;
            height = frame.height;
        }
        frames.add(frame);
    }
    
    public void encode(File file, float quality) {
        if (file == null) {
            return;
        }
        
        encoding = true;
        
        encoder = new Encoding(file, tmp, Math.round(quality * MAX_BITRATE));
        new Thread(encoder).start();
    }
    
    public boolean cancelEncoding() {
        return encoder.cancel();
    }

    private Frame readFramebuffer(GL2GL3 gl, PixelBuffer pixelBuffer, long time) {
        int[] viewportSize = new int[4];
        gl.glGetIntegerv(GL.GL_VIEWPORT, viewportSize, 0);

        int viewWidth = viewportSize[2];
        int viewHeight = viewportSize[3];
        
        // resize GL pixel buffer
        if (viewWidth > pixelBuffer.width || viewHeight > pixelBuffer.height) {
            pixelBuffer.reshape(gl, viewWidth, viewHeight);
        }
        
        // sync multisampled back buffer to its non-mulitsampled sink
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);
        if (panel.getDelegatedDrawable() instanceof GLFBODrawable == false) {
            log.error("Delegated drawable of GLJPanel is not instance of GLFBODrawable");
            return null;
        }
        GLFBODrawable fbod = (GLFBODrawable) panel.getDelegatedDrawable();
        FBObject backFbo = fbod.getFBObject(GL.GL_BACK);
        backFbo.syncSamplingSink(gl);
        
        // read pixels from back buffer
        backFbo.getSamplingSinkFBO().bind(gl);
        
        long elapsed = System.nanoTime();
        
        pixelBuffer.bind(gl);
        gl.glReadPixels(0, 0, viewWidth, viewHeight, GL.GL_RGBA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8, 0);
        pixelBuffer.unbind(gl);
        
        elapsed = System.nanoTime() - elapsed;
        minReadFramebuffer = Math.min(elapsed, minReadFramebuffer);
        maxReadFramebuffer = Math.max(elapsed, maxReadFramebuffer);
        avgReadFramebuffer += elapsed;
        
        // restore JOGL OpenGL state
        backFbo.bind(gl);
        
        return new Frame(time, viewWidth, viewHeight);
    }
    
    private Frame readPixels(GL2GL3 gl, Frame frame, PixelBuffer screen) {
        int frameWidth = frame.width;
        if (frameWidth % 2 == 1) {
            frameWidth++;
        }
        int frameHeight = frame.height;
        if (frameHeight % 2 == 1) {
            frameHeight++;
        }
        
        long elapsed = System.nanoTime();
        
        if (imageBuffer == null || screen.width > imageBufferWidth || screen.height > imageBufferHeight) {
            imageBuffer = Buffers.newDirectIntBuffer(screen.width * screen.height);
            imageBufferWidth = screen.width;
            imageBufferHeight = screen.height;
        }
        imageBuffer.rewind();
        
        // read pixels from GL
        gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, screen.pbo);
        gl.glGetBufferSubData(GL2GL3.GL_PIXEL_PACK_BUFFER, 0, frame.width * frame.height * Buffers.SIZEOF_INT, imageBuffer);
        gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, 0);
        
        elapsed = System.nanoTime() - elapsed;
        minReadPixels = Math.min(elapsed, minReadPixels);
        maxReadPixels = Math.max(elapsed, maxReadPixels);
        avgReadPixels += elapsed;
        count++;
        
        int[] frameData = new int[frameWidth * frameHeight];
        
        // flip the image vertically and transform RGBA to ARGB
        for (int y = 0; y < frame.height; y++) {
            for (int x = 0; x < frame.width; x++) {
                int pixel = imageBuffer.get();
                frameData[(frameHeight - y - 1) * frameWidth + x] = 0xff000000 | (pixel >> 8);
            }
        }
        
        // fill the rest of the image with background
        Color background = bcc.getColor();
        int backPixel = 0xff000000 | background.toColor().getRGB();
        for (int y = frame.height; y < frameHeight; y++) {
            for (int x = frame.width; x < frameWidth; x++) {
                frameData[(frameHeight - y - 1) * frameWidth + x] = backPixel;
            }
        }
        
        frame.width = frameWidth;
        frame.height = frameHeight;
        frame.data = frameData;
        
        return frame;
    }
    
    public void setVideoCaptureListener(VideoCaptureListener l) {
        listener = l;
    }
    
    private void fireCapturePaused() {
        if (listener != null) {
            listener.videoCapturePaused();
        }
    }
    
    private void fireCaptureStopped() {
        if (listener != null) {
            listener.videoCaptureStopped();
        }
    }
    
    private static class PixelBuffer {
        
        private int pbo;
        private int width;
        private int height;
        
        public void init(GL2GL3 gl) {
            int[] buffers = new int[1];
            gl.glGenBuffers(1, buffers, 0);
            pbo = buffers[0];
        }
        
        public void reshape(GL2GL3 gl, int width, int height) {
            this.width = width;
            this.height = height;
            
            int size = width * height * Buffers.SIZEOF_INT;
            gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, pbo);
            gl.glBufferData(GL2GL3.GL_PIXEL_PACK_BUFFER, size, null, GL2GL3.GL_DYNAMIC_READ);
            gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, 0);
        }
        
        public void bind(GL2GL3 gl) {
            gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, pbo);
        }
        
        public void unbind(GL2GL3 gl) {
            gl.glBindBuffer(GL2GL3.GL_PIXEL_PACK_BUFFER, 0);
        }
        
    }
    
    private static class Frame {
        
        private final long time;
        private int width;
        private int height;
        private int[] data;

        public Frame(long time, int width, int height) {
            this.time = time;
            this.width = width;
            this.height = height;
        }
        
    }
    
    private class Streaming implements Runnable {

        private final File tmp;
        private final BlockingQueue<Frame> frames;
        
        private boolean running;
        private Thread thread;
        private CountDownLatch finished;
        
        private ByteBuffer buffer;

        public Streaming(File tmp, BlockingQueue<Frame> frames) {
            this.tmp = tmp;
            this.frames = frames;
        }
        
        /**
         * Stops frame writing to temp file. The method waits until all
         * remaining frames are written.
         */
        public void stop() {
            running = false;
            try {
                thread.interrupt();
                finished.await();
            } catch (InterruptedException ex) {
                // not used
            }
        }
        
        @Override
        public void run() {
            thread = Thread.currentThread();
            thread.setName("VideoCapture-Streaming Thread");
            
            running = true;
            finished = new CountDownLatch(1);
            
            try (DataOutputStream out = new DataOutputStream(new FileOutputStream(tmp))) {
                while (running || !frames.isEmpty()) {
                    Frame frame;
                    try {
                        frame = frames.take();
                    } catch (InterruptedException ex) {
                        if (!frames.isEmpty()) {
                            // interrupt can be called before take realizes last frame
                            frame = frames.remove();
                        } else {
                            // end streaming
                            break;
                        }
                    }
                    
                    // ensure buffer size
                    int frameSize = frame.data.length * Buffers.SIZEOF_INT;
                    if (buffer == null || buffer.capacity() < frameSize) {
                        buffer = ByteBuffer.allocate(frame.data.length * 4);
                    }
                    
                    // perform RLE of image data if beneficial
                    boolean rle = true;
                    IntBuffer encoded = buffer.asIntBuffer();
                    for (int i = 0; i < frame.data.length; i++) {
                        int runLength = 1;
                        while (i + 1 < frame.data.length && frame.data[i] == frame.data[i + 1]) {
                            runLength++;
                            i++;
                        }
                        if (encoded.position() < encoded.limit() - 2) {
                            encoded.put(runLength);
                            encoded.put(frame.data[i]);
                        } else {
                            // size of RLE is greater than original data
                            encoded.rewind();
                            encoded.put(frame.data);
                            rle = false;
                            break;
                        }
                    }
                    
                    int encodedLength = encoded.position();
                    encoded.rewind();               
                    
                    // check available disk space
                    long usableSpace = tmp.getUsableSpace();
                    if (usableSpace < 2 * buffer.capacity()) {
                        // fire capture stopped event
                        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
                            @Override
                            public void run() {
                                fireCaptureStopped();
                            }
                        });
                        // end streaming
                        break;
                    }
                    
                    // write frame data
                    out.writeLong(frame.time);
                    out.writeInt(frame.width);
                    out.writeInt(frame.height);
                    out.writeBoolean(rle);
                    out.writeInt(encodedLength);
                    out.write(buffer.array(), buffer.arrayOffset(), encodedLength * Buffers.SIZEOF_INT);
                }
            } catch (IOException ex) {
                log.error("Error streaming video to disk. " + ex.getMessage());
            } finally {
                log.debug("Video written to file " + tmp + " (" + tmp.length() / 1024 / 1024 + " MB)");
                finished.countDown();
            }
        }
        
    }

    private class Encoding implements Runnable {

        private final File file;
        private final File tmp;
        private final int bitrate;
        private Thread thread;

        public Encoding(File file, File tmp, int bitrate) {
            this.file = file;
            this.tmp = tmp;
            this.bitrate = bitrate;
        }

        public boolean cancel() {
            if (thread != null) {
                thread.interrupt();
                return true;
            }
            return false;
        }
        
        @Override
        public void run() {
            thread = Thread.currentThread();
            thread.setName("CA-VideoCapture-Encoding");
            
            // init encoding, i.e., prepare container, coder and converter,
            // and then write container header
            IPacket packet = IPacket.make();
            IContainer container = IContainer.make();
            IStreamCoder coder;
            IConverter converter;
            try {
                container.open(file.getAbsolutePath(), IContainer.Type.WRITE, null);
                
                IStream stream = container.addNewStream(ICodec.ID.CODEC_ID_H264);
                
                coder = stream.getStreamCoder();
                coder.setBitRate(bitrate);
                coder.setWidth(width);
                coder.setHeight(height);
                coder.setPixelType(IPixelFormat.Type.YUV420P);
                coder.setTimeBase(IRational.make(1, FPS));
//                coder.setNumPicturesInGroupOfPictures(30);
		coder.setFlag(IStreamCoder.Flags.FLAG_QSCALE, true);
                coder.open(null, null);
                
                converter = ConverterFactory.createConverter(
                        ConverterFactory.XUGGLER_BGR_24, coder.getPixelType(), width, height);
                
                container.writeHeader();
            } catch (Exception ex) {
                if (ex instanceof UnsupportedOperationException) {
                    log.error("Video stream not supported", ex);
                } else {
                    log.error(ex);
                }
                finishEncoding(true);
                return;
            }
            
            long time = 0;
            BufferedImage lastFrame = null;
            boolean canceled = false;
            try (DataInputStream input = new DataInputStream((new FileInputStream(tmp)))) {
                while (true) {
                    // enable canceling
                    if (Thread.interrupted()) {
                        canceled = true;
                        break;
                    }
                    
                    // read frame from disk
                    long frameTime = input.readLong();
                    int frameWidth = input.readInt();
                    int frameHeight = input.readInt();
                    boolean rle = input.readBoolean();
                    int encodedLength = input.readInt();
                    byte[] frameData = new byte[encodedLength * Buffers.SIZEOF_INT];
                    input.read(frameData);
                    
                    ByteBuffer buffer = ByteBuffer.wrap(frameData);
                    IntBuffer encoded = buffer.asIntBuffer();

                    // decode possibly RLE encoded image
                    IntBuffer decoded;
                    if (rle) {
                        decoded = IntBuffer.allocate(frameWidth * frameHeight);
                        for (int i = 0; i < encodedLength; i += 2) {
                            int runLength = encoded.get();
                            int color = encoded.get();
                            for (int j = 0; j < runLength; j++) {
                                decoded.put(color);
                            }
                        }
                        decoded.rewind();
                    } else {
                        decoded = encoded;
                    }
                    
                    BufferedImage image = new BufferedImage(frameWidth, frameHeight, BufferedImage.TYPE_INT_ARGB);
                    int[] data = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
                    decoded.get(data);
                    
                    // DEBUG
//                    ImageIO.write(image, "png", new File(file.getParentFile(), String.format("%08d.png", (time + frameTime) / 1000000L)));
                    
                    BufferedImage frame = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
                    Graphics g = frame.getGraphics();
                    g.drawImage(image, (width - image.getWidth()) / 2, (height - image.getHeight()) / 2, null);
                    g.dispose();
                    
                    // encode frames at fixed FPS, low FPS (<10) is issue for players
                    if (lastFrame != null) {
                        // encode last frame if necessary
                        long addedTime = 0;
                        while (frameTime - addedTime > FRAME_TIME) {
                            time += FRAME_TIME;
                            addedTime += FRAME_TIME;
                            encodeFrame(container, packet, coder, converter, lastFrame, time);
                        }
                        // encode current frame
                        time += (frameTime - addedTime);
                        encodeFrame(container, packet, coder, converter, frame, time);
                    } else {
                        // encode first frame
                        time += frameTime;
                        encodeFrame(container, packet, coder, converter, frame, time);
                    }
                    
                    lastFrame = frame;
                }
            } catch (EOFException ex) {
                // NOTE: hit when EOF reached, i.e., finished reading
            } catch (IOException ex) {
                log.error("Error reading video from disk", ex);
            } finally {
                // need to write trailer and close here since EOF is indicated
                // using EOFException
                flushFrames(container, packet, coder);
                
                container.writeTrailer();
                
                coder.close();
                container.close();
                
                finishEncoding(canceled);
            }
        }
        
        /**
         * See https://github.com/artclarke/xuggle-xuggler/blob/master/src/com/xuggle/xuggler/Converter.java, line 1079 
         */
        private void flushFrames(IContainer container, IPacket packet,
                IStreamCoder coder) {
            
            while (encodeFrame(container, packet, coder, null, null, -1)) {
                // flush while packet is complete
            }
        }
        
        private boolean encodeFrame(IContainer container, IPacket packet,
                IStreamCoder coder, IConverter converter,
                BufferedImage frame, long time) {
            
            long timestamp = TimeUnit.MICROSECONDS.convert(time, TimeUnit.NANOSECONDS);
            IVideoPicture picture = null; // null picture flushes the coder
            if (frame != null) {
                picture = converter.toPicture(frame, timestamp);
            }
            
            coder.encodeVideo(packet, picture, 0);
            if (packet.isComplete()) {
                container.writePacket(packet);
                return true;
            }
            
            return false;
        }
        
        private void finishEncoding(boolean deleteVideo) {
            encoding = false;
            // clean resources
            cleanUp();
            if (deleteVideo) {
                file.delete();
            }
            // notify listeners
            fireVideoEncodingFinished();
        }
        
        private void fireVideoEncodingFinished() {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (listener != null) {
                    listener.videoEncodingFinished();
                }
            });
        }
    }
    
}
