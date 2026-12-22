package dev.aqua.client.phone;

/** Entry point ({@code "aqua:phone"}) for Fabric mods that add apps to the Aqua phone. */
@FunctionalInterface
public interface PhoneAddon {
    /** Register apps with {@link PhoneApps#register}. */
    void registerApps();
}
