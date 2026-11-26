package com.nextai.camera.media;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaRecorder;
import android.util.Log;

import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Streams live microphone PCM16 audio into an AAC-LC MediaCodec off the UI thread.
 * Emits encoded samples incrementally without accumulating raw PCM in RAM.
 */
public final class AudioEncoderLoop {

    private static final String TAG = "AudioEncoderLoop";
    private static final int SAMPLE_RATE = 44100;
    private static final int BIT_RATE = 128000;
    private static final int READ_CHUNK_BYTES = 2048;

    public interface SampleSink {
        void onAudioFormatChanged(MediaFormat audioFormat);
        void onAudioSample(ByteBuffer data, MediaCodec.BufferInfo info);
        void onAudioFinished();
    }

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Object lock = new Object();
    private ExecutorService executor;
    private AudioRecord audioRecord;
    private MediaCodec codec;
    private long startNs;
    private long firstAudioOffsetUs = -1L;
    private long totalPcmSamples;
    private SampleSink sink;

    public boolean start(Context ctx, long recordStartNs, SampleSink sampleSink) {
        this.sink = sampleSink;
        this.startNs = recordStartNs;
        if (!hasMicPermission(ctx)) {
            Log.w(TAG, "RECORD_AUDIO not granted; recording video without audio track");
            finishSink();
            return false;
        }
        if (!initAudioHardware()) {
            releaseHardware();
            finishSink();
            return false;
        }
        running.set(true);
        executor = Executors.newSingleThreadExecutor();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                runEncodeLoop();
            }
        });
        return true;
    }

    public void stopAndAwait(long timeoutMs) {
        running.set(false);
        ExecutorService exec = executor;
        if (exec == null) {
            return;
        }
        exec.shutdown();
        try {
            if (!exec.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) {
                exec.shutdownNow();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            exec.shutdownNow();
        }
        executor = null;
    }

    private boolean hasMicPermission(Context ctx) {
        return ctx != null && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean initAudioHardware() {
        try {
            int minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (minBuf <= 0) {
                Log.w(TAG, "Invalid AudioRecord minBufferSize: " + minBuf);
                return false;
            }
            int[] sources = new int[]{
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.CAMCORDER,
                MediaRecorder.AudioSource.DEFAULT
            };
            for (int i = 0; i < sources.length; i++) {
                try {
                    AudioRecord candidate = new AudioRecord(
                            sources[i],
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            Math.max(minBuf * 4, 16384));
                    if (candidate.getState() == AudioRecord.STATE_INITIALIZED) {
                        audioRecord = candidate;
                        break;
                    }
                    candidate.release();
                } catch (Throwable srcErr) {
                    Log.w(TAG, "AudioSource " + sources[i] + " init failed: " + srcErr.getMessage());
                }
            }
            if (audioRecord == null || audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Log.w(TAG, "AudioRecord failed to initialize");
                return false;
            }
            totalPcmSamples = 0L;
            firstAudioOffsetUs = -1L;
            MediaFormat format = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1);
            format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            format.setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE);
            format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            audioRecord.startRecording();
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Audio hardware init error: " + t.getMessage(), t);
            return false;
        }
    }

    private void runEncodeLoop() {
        byte[] pcmBuf = new byte[READ_CHUNK_BYTES];
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        try {
            while (running.get()) {
                int read = audioRecord.read(pcmBuf, 0, pcmBuf.length);
                if (read > 0) {
                    applyMicGainBoost(pcmBuf, read);
                    queuePcmInput(pcmBuf, read, false);
                }
                drainAudioOutput(info, false);
            }
            queuePcmInput(pcmBuf, 0, true);
            drainAudioOutput(info, true);
        } catch (Throwable t) {
            Log.w(TAG, "Audio encode loop error: " + t.getMessage(), t);
        } finally {
            releaseHardware();
            finishSink();
        }
    }

    private static void applyMicGainBoost(byte[] pcm, int byteCount) {
        for (int i = 0; i + 1 < byteCount; i += 2) {
            short sample = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            int boosted = (int) (sample * 1.65f);
            if (boosted > 32767) boosted = 32767;
            else if (boosted < -32768) boosted = -32768;
            pcm[i] = (byte) (boosted & 0xFF);
            pcm[i + 1] = (byte) ((boosted >> 8) & 0xFF);
        }
    }

    private void queuePcmInput(byte[] pcmBuf, int len, boolean eos) {
        int inIdx = codec.dequeueInputBuffer(10000);
        if (inIdx < 0) {
            return;
        }
        ByteBuffer inBuf = codec.getInputBuffer(inIdx);
        if (firstAudioOffsetUs < 0L) {
            firstAudioOffsetUs = Math.max(0L, (System.nanoTime() - startNs) / 1000L);
        }
        long ptsUs = firstAudioOffsetUs + (totalPcmSamples * 1_000_000L) / SAMPLE_RATE;
        if (eos) {
            codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            return;
        }
        if (inBuf != null && len > 0) {
            inBuf.clear();
            int putLen = Math.min(len, inBuf.remaining());
            inBuf.put(pcmBuf, 0, putLen);
            codec.queueInputBuffer(inIdx, 0, putLen, ptsUs, 0);
            totalPcmSamples += (putLen / 2);
        } else {
            codec.queueInputBuffer(inIdx, 0, 0, ptsUs, 0);
        }
    }

    private void drainAudioOutput(MediaCodec.BufferInfo info, boolean drainEos) {
        long deadlineNs = System.nanoTime() + 1_500_000_000L;
        while (true) {
            int outIdx = codec.dequeueOutputBuffer(info, drainEos ? 10000 : 0);
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (sink != null) sink.onAudioFormatChanged(codec.getOutputFormat());
                continue;
            }
            if (outIdx < 0) {
                if (!drainEos || System.nanoTime() > deadlineNs) break;
                continue;
            }
            emitEncodedAudioBuffer(outIdx, info);
            codec.releaseOutputBuffer(outIdx, false);
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                break;
            }
        }
    }

    private void emitEncodedAudioBuffer(int outIdx, MediaCodec.BufferInfo info) {
        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
            info.size = 0;
        }
        if (info.size <= 0 || sink == null) {
            return;
        }
        ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
        if (outBuf != null) {
            outBuf.position(info.offset);
            outBuf.limit(info.offset + info.size);
            sink.onAudioSample(outBuf, info);
        }
    }

    private void releaseHardware() {
        synchronized (lock) {
            if (audioRecord != null) {
                try { audioRecord.stop(); } catch (Throwable t) { Log.w(TAG, "AudioRecord stop: " + t.getMessage()); }
                try { audioRecord.release(); } catch (Throwable t) { Log.w(TAG, "AudioRecord release: " + t.getMessage()); }
                audioRecord = null;
            }
            if (codec != null) {
                try { codec.stop(); } catch (Throwable t) { Log.w(TAG, "AudioCodec stop: " + t.getMessage()); }
                try { codec.release(); } catch (Throwable t) { Log.w(TAG, "AudioCodec release: " + t.getMessage()); }
                codec = null;
            }
        }
    }

    private void finishSink() {
        if (sink != null) {
            sink.onAudioFinished();
        }
    }
}
