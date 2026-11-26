package com.nextai.camera.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Streaming H.264/AAC MP4 recorder that draws watermarked frames straight onto a MediaCodec
 * input Surface and recycles every submitted Bitmap immediately to avoid OOM.
 */
public final class VideoRecorderEngine implements AudioEncoderLoop.SampleSink {

    private static final String TAG = "VideoRecorderEngine";
    private static final int MAX_PENDING_PACKETS = 360;
    private static final int VIDEO_BIT_RATE = 8_000_000;
    private static final int VIDEO_FRAME_RATE = 20;

    public interface CompletionCallback {
        void onRecordingSaved(File mp4File, Bitmap previewThumb, int durationSec);
        void onRecordingFailed(String errorMsg);
    }

    private static final class PendingPacket {
        final boolean isAudio;
        final ByteBuffer data;
        final MediaCodec.BufferInfo info;

        PendingPacket(boolean isAudio, ByteBuffer src, MediaCodec.BufferInfo srcInfo) {
            this.isAudio = isAudio;
            byte[] copy = new byte[srcInfo.size];
            src.get(copy);
            this.data = ByteBuffer.wrap(copy);
            this.info = new MediaCodec.BufferInfo();
            this.info.set(0, copy.length, srcInfo.presentationTimeUs, srcInfo.flags);
        }
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Object muxerLock = new Object();
    private final AtomicBoolean recording = new AtomicBoolean(false);
    private final AtomicBoolean frameBusy = new AtomicBoolean(false);
    private final List<PendingPacket> pendingPackets = new ArrayList<PendingPacket>();
    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    private ExecutorService videoExecutor;
    private AudioEncoderLoop audioLoop;
    private MediaCodec videoCodec;
    private Surface inputSurface;
    private MediaMuxer muxer;

    private File outputFile;
    private int videoWidth;
    private int videoHeight;
    private long startNs;
    private Bitmap firstThumb;

    private MediaFormat pendingVideoFormat;
    private MediaFormat pendingAudioFormat;
    private boolean audioTrackExpected = false;
    private boolean audioTrackDone = false;
    private boolean muxerStarted = false;
    private int videoTrackIdx = -1;
    private int audioTrackIdx = -1;
    private long firstVideoRawPtsUs = -1L;
    private long firstVideoWallOffsetUs = -1L;
    private long lastVideoPtsUs = -1L;
    private long lastAudioPtsUs = -1L;

    public boolean start(Context ctx, File outFile, int rawWidth, int rawHeight) {
        if (recording.get() || ctx == null || outFile == null) {
            return false;
        }
        resetState();
        normalizeDimensions(rawWidth, rawHeight);
        outputFile = outFile;
        startNs = System.nanoTime();
        if (!initVideoPipeline(outFile)) {
            release();
            return false;
        }
        recording.set(true);
        videoExecutor = Executors.newSingleThreadExecutor();
        synchronized (muxerLock) {
            audioTrackExpected = true;
            audioTrackDone = false;
        }
        audioLoop = new AudioEncoderLoop();
        boolean audioStarted = audioLoop.start(ctx, startNs, this);
        if (!audioStarted) {
            synchronized (muxerLock) {
                audioTrackExpected = false;
                audioTrackDone = true;
                tryStartMuxerLocked();
            }
        }
        return true;
    }

    public boolean isRecording() {
        return recording.get();
    }

    public void submitFrame(final Bitmap ownedFrame) {
        if (ownedFrame == null || ownedFrame.isRecycled()) {
            return;
        }
        if (!recording.get() || videoExecutor == null || !frameBusy.compareAndSet(false, true)) {
            safeRecycle(ownedFrame);
            return;
        }
        if (firstThumb == null) {
            firstThumb = createCompactThumb(ownedFrame);
        }
        try {
            videoExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    encodeBitmapFrame(ownedFrame);
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "Frame dispatch dropped: " + t.getMessage());
            safeRecycle(ownedFrame);
            frameBusy.set(false);
        }
    }

    public void stop(final CompletionCallback callback) {
        if (!recording.compareAndSet(true, false)) {
            postFailed(callback, "Recorder was not active");
            return;
        }
        final long elapsedSec = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000_000L);
        final AudioEncoderLoop activeAudio = audioLoop;
        final ExecutorService stopWorker = Executors.newSingleThreadExecutor();
        stopWorker.execute(new Runnable() {
            @Override
            public void run() {
                finalizeRecording(activeAudio, (int) elapsedSec, callback);
                stopWorker.shutdown();
            }
        });
    }

    public void release() {
        recording.set(false);
        if (audioLoop != null) {
            audioLoop.stopAndAwait(1000);
            audioLoop = null;
        }
        shutdownVideoExecutor(1000);
        releaseMuxerAndCodecs();
        safeRecycle(firstThumb);
        firstThumb = null;
    }

    @Override
    public void onAudioFormatChanged(MediaFormat audioFormat) {
        synchronized (muxerLock) {
            pendingAudioFormat = audioFormat;
            tryStartMuxerLocked();
        }
    }

    @Override
    public void onAudioSample(ByteBuffer data, MediaCodec.BufferInfo info) {
        synchronized (muxerLock) {
            writeOrQueueSampleLocked(true, data, info);
        }
    }

    @Override
    public void onAudioFinished() {
        synchronized (muxerLock) {
            audioTrackDone = true;
            tryStartMuxerLocked();
        }
    }

    private boolean initVideoPipeline(File outFile) {
        try {
            if (outFile.getParentFile() != null && !outFile.getParentFile().exists()) {
                outFile.getParentFile().mkdirs();
            }
            MediaFormat format = MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC, videoWidth, videoHeight);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            format.setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BIT_RATE);
            format.setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FRAME_RATE);
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

            videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            videoCodec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            inputSurface = videoCodec.createInputSurface();
            videoCodec.start();
            muxer = new MediaMuxer(outFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "initVideoPipeline failed: " + t.getMessage(), t);
            return false;
        }
    }

    private void encodeBitmapFrame(Bitmap ownedFrame) {
        try {
            if (inputSurface != null && !ownedFrame.isRecycled()) {
                Canvas c = inputSurface.lockCanvas(null);
                try {
                    c.drawBitmap(ownedFrame, null, new Rect(0, 0, videoWidth, videoHeight), drawPaint);
                } finally {
                    inputSurface.unlockCanvasAndPost(c);
                }
                drainVideoOutput(false);
            }
        } catch (Throwable t) {
            Log.w(TAG, "encodeBitmapFrame warning: " + t.getMessage());
        } finally {
            safeRecycle(ownedFrame);
            frameBusy.set(false);
        }
    }

    private void finalizeRecording(AudioEncoderLoop activeAudio, int durationSec, CompletionCallback callback) {
        if (activeAudio != null) {
            activeAudio.stopAndAwait(2500);
        }
        drainRemainingVideo();
        synchronized (muxerLock) {
            audioTrackDone = true;
            tryStartMuxerLocked();
        }
        releaseMuxerAndCodecs();
        File saved = outputFile;
        Bitmap thumb = firstThumb;
        firstThumb = null;
        if (saved != null && saved.exists() && saved.length() > 0) {
            postSuccess(callback, saved, thumb, durationSec);
        } else {
            safeRecycle(thumb);
            postFailed(callback, "Recorded MP4 file is empty");
        }
    }

    private void drainRemainingVideo() {
        ExecutorService exec = videoExecutor;
        if (exec != null) {
            exec.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (videoCodec != null) {
                            videoCodec.signalEndOfInputStream();
                            drainVideoOutput(true);
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "signalEndOfInputStream warning: " + t.getMessage());
                    }
                }
            });
            shutdownVideoExecutor(3000);
        }
    }

    private void drainVideoOutput(boolean drainEos) {
        if (videoCodec == null) {
            return;
        }
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        long deadlineNs = System.nanoTime() + 2_000_000_000L;
        while (true) {
            int outIdx = videoCodec.dequeueOutputBuffer(info, drainEos ? 10000 : 0);
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized (muxerLock) {
                    pendingVideoFormat = videoCodec.getOutputFormat();
                    tryStartMuxerLocked();
                }
                continue;
            }
            if (outIdx < 0) {
                if (!drainEos || System.nanoTime() > deadlineNs) break;
                continue;
            }
            emitVideoBuffer(outIdx, info);
            videoCodec.releaseOutputBuffer(outIdx, false);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
        }
    }

    private void emitVideoBuffer(int outIdx, MediaCodec.BufferInfo info) {
        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
            info.size = 0;
        }
        if (info.size <= 0) {
            return;
        }
        ByteBuffer outBuf = videoCodec.getOutputBuffer(outIdx);
        if (outBuf == null) {
            return;
        }
        if (firstVideoRawPtsUs < 0L) {
            firstVideoRawPtsUs = info.presentationTimeUs;
            firstVideoWallOffsetUs = Math.max(0L, (System.nanoTime() - startNs) / 1000L);
        }
        info.presentationTimeUs = firstVideoWallOffsetUs + Math.max(0L, info.presentationTimeUs - firstVideoRawPtsUs);
        outBuf.position(info.offset);
        outBuf.limit(info.offset + info.size);
        synchronized (muxerLock) {
            writeOrQueueSampleLocked(false, outBuf, info);
        }
    }

    private void writeOrQueueSampleLocked(boolean isAudio, ByteBuffer src, MediaCodec.BufferInfo info) {
        if (muxerStarted && muxer != null) {
            writeSampleLocked(isAudio, src, info);
            return;
        }
        if (pendingPackets.size() < MAX_PENDING_PACKETS) {
            pendingPackets.add(new PendingPacket(isAudio, src, info));
        }
    }

    private void tryStartMuxerLocked() {
        if (muxerStarted || muxer == null || pendingVideoFormat == null) {
            return;
        }
        if (audioTrackExpected && pendingAudioFormat == null && !audioTrackDone) {
            return;
        }
        videoTrackIdx = muxer.addTrack(pendingVideoFormat);
        if (pendingAudioFormat != null) {
            audioTrackIdx = muxer.addTrack(pendingAudioFormat);
        }
        muxer.start();
        muxerStarted = true;
        for (PendingPacket pkt : pendingPackets) {
            writeSampleLocked(pkt.isAudio, pkt.data, pkt.info);
        }
        pendingPackets.clear();
    }

    private void writeSampleLocked(boolean isAudio, ByteBuffer data, MediaCodec.BufferInfo info) {
        int trackIdx = isAudio ? audioTrackIdx : videoTrackIdx;
        if (trackIdx < 0) {
            return;
        }
        if (isAudio) {
            if (info.presentationTimeUs <= lastAudioPtsUs) info.presentationTimeUs = lastAudioPtsUs + 1;
            lastAudioPtsUs = info.presentationTimeUs;
        } else {
            if (info.presentationTimeUs <= lastVideoPtsUs) info.presentationTimeUs = lastVideoPtsUs + 1;
            lastVideoPtsUs = info.presentationTimeUs;
        }
        try {
            muxer.writeSampleData(trackIdx, data, info);
        } catch (Throwable t) {
            Log.w(TAG, "writeSampleData failed (audio=" + isAudio + "): " + t.getMessage());
        }
    }

    private void releaseMuxerAndCodecs() {
        synchronized (muxerLock) {
            pendingPackets.clear();
            if (muxer != null) {
                try {
                    if (muxerStarted) muxer.stop();
                } catch (Throwable t) {
                    Log.w(TAG, "muxer.stop warning: " + t.getMessage());
                }
                try { muxer.release(); } catch (Throwable t) { Log.w(TAG, "muxer.release warning: " + t.getMessage()); }
                muxer = null;
                muxerStarted = false;
            }
        }
        if (videoCodec != null) {
            try { videoCodec.stop(); } catch (Throwable t) { Log.w(TAG, "videoCodec.stop warning: " + t.getMessage()); }
            try { videoCodec.release(); } catch (Throwable t) { Log.w(TAG, "videoCodec.release warning: " + t.getMessage()); }
            videoCodec = null;
        }
        if (inputSurface != null) {
            try { inputSurface.release(); } catch (Throwable t) { Log.w(TAG, "inputSurface.release warning: " + t.getMessage()); }
            inputSurface = null;
        }
    }

    private void shutdownVideoExecutor(long timeoutMs) {
        ExecutorService exec = videoExecutor;
        videoExecutor = null;
        if (exec == null) return;
        exec.shutdown();
        try {
            if (!exec.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) {
                exec.shutdownNow();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            exec.shutdownNow();
        }
    }

    private void normalizeDimensions(int rawW, int rawH) {
        int w = Math.max(320, rawW);
        int h = Math.max(320, rawH);
        int maxDim = Math.max(w, h);
        if (maxDim > 1280) {
            float scale = 1280f / maxDim;
            w = Math.round(w * scale);
            h = Math.round(h * scale);
        }
        videoWidth = Math.max(240, (w / 16) * 16);
        videoHeight = Math.max(240, (h / 16) * 16);
    }

    private Bitmap createCompactThumb(Bitmap src) {
        try {
            int maxW = Math.min(480, Math.max(1, src.getWidth()));
            float ratio = maxW / (float) Math.max(1, src.getWidth());
            int thH = Math.max(1, Math.round(src.getHeight() * ratio));
            Bitmap scaled = Bitmap.createScaledBitmap(src, maxW, thH, true);
            Bitmap rgb565 = scaled.copy(Bitmap.Config.RGB_565, false);
            if (scaled != src && scaled != rgb565) {
                scaled.recycle();
            }
            return rgb565;
        } catch (Throwable t) {
            Log.w(TAG, "Thumbnail creation warning: " + t.getMessage());
            return null;
        }
    }

    private void resetState() {
        pendingVideoFormat = null;
        pendingAudioFormat = null;
        audioTrackExpected = false;
        audioTrackDone = false;
        muxerStarted = false;
        videoTrackIdx = -1;
        audioTrackIdx = -1;
        firstVideoRawPtsUs = -1L;
        firstVideoWallOffsetUs = -1L;
        lastVideoPtsUs = -1L;
        lastAudioPtsUs = -1L;
        safeRecycle(firstThumb);
        firstThumb = null;
        synchronized (muxerLock) {
            pendingPackets.clear();
        }
    }

    private void postSuccess(final CompletionCallback cb, final File mp4, final Bitmap thumb, final int durSec) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (cb != null) cb.onRecordingSaved(mp4, thumb, durSec);
            }
        });
    }

    private void postFailed(final CompletionCallback cb, final String msg) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (cb != null) cb.onRecordingFailed(msg);
            }
        });
    }

    private static void safeRecycle(Bitmap bmp) {
        if (bmp != null && !bmp.isRecycled()) {
            bmp.recycle();
        }
    }
}
