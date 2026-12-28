package dev.aqua.client.music;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

/** A live MP3 station: read on its own thread, played in your ears, with the title the station sends along. */
public final class RadioStream {
    public enum State { CONNECTING, PLAYING, FAILED, CLOSED }

    private static final int BARS = 24;
    private final String url;
    private volatile State state = State.CONNECTING;
    private volatile String title = "";
    private volatile float gain;
    private volatile InputStream open;
    private volatile long heard;
    private final float[] level = new float[BARS];
    private Sound sound;
    // Decoded samples waiting for the sound engine.
    private final short[] ring = new short[1 << 18];
    private int from, held;
    private boolean started;

    public RadioStream(String url, float volume) {
        this.url = url;
        gain = volume;
        Thread t = new Thread(this::run, "Aqua radio");
        t.setDaemon(true);
        t.start();
    }

    public State state() {
        return state;
    }

    /** What is on, as the station writes it; empty when it says nothing. */
    public String title() {
        return title;
    }

    /** Samples the sound engine has taken so far. */
    public long heard() {
        return heard;
    }

    /** Loudness of the last moments, 0..1, newest last. */
    public float[] levels() {
        synchronized (level) {
            return level.clone();
        }
    }

    public void volume(float v) {
        gain = v;
    }

    public void close() {
        state = State.CLOSED;
        InputStream in = open;
        if (in != null) {
            // Closing can wait for the network, so not on the game's thread.
            Thread t = new Thread(() -> quietly(in), "Aqua radio off");
            t.setDaemon(true);
            t.start();
        }
        synchronized (ring) {
            ring.notifyAll();
        }
    }

    private static void quietly(InputStream in) {
        try {
            in.close();
        } catch (IOException | RuntimeException ignored) {
            // It is gone either way.
        }
    }

    private void run() {
        try {
            HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (radio player)");
            c.setRequestProperty("Icy-MetaData", "1");
            if (c.getResponseCode() != 200) {
                throw new IOException("The station answered " + c.getResponseCode());
            }
            int every = c.getHeaderFieldInt("icy-metaint", 0);
            InputStream in = new BufferedInputStream(c.getInputStream(), 16384);
            open = in;
            decode(every > 0 ? new Titles(in, every) : in);
        } catch (Exception | LinkageError e) {
            if (state != State.CLOSED) {
                dev.aqua.client.AquaClient.LOGGER.info("Radio: {}", e.toString());
                state = State.FAILED;
            }
        } finally {
            InputStream in = open;
            if (in != null) {
                quietly(in);
            }
            if (state == State.PLAYING) {
                state = State.FAILED;
            }
        }
    }

    private void decode(InputStream in) throws Exception {
        Bitstream bits = new Bitstream(in);
        Decoder decoder = new Decoder();
        int rate = 0, channels = 0, bad = 0;
        while (state != State.CLOSED) {
            Header h = bits.readFrame();
            if (h == null) {
                return;
            }
            SampleBuffer b;
            try {
                b = (SampleBuffer) decoder.decodeFrame(h, bits);
                bad = 0;
            } catch (Exception | LinkageError e) {
                // Half a frame at the start is normal when joining a live station.
                bits.closeFrame();
                if (++bad > 60) {
                    throw e;
                }
                continue;
            }
            bits.closeFrame();
            if (rate == 0) {
                rate = b.getSampleFrequency();
                channels = b.getChannelCount();
            }
            if (b.getSampleFrequency() != rate || b.getChannelCount() != channels) {
                continue;
            }
            short[] pcm = b.getBuffer();
            int n = b.getBufferLength();
            synchronized (ring) {
                while (state != State.CLOSED && ring.length - held < n) {
                    // The game is paused or its sound is off: stay live by letting the oldest go.
                    ring.wait(3000);
                    if (ring.length - held < n) {
                        from = from + n & ring.length - 1;
                        held -= n;
                    }
                }
                for (int i = 0; i < n; i++) {
                    ring[from + held + i & ring.length - 1] = pcm[i];
                }
                held += n;
            }
            if (!started && held > rate * channels) {
                started = true;
                AudioFormat f = new AudioFormat(rate, 16, channels, true, false);
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.execute(() -> {
                    if (state != State.CLOSED) {
                        sound = new Sound(f);
                        mc.getSoundManager().play(sound);
                        state = State.PLAYING;
                    }
                });
            }
        }
    }

    /** Takes the station's titles out of the sound: after every {@code every} bytes there is a length and a text. */
    private final class Titles extends FilterInputStream {
        private final int every;
        private int left;

        Titles(InputStream in, int every) {
            super(in);
            this.every = left = every;
        }

        private void text() throws IOException {
            int n = in.read() * 16;
            if (n < 0) {
                throw new IOException("The station has gone");
            }
            if (n > 0) {
                byte[] b = in.readNBytes(n);
                String s = new String(b, StandardCharsets.UTF_8);
                if (s.indexOf('\uFFFD') >= 0) {
                    s = new String(b, StandardCharsets.ISO_8859_1);
                }
                title = title(s);
            }
            left = every;
        }

        @Override
        public int read() throws IOException {
            if (left == 0) {
                text();
            }
            int r = in.read();
            left--;
            return r;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (left == 0) {
                text();
            }
            int r = in.read(b, off, Math.min(len, left));
            if (r > 0) {
                left -= r;
            }
            return r;
        }

        @Override
        public boolean markSupported() {
            return false;
        }
    }

    /** The words between the quotes of StreamTitle='...'; public for the tests. */
    public static String title(String meta) {
        int a = meta.indexOf("StreamTitle='");
        if (a < 0) {
            return "";
        }
        int b = meta.indexOf("';", a + 13);
        String s = (b < 0 ? meta.substring(a + 13) : meta.substring(a + 13, b)).replaceAll("[\\p{Cntrl}\\uFEFF]", "").trim();
        return s.length() > 160 ? s.substring(0, 160) : s;
    }

    private final class Sound extends AbstractSoundInstance implements TickableSoundInstance {
        private final AudioFormat format;

        Sound(AudioFormat format) {
            super(Identifier.of("aqua", "season.bells"), SoundCategory.MASTER, SoundInstance.createRandom());
            this.format = format;
            this.relative = true;
            this.attenuationType = AttenuationType.NONE;
            this.volume = Math.max(0.001f, gain);
        }

        @Override
        public boolean isDone() {
            return state == State.CLOSED || state == State.FAILED;
        }

        @Override
        public void tick() {
            volume = Math.max(0.001f, gain);
        }

        @Override
        public boolean shouldAlwaysPlay() {
            return true;
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier id, boolean repeat) {
            return CompletableFuture.completedFuture(new Feed(format));
        }
    }

    private final class Feed implements AudioStream {
        private final AudioFormat format;

        Feed(AudioFormat format) {
            this.format = format;
        }

        @Override
        public AudioFormat getFormat() {
            return format;
        }

        @Override
        public ByteBuffer read(int size) {
            // Quarter seconds: a change of station is heard soon.
            int n = Math.min(size / 2, (int) format.getSampleRate() * format.getChannels() / 4) & ~1;
            ByteBuffer b = BufferUtils.createByteBuffer(n * 2).order(ByteOrder.nativeOrder());
            double sum = 0;
            synchronized (ring) {
                int have = Math.min(n, held);
                for (int i = 0; i < have; i++) {
                    short s = ring[from + i & ring.length - 1];
                    b.putShort(s);
                    sum += (double) s * s;
                }
                from = from + have & ring.length - 1;
                held -= have;
                heard += have;
                ring.notifyAll();
            }
            while (b.hasRemaining()) {
                b.putShort((short) 0); // a gap in the network is silence, not the end
            }
            b.flip();
            float loud = (float) Math.min(1, Math.sqrt(sum / Math.max(1, n)) / 9000);
            synchronized (level) {
                System.arraycopy(level, 1, level, 0, BARS - 1);
                level[BARS - 1] = loud;
            }
            return b;
        }

        @Override
        public void close() {
        }
    }
}
