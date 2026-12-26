package dev.herovr.suit;

/**
 * How a mechanical suit gets onto you, and when each piece does. Both sides use the same times: the client draws by
 * them and the server makes the noise. Going away is the same thing backwards, a bit quicker.
 */
public enum MechMode {
    /** Flies in whole, lands in front of you with its back open and waits. These times are for closing around you. */
    SENTRY(16, Way.SENTRY),
    /** A case that unfolds from your chest. */
    CASE(58, Way.CASE),
    /** Every piece comes flying by itself. */
    PARTS(82, Way.PARTS),
    /** Grows out of the middle of your chest, pixel by pixel. */
    NANO(56, Way.CHEST),
    /** Something alive, creeping up from your feet in drips. */
    SYMBIOTE(64, Way.CREEP),
    /** Huge pieces fall out of the sky, and you grow into them. */
    TITAN(100, Way.DROP),
    /** It was there all along, only not to be seen. */
    PHANTOM(36, Way.FLICKER),
    /** Lava rising up your legs and setting hard. */
    MAGMA(56, Way.RISE),
    /** A bolt from the sky, and it's burnt on from the head down. */
    STORM(28, Way.STRIKE),
    /** Grows in crystals. */
    CRYSTAL(54, Way.GROW),
    /** Spun from your hands inwards. */
    WEAVER(56, Way.SPIN),
    /** The plates circle you, then fall into place one after the other. */
    RONIN(62, Way.ORBIT);

    /** The last ones are all pixels, in different orders (client/mech/Shell). */
    public enum Way { SENTRY, CASE, PARTS, DROP, ORBIT, CHEST, CREEP, FLICKER, RISE, STRIKE, GROW, SPIN;
        public boolean pixels() { return ordinal() >= CHEST.ordinal(); }
        public boolean flies() { return this == PARTS || this == DROP || this == ORBIT; }
    }

    /** Ticks until it's all on. */
    public final int total;
    public final Way way;

    MechMode(int total, Way way) { this.total = total; this.way = way; }

    public int downTotal() { return Math.round(total * 0.7f); }

    public enum Part { HEAD, BODY, ARM_R, ARM_L, LEG_R, LEG_L }

    /** In the order they arrive as flying parts. Middles are in skin pixels from where the body part turns, +Y down. */
    public enum Piece {
        BOOT_R(Part.LEG_R, 0, 9, 0, 32), BOOT_L(Part.LEG_L, 0, 9, 0, 32), THIGH_R(Part.LEG_R, 0, 3, 0, 23), THIGH_L(Part.LEG_L, 0, 3, 0, 23),
        GAUNTLET_R(Part.ARM_R, -1, 7, 0, 28), GAUNTLET_L(Part.ARM_L, 1, 7, 0, 28), SHOULDER_R(Part.ARM_R, -1, 1, 0, 20), SHOULDER_L(Part.ARM_L, 1, 1, 0, 20),
        BACKPLATE(Part.BODY, 0, 6, 1, 16), CHEST(Part.BODY, 0, 6, -1, 12), HELMET(Part.HEAD, 0, -4, 1, 38), MASK(Part.HEAD, 0, -4, -4, 48);

        public final Part part;
        public final float x, y, z;
        private final int unfolds;

        Piece(Part part, float x, float y, float z, int unfolds) {
            this.part = part;
            this.x = x;
            this.y = y;
            this.z = z;
            this.unfolds = unfolds;
        }

        public boolean arm() { return part == Part.ARM_R || part == Part.ARM_L; }
    }

    private int starts(Piece q) { return switch (way) { case PARTS -> 3 + q.ordinal() * 5; case DROP -> 6 + q.ordinal() * 6; case CASE -> q.unfolds; default -> 0; }; }
    private int takes(Piece q) { return switch (way) { case PARTS -> 22; case DROP -> 18; case CASE -> 9; case ORBIT -> 36 + q.ordinal() * 2; default -> total; }; }

    /** 0 = not here yet, 1 = on. t: ticks since the start. */
    public float amount(Piece q, float t) { return Math.clamp((t - starts(q)) / takes(q), 0f, 1f); }
    /** The tick it locks on. */
    public int locks(Piece q) { return starts(q) + takes(q); }
}
