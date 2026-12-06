package gt6ce.scan;

import net.minecraft.network.chat.Component;

/** gt6scan ScanMode, mapped onto GT6CE block kinds instead of ore-dictionary prefixes. */
public enum ScanMode {
    NONE,
    LARGE,
    SMALL,
    DENSE,
    BEDROCK,
    FLUID_BEDROCK,
    ROCK,
    FLUID;

    public ScanMode next() {
        ScanMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public Component label() {
        return Component.translatable("gt6cescan.mode." + name().toLowerCase());
    }

    public boolean scansBlockEntities() {
        return this == ROCK || this == FLUID_BEDROCK;
    }
}
