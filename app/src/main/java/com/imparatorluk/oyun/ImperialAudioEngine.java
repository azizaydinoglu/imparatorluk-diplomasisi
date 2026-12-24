package com.imparatorluk.oyun;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Epik strateji ses efektleri ve acilip kapanabilen agirbasli imparatorluk muzigi.
 */
public class ImperialAudioEngine {

    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService sfxExecutor = Executors.newFixedThreadPool(2);
    private volatile boolean sfxMuted = false;
    private volatile boolean musicPlaying = false;
    private Thread musicThread = null;

    public boolean isSfxMuted() { return sfxMuted; }
    public boolean isMusicPlaying() { return musicPlaying; }
    public void toggleSfx() { sfxMuted = !sfxMuted; }

    public synchronized void toggleMusic() {
        if (musicPlaying) stopMusic();
        else startMusic();
    }

    public synchronized void startMusic() {
        if (musicPlaying) return;
        musicPlaying = true;
        musicThread = new Thread(new Runnable() {
            @Override
            public void run() {
                // Agirbasli, gorkemli imparatorluk yayli/arp akorlari (A minor / Dorian)
                double[] notes = new double[]{
                        220.00, 261.63, 329.63, 392.00, 329.63, 293.66, 261.63, 246.94,
                        220.00, 293.66, 329.63, 440.00, 392.00, 329.63, 293.66, 220.00
                };
                int noteMs = 360;
                int count = (SAMPLE_RATE * noteMs) / 1000;
                short[] buf = new short[count];

                AudioTrack track = null;
                try {
                    int minBuf = AudioTrack.getMinBufferSize(
                            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                    @SuppressWarnings("deprecation")
                    AudioTrack t = new AudioTrack(
                            AudioManager.STREAM_MUSIC,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            Math.max(minBuf, count * 4),
                            AudioTrack.MODE_STREAM
                    );
                    track = t;
                    track.play();

                    int idx = 0;
                    while (musicPlaying) {
                        double freq = notes[idx % notes.length];
                        idx++;
                        for (int i = 0; i < count; i++) {
                            double env = Math.min(1.0, i / 500.0) * Math.exp(-2.8 * i / count);
                            double val = Math.sin(2.0 * Math.PI * i * freq / SAMPLE_RATE)
                                    + 0.35 * Math.sin(2.0 * Math.PI * i * (freq * 0.5) / SAMPLE_RATE);
                            buf[i] = (short) (val * 2600.0 * env);
                        }
                        track.write(buf, 0, buf.length);
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (track != null) {
                        try { track.stop(); } catch (Throwable ignored) {}
                        try { track.release(); } catch (Throwable ignored) {}
                    }
                }
            }
        });
        musicThread.start();
    }

    public synchronized void stopMusic() {
        musicPlaying = false;
        if (musicThread != null) {
            musicThread.interrupt();
            musicThread = null;
        }
    }

    public void playClick() { playNotes(new double[]{520}, new int[]{45}); }
    public void playOrderSet() { playNotes(new double[]{392, 523.25}, new int[]{55, 85}); }
    public void playLock() { playNotes(new double[]{330, 440, 554.37}, new int[]{65, 65, 130}); }
    public void playWarHorn() { playNotes(new double[]{220, 293.66, 329.63, 440}, new int[]{110, 110, 120, 280}); }
    public void playConquest() { playNotes(new double[]{440, 554.37, 659.25, 880}, new int[]{90, 90, 90, 240}); }
    public void playVictory() {
        playNotes(new double[]{329.63, 440, 554.37, 659.25, 554.37, 880},
                new int[]{100, 100, 100, 150, 100, 340});
    }

    private void playNotes(final double[] freqs, final int[] dursMs) {
        if (sfxMuted) return;
        sfxExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int total = 0;
                    for (int ms : dursMs) total += (SAMPLE_RATE * ms) / 1000;
                    short[] pcm = new short[total];
                    int off = 0;
                    for (int n = 0; n < freqs.length; n++) {
                        int cnt = (SAMPLE_RATE * dursMs[n]) / 1000;
                        double f = freqs[n];
                        for (int i = 0; i < cnt; i++) {
                            double env = Math.min(1.0, i / 120.0) * Math.min(1.0, (cnt - i) / 220.0);
                            pcm[off + i] = (short) (Math.sin(2.0 * Math.PI * i * f / SAMPLE_RATE) * 12500.0 * env);
                        }
                        off += cnt;
                    }
                    @SuppressWarnings("deprecation")
                    AudioTrack track = new AudioTrack(
                            AudioManager.STREAM_MUSIC, SAMPLE_RATE,
                            AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                            pcm.length * 2, AudioTrack.MODE_STATIC);
                    track.write(pcm, 0, pcm.length);
                    track.play();
                    Thread.sleep(Math.max(90, (pcm.length * 1000L) / SAMPLE_RATE + 50));
                    track.stop();
                    track.release();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public void shutdown() {
        stopMusic();
        sfxExecutor.shutdownNow();
    }
}
