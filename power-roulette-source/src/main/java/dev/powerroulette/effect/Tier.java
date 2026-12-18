package dev.powerroulette.effect;

/** How strong a power is, or how cruel a curse is. Rarer tiers are stronger. */
public enum Tier {
    MILD(true, "Mildly Helpful", 0x8CFF8C, 40, 1),
    STRONG(true, "Strong", 0x55FFFF, 30, 2),
    EPIC(true, "Epic", 0xC77DFF, 20, 3),
    OVERPOWERED(true, "OVERPOWERED", 0xFFD700, 10, 4),

    BARELY(false, "Barely Noticeable", 0xC8C8C8, 40, 1),
    ANNOYING(false, "Annoying", 0xFFB347, 30, 2),
    BRUTAL(false, "Brutal", 0xFF5555, 20, 3),
    NEARLY_IMPOSSIBLE(false, "Nearly Impossible", 0xB00000, 10, 4);

    public final boolean good;
    public final String label;
    public final int color;
    /** Chance weight when rolling (out of the tiers of the same kind). */
    public final int weight;
    /** 1 (weakest) .. 4 (most extreme). Bigger rank = bigger animation. */
    public final int rank;

    Tier(boolean good, String label, int color, int weight, int rank) {
        this.good = good;
        this.label = label;
        this.color = color;
        this.weight = weight;
        this.rank = rank;
    }
}
