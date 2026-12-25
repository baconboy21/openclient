package com.openclient.compat;

/** 1.8.9's tick events, handed out by OpenClient itself (see OpenClient.onTick and Fx3D). */
public final class TickEvent {
    private TickEvent() {}
    public enum Phase { START, END }
    public static final class ClientTickEvent {
        public final Phase phase;
        public ClientTickEvent(Phase p) { phase = p; }
    }
    public static final class RenderTickEvent {
        public final Phase phase;
        public final float renderTickTime;
        public RenderTickEvent(Phase p, float t) { phase = p; renderTickTime = t; }
    }
}
