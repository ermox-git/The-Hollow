package com.cart3r.slendymc.client;

public final class ClientFogState {
    private static volatile boolean active;
    public static boolean isActive() { return active; }
    public static void setActive(boolean value) { active = value; }
    private ClientFogState() {}
}
