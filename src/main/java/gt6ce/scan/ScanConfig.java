package gt6ce.scan;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Same knobs as gt6scan's scanner.cfg. Energy is EU, the type GT6CE battery boxes charge. */
public final class ScanConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue CONSUME_ENERGY;
    private static final ModConfigSpec.IntValue STORAGE_MULTIPLIER;
    private static final ModConfigSpec.IntValue CONSUMPTION_RATE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Scanner energy. Set consume_energy to false to match an invalid gt6scan energy type.");
        CONSUME_ENERGY = builder.define("consume_energy", true);
        STORAGE_MULTIPLIER = builder.comment("Capacity = tier voltage * this value.")
                .defineInRange("storage_multiplier", 8000, 1, 1_000_000);
        CONSUMPTION_RATE = builder.comment("EU spent per scan = this value * tier voltage.")
                .defineInRange("consumption_rate", 50, 0, 1_000_000);
        SPEC = builder.build();
    }

    private ScanConfig() {}

    public static boolean consumeEnergy() {
        return !SPEC.isLoaded() || CONSUME_ENERGY.get();
    }

    public static int storageMultiplier() {
        return SPEC.isLoaded() ? STORAGE_MULTIPLIER.get() : 8000;
    }

    public static int consumptionRate() {
        return SPEC.isLoaded() ? CONSUMPTION_RATE.get() : 50;
    }
}
