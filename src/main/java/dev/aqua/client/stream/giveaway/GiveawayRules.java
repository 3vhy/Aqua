package dev.aqua.client.stream.giveaway;

import dev.aqua.client.stream.chat.ChatMessage;

import java.util.List;

/** Who may join, and with which words. */
public interface GiveawayRules {
    List<String> keywords();

    boolean allows(ChatMessage m, Giveaway g);
}
