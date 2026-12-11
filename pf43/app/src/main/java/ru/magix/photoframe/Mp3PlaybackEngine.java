package ru.magix.photoframe;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Process;

import java.io.FileInputStream;
import java.io.InputStream;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

/**
 * App-owned MP3 decoder. JLayer decodes MP3 frames to PCM; AudioTrack only
 * outputs the PCM samples and does not decode or open the MP3 itself.
 */
public final class Mp3PlaybackEngine {
    public interface Listener {
        void onStarted();
        void onCompleted();
        void onError(Throwable error);
    }

    private volatile boolean running;
    private volatile boolean paused;
    private final Object pauseLock = new Object();
    private volatile int generation;
    private volatile float volume = 1.0f;
    private volatile AudioTrack audioTrack;
    private Thread worker;

    public synchronized boolean isPlaying() {
        return running;
    }

    public void setVolume(float value) {
        volume = Math.max(0.0f, Math.min(1.0f, value));
        AudioTrack track = audioTrack;
        if (track != null) {
            try { track.setStereoVolume(volume, volume); } catch (Throwable ignored) { }
        }
    }

    public synchronized void start(final Context context, final String source,
                                   float initialVolume, final Listener listener) {
        stop();
        paused = false;
        volume = Math.max(0.0f, Math.min(1.0f, initialVolume));
        final int token = ++generation;
        running = true;
        worker = new Thread(new Runnable() {
            public void run() { decodeAndPlay(context.getApplicationContext(), source, listener, token); }
        }, "PhotoFrame-MP3");
        worker.start();
    }

    public void pause() {
        paused = true;
        AudioTrack track = audioTrack;
        if (track != null) {
            try { track.pause(); } catch (Throwable ignored) { }
        }
    }

    public void resume() {
        paused = false;
        AudioTrack track = audioTrack;
        if (track != null) {
            try { track.play(); } catch (Throwable ignored) { }
        }
        synchronized (pauseLock) { pauseLock.notifyAll(); }
    }

    private boolean waitWhilePaused(int token) {
        synchronized (pauseLock) {
            while (paused && running && generation == token) {
                try { pauseLock.wait(); } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return running && generation == token;
    }

    public synchronized void stop() {
        running = false;
        generation++;
        synchronized (pauseLock) { pauseLock.notifyAll(); }
        AudioTrack track = audioTrack;
        if (track != null) {
            try { track.pause(); } catch (Throwable ignored) { }
            try { track.flush(); } catch (Throwable ignored) { }
            try { track.stop(); } catch (Throwable ignored) { }
        }
        worker = null;
    }

    private InputStream open(Context context, String source) throws Exception {
        if (source != null && source.startsWith("content://")) {
            InputStream in = context.getContentResolver().openInputStream(Uri.parse(source));
            if (in == null) throw new java.io.IOException("Не удалось открыть выбранный MP3");
            return in;
        }
        return new FileInputStream(source);
    }

    private void decodeAndPlay(Context context, String source, Listener listener, int token) {
        InputStream input = null;
        Bitstream bitstream = null;
        AudioTrack output = null;
        boolean started = false;
        boolean reachedEof = false;
        Throwable failure = null;
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            input = open(context, source);
            bitstream = new Bitstream(input);
            Decoder decoder = new Decoder();
            int outputRate = -1;
            int outputChannels = -1;
            while (running && generation == token) {
                Header header = bitstream.readFrame();
                if (header == null) { reachedEof = true; break; }
                SampleBuffer samples;
                try {
                    samples = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                } finally {
                    bitstream.closeFrame();
                }
                if (samples == null) continue;
                int rate = samples.getSampleFrequency();
                int channels = samples.getChannelCount();
                short[] pcm = samples.getBuffer();
                int count = samples.getBufferLength();
                if (count <= 0) continue;

                if (output == null || rate != outputRate || channels != outputChannels) {
                    if (output != null) {
                        try { output.stop(); } catch (Throwable ignored) { }
                        try { output.release(); } catch (Throwable ignored) { }
                    }
                    int channelConfig = channels == 1
                            ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
                    int min = AudioTrack.getMinBufferSize(rate, channelConfig,
                            AudioFormat.ENCODING_PCM_16BIT);
                    if (min <= 0) min = count * 4;
                    int bufferSize = Math.max(min, count * 4);
                    output = new AudioTrack(AudioManager.STREAM_MUSIC, rate, channelConfig,
                            AudioFormat.ENCODING_PCM_16BIT, bufferSize, AudioTrack.MODE_STREAM);
                    if (output.getState() != AudioTrack.STATE_INITIALIZED) {
                        throw new java.io.IOException("AudioTrack не удалось инициализировать");
                    }
                    output.setStereoVolume(volume, volume);
                    if (!running || generation != token) { try { output.release(); } catch (Throwable ignored) { } output = null; break; }
                    audioTrack = output;
                    outputRate = rate;
                    outputChannels = channels;
                    if (paused) output.pause(); else output.play();
                }
                if (!started) {
                    started = true;
                    if (listener != null) listener.onStarted();
                }
                int offset = 0;
                while (running && generation == token && offset < count) {
                    if (!waitWhilePaused(token)) break;
                    int written = output.write(pcm, offset, count - offset);
                    if (written < 0) throw new java.io.IOException("Ошибка вывода PCM: " + written);
                    if (written == 0) Thread.yield();
                    else offset += written;
                }
            }
        } catch (Throwable error) {
            if (running && generation == token) failure = error;
        } finally {
            if (generation == token) running = false;
            if (audioTrack == output) audioTrack = null;
            if (output != null) {
                try { output.pause(); } catch (Throwable ignored) { }
                try { output.flush(); } catch (Throwable ignored) { }
                try { output.stop(); } catch (Throwable ignored) { }
                try { output.release(); } catch (Throwable ignored) { }
            }
            if (bitstream != null) try { bitstream.close(); } catch (Throwable ignored) { }
            else if (input != null) try { input.close(); } catch (Throwable ignored) { }
        }
        if (listener != null && generation == token) {
            if (failure != null) listener.onError(failure);
            else if (reachedEof && started) listener.onCompleted();
            else if (reachedEof) listener.onError(new java.io.IOException("В MP3 нет декодируемых кадров"));
        }
    }
}
