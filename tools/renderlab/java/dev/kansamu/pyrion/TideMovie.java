package dev.kansamu.pyrion;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;

/** One capture per rendered movie frame. Call n supplies the picture at n/60 seconds. */
final class TideMovie implements AutoCloseable {
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private final byte[] rgba = new byte[WIDTH * HEIGHT * Integer.BYTES];
    private final IntBuffer words = ByteBuffer.wrap(rgba).order(ByteOrder.nativeOrder()).asIntBuffer();
    private final Process encoder;
    private final OutputStream pipe;
    private int frame;
    private boolean closed;

    TideMovie(Minecraft mc, Path targetMp4) throws IOException {
        target(mc);
        String ffmpeg = System.getProperty("pyrion.ffmpeg");
        if (ffmpeg == null || ffmpeg.isBlank()) throw new IOException("Missing -Dpyrion.ffmpeg=<executable>");
        Path output = targetMp4.toAbsolutePath().normalize();
        Files.createDirectories(output.getParent());
        encoder = new ProcessBuilder(ffmpeg, "-hide_banner", "-loglevel", "error", "-nostdin", "-y",
                "-f", "rawvideo", "-pixel_format", "rgba", "-video_size", WIDTH + "x" + HEIGHT,
                "-framerate", "60", "-i", "pipe:0", "-an",
                "-vf", "scale=1280:720:flags=lanczos:out_color_matrix=bt709:out_range=tv",
                "-c:v", "libx264", "-preset", "medium", "-crf", "15", "-pix_fmt", "yuv420p",
                "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709",
                "-movflags", "+faststart", "-f", "mp4", output.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
        pipe = encoder.getOutputStream();
    }

    private static RenderTarget target(Minecraft mc) throws IOException {
        RenderTarget target = mc.getMainRenderTarget();
        if (target.width != WIDTH || target.height != HEIGHT) {
            throw new IOException("Expected 1920x1080 main target, got " + target.width + "x" + target.height);
        }
        return target;
    }

    void capture(Minecraft mc) throws IOException {
        if (closed) throw new IOException("Movie already closed");
        try {
            if (!RenderSystem.isOnRenderThread()) throw new IOException("Capture requires the render thread");
            if (!encoder.isAlive()) throw new IOException("FFmpeg exited with code " + encoder.exitValue());
            readFrame(target(mc));
            // Synchronous backpressure. No queue, wall-clock sampling or skipped frames.
            pipe.write(rgba);
            frame++;
        } catch (IOException | RuntimeException e) {
            IOException failure = new IOException("Failed to capture movie frame " + frame, e);
            try {
                close();
            } catch (IOException finish) {
                failure.addSuppressed(finish);
            }
            throw failure;
        }
    }

    private void readFrame(RenderTarget target) {
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int packBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
        int skipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
        int skipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
        try {
            if (packBuffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            RenderSystem.pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            RenderSystem.pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            RenderSystem.pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            // 1.21.1 already flips Y. Native-order int round-trip preserves the RGBA bytes.
            try (NativeImage image = Screenshot.takeScreenshot(target)) {
                words.clear();
                words.put(image.getPixelsRGBA());
            }
        } finally {
            RenderSystem.bindTexture(texture);
            RenderSystem.pixelStore(GL11.GL_PACK_ALIGNMENT, alignment);
            RenderSystem.pixelStore(GL11.GL_PACK_ROW_LENGTH, rowLength);
            RenderSystem.pixelStore(GL11.GL_PACK_SKIP_ROWS, skipRows);
            RenderSystem.pixelStore(GL11.GL_PACK_SKIP_PIXELS, skipPixels);
            if (packBuffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer);
        }
    }

    @Override
    public void close() throws IOException {
        if (closed) return;
        closed = true;
        try {
            pipe.close(); // EOF drains the encoder and lets the muxer finalize the MP4.
            if (!encoder.waitFor(120, TimeUnit.SECONDS)) {
                throw new IOException("FFmpeg timed out after " + frame + " frames");
            }
            if (encoder.exitValue() != 0 || frame == 0) {
                throw new IOException("FFmpeg exit " + encoder.exitValue() + " after " + frame + " frames");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while finalizing the MP4", e);
        } finally {
            if (encoder.isAlive()) encoder.destroyForcibly();
        }
    }
}
