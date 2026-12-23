package dev.aqua.client.spatial.vr;

import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.render.Icon;
import dev.aqua.client.spatial.AirContent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * An app of the home.
 *
 * @param phone set for an app of the Aqua phone, which draws its own icon
 */
public record VrApp(String id, String name, Icon icon, int top, int bottom, Supplier<AirContent> open, @Nullable PhoneApp phone) {}
