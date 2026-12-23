package dev.aqua.client.social.audio;

/** Where the microphone's sound comes from. All calls are made on the voice thread. */
public interface AudioInput extends AutoCloseable {
    /** Reads one frame of {@link VoiceCodec#FRAME} samples if a whole one is there. */
    boolean read(short[] frame);

    @Override
    void close();

    interface Factory {
        /** Opens a microphone by name (empty = the system's choice). Throws with a text for the player if there is none. */
        AudioInput open(String device) throws java.io.IOException;
    }
}
