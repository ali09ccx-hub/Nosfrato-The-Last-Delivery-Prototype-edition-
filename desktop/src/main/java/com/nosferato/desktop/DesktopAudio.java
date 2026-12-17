package com.nosferato.desktop;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Procedural Gothic Horror Audio & SFX Mixer for Windows / Linux / macOS.
 * Uses pure wind, stone draft, water drips, chest heartbeat, and realistic SFX —
 * zero entertainment/tarab music or musical instruments.
 */
public final class DesktopAudio {

    public enum Sfx {
        MENU_CLICK,
        DOOR_CREAK,
        DOOR_SLAM,
        LOCK_RATTLE,
        PICKUP,
        PEBBLE_TOSS,
        STEP,
        TRANQ_SHOOT,
        NOSFERATU_VAMPIRE_SCREAM,
        CREATURE_SPOT_SCREAM,
        CAPTURE_THUD,
        ESCAPE_WHOOSH
    }

    private static final int SAMPLE_RATE = 22050;
    private static final class Voice {
        final short[] pcm;
        int pos = 0;
        final float gain;
        Voice(short[] pcm, float gain) { this.pcm = pcm; this.gain = gain; }
    }

    private final Map<Sfx, short[]> clips = new EnumMap<>(Sfx.class);
    private final CopyOnWriteArrayList<Voice> activeVoices = new CopyOnWriteArrayList<>();

    public volatile boolean ambianceEnabled = false;
    public volatile boolean muted = false;
    public volatile boolean setupConfirmed = false;
    public volatile boolean inChase = false;
    public volatile boolean released = false;

    private Thread audioThread;

    public DesktopAudio() {
        for (Sfx s : Sfx.values()) {
            clips.put(s, synthesize(s));
        }
        startStream();
    }

    public void play(Sfx sfx, float gain) {
        if (released || muted) return;
        short[] pcm = clips.get(sfx);
        if (pcm != null && pcm.length > 0) {
            if (activeVoices.size() > 10) {
                activeVoices.remove(0);
            }
            activeVoices.add(new Voice(pcm, gain));
        }
    }

    public void shutdown() {
        released = true;
        if (audioThread != null) {
            audioThread.interrupt();
        }
    }

    private void startStream() {
        audioThread = new Thread(() -> {
            SourceDataLine line = null;
            try {
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
                line = AudioSystem.getSourceDataLine(format);
                line.open(format, 4096);
                line.start();

                byte[] buf = new byte[1024 * 2];
                long rng = 19220304L;
                float lpWind = 0f;
                float lpSub = 0f;
                float heartPh = 0f;
                float lubPh = 0f;
                double t = 0.0;
                double dt = 1.0 / SAMPLE_RATE;

                while (!released && !Thread.currentThread().isInterrupted()) {
                    boolean playAmb = !muted && setupConfirmed && ambianceEnabled;
                    for (int i = 0; i < 1024; i++) {
                        rng = rng * 6364136223846793005L + 1L;
                        float white = ((int) (rng >> 32)) / (float) Integer.MAX_VALUE;
                        lpWind = lpWind * 0.96f + white * 0.04f;
                        lpSub = lpSub * 0.992f + white * 0.008f;

                        float mix = 0f;
                        if (playAmb) {
                            float gust = 0.55f + 0.45f * (float) Math.sin(t * 0.72);
                            mix += (lpWind * 0.40f + lpSub * 1.4f) * gust * 0.35f;
                            if (inChase) {
                                heartPh += 1.85f * (float) dt;
                                if (heartPh >= 1f) heartPh -= 1f;
                                float lub = (heartPh < 0.16f) ? (float) Math.exp(-heartPh * 24f) : 0f;
                                lubPh += 46f * (float) dt;
                                if (lubPh >= 1f) lubPh -= 1f;
                                mix += (float) Math.sin(2 * Math.PI * lubPh) * lub * 0.42f;
                            }
                        }

                        for (Voice v : activeVoices) {
                            if (v.pos < v.pcm.length) {
                                mix += (v.pcm[v.pos++] / 32767f) * v.gain * 0.85f;
                            }
                        }
                        activeVoices.removeIf(v -> v.pos >= v.pcm.length);

                        float clipped = mix / (1f + Math.abs(mix) * 0.6f);
                        short s = (short) Math.max(-32000, Math.min(32000, (int) (clipped * 32767f)));
                        buf[i * 2] = (byte) (s & 0xFF);
                        buf[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                        t += dt;
                    }
                    line.write(buf, 0, buf.length);
                }
            } catch (Throwable ignored) {
                // Headless CI / environments without sound hardware safely ignore audio device errors
            } finally {
                if (line != null) {
                    try {
                        line.drain();
                        line.stop();
                        line.close();
                    } catch (Throwable ignored) {}
                }
            }
        }, "nosferato-desktop-audio");
        audioThread.setDaemon(true);
        audioThread.start();
    }

    private static short[] synthesize(Sfx sfx) {
        float dur = switch (sfx) {
            case MENU_CLICK -> 0.09f;
            case STEP -> 0.15f;
            case PEBBLE_TOSS -> 0.28f;
            case PICKUP -> 0.22f;
            case TRANQ_SHOOT -> 0.30f;
            case LOCK_RATTLE -> 0.36f;
            case DOOR_SLAM -> 0.58f;
            case DOOR_CREAK -> 0.92f;
            case CAPTURE_THUD -> 0.72f;
            case CREATURE_SPOT_SCREAM -> 0.95f;
            case NOSFERATU_VAMPIRE_SCREAM -> 1.32f;
            case ESCAPE_WHOOSH -> 1.15f;
        };
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(sfx.ordinal() * 997L + 17L);
        float lp = 0f;
        float ph = 0f;
        float ph2 = 0f;
        for (int i = 0; i < n; i++) {
            float t = i / (float) SAMPLE_RATE;
            float u = t / dur;
            float noise = rng.nextFloat() * 2f - 1f;
            lp = lp * 0.88f + noise * 0.12f;
            float sample = switch (sfx) {
                case MENU_CLICK -> (float) Math.sin(2 * Math.PI * 320 * t) * (float) Math.exp(-t * 40f) * 0.45f;
                case STEP -> ((float) Math.sin(2 * Math.PI * 72 * t) * 0.42f + lp * 0.35f) * (float) Math.exp(-t * 25f);
                case PEBBLE_TOSS -> ((float) Math.sin(2 * Math.PI * (320 - t * 240) * t) * 0.30f + lp * 0.45f) * (float) Math.exp(-t * 14f);
                case PICKUP -> ((float) Math.sin(2 * Math.PI * 420 * t) * 0.25f + lp * 0.28f) * (float) Math.exp(-t * 16f);
                case TRANQ_SHOOT -> (lp * 0.65f + (float) Math.sin(2 * Math.PI * 190 * t) * 0.25f) * (float) Math.exp(-t * 18f);
                case LOCK_RATTLE -> (float) Math.sin(2 * Math.PI * 220 * t) * (float) Math.exp(-t * 16f) * (0.5f + 0.5f * (float) Math.sin(t * 60f));
                case DOOR_SLAM -> ((float) Math.sin(2 * Math.PI * 48 * t) * 0.72f + lp * 0.55f) * (float) Math.exp(-t * 8.5f);
                case DOOR_CREAK -> {
                    float f = 140f + 50f * (float) Math.sin(t * 9f);
                    ph += f / SAMPLE_RATE;
                    if (ph >= 1f) ph -= 1f;
                    yield ((ph * 2f - 1f) * 0.45f + lp * 0.35f) * (float) Math.sin(Math.PI * u);
                }
                case CAPTURE_THUD -> ((float) Math.sin(2 * Math.PI * 52 * t) * 0.68f + lp * 0.45f) * (float) Math.exp(-t * 6.5f);
                case CREATURE_SPOT_SCREAM -> {
                    float f = 320f - u * 110f + 16f * (float) Math.sin(t * 32f);
                    ph += f / SAMPLE_RATE;
                    if (ph >= 1f) ph -= 1f;
                    yield ((ph * 2f - 1f) * 0.42f + lp * 0.52f) * (float) Math.sin(Math.PI * u);
                }
                case NOSFERATU_VAMPIRE_SCREAM -> {
                    float vib = (float) Math.sin(t * 38f) * 28f;
                    float pitch = 510f - u * 165f + (float) Math.exp(-t * 14f) * 180f + vib;
                    ph += pitch / SAMPLE_RATE;
                    ph2 += (pitch * 1.48f) / SAMPLE_RATE;
                    if (ph >= 1f) ph -= 1f;
                    if (ph2 >= 1f) ph2 -= 1f;
                    float shriek = (ph * 2f - 1f) * 0.46f + (float) Math.sin(2 * Math.PI * ph2) * 0.24f + lp * 0.38f;
                    yield shriek * (float) Math.sin(Math.PI * u) * 0.92f;
                }
                case ESCAPE_WHOOSH -> lp * (float) Math.sin(Math.PI * u) * 0.75f;
            };
            float edge = Math.min(1f, i / (SAMPLE_RATE * 0.012f)) * Math.min(1f, (n - 1 - i) / (SAMPLE_RATE * 0.018f));
            out[i] = (short) Math.max(-32000, Math.min(32000, (int) (sample * edge * 24000f)));
        }
        return out;
    }
}
