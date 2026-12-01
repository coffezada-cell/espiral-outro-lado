package dev.espiral.arsenal.client;

import java.util.Set;

public final class ClientPowerState {
    private static Set<String> powers = Set.of();
    private ClientPowerState() {}
    public static void update(Set<String> ids) { powers = Set.copyOf(ids); }
    public static void clear() { powers = Set.of(); }
    public static boolean has(String id) { return powers.contains(id); }
}
