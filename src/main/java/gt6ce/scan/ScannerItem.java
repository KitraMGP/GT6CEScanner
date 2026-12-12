package gt6ce.scan;

import gregtech.api.energy.GTVoltageTiers;
import gregtech.content.data.GregTechTags;
import gregtech.engine.energy.item.IItemEnergy;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredItem;

/** MV–IV prospecting tools. Shift-use cycles the mode; use scans and opens the map. */
public final class ScannerItem extends Item implements IItemEnergy {
    private static final String ENERGY = "Energy";
    private static final String MODE = "mode";
    private static final String MODE_REV = "mode_rev";
    private static final int MODE_REV_CURRENT = 2;

    public static final DeferredItem<ScannerItem> MV = register("scanner_mv", 2);
    public static final DeferredItem<ScannerItem> HV = register("scanner_hv", 3);
    public static final DeferredItem<ScannerItem> EV = register("scanner_ev", 4);
    public static final DeferredItem<ScannerItem> IV = register("scanner_iv", 5);

    private final int tier;

    public ScannerItem(Properties properties, int tier) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    private static DeferredItem<ScannerItem> register(String id, int tier) {
        return GT6CEScan.ITEMS.register(id, () -> new ScannerItem(new Properties(), tier));
    }

    public int tier() {
        return tier;
    }

    public long voltage() {
        return GTVoltageTiers.tierVoltage(tier);
    }

    /** gt6scan set the window to {@code tier * 2 - 1} chunks, centered on the player. */
    public int chunkSize() {
        return tier * 2 - 1;
    }

    public long capacity() {
        return voltage() * ScanConfig.storageMultiplier();
    }

    public long scanCost() {
        return voltage() * ScanConfig.consumptionRate();
    }

    public ScanMode mode(ItemStack stack) {
        CompoundTag tag = data(stack);
        if (!tag.contains(MODE)) return ScanMode.LARGE;
        int ordinal = tag.getInt(MODE);
        if (tag.getInt(MODE_REV) < 2) {
            if (ordinal == 3) ordinal = ScanMode.LARGE.ordinal();
            else if (ordinal > 3) ordinal--;
        }
        ScanMode[] values = ScanMode.values();
        return ordinal < 0 || ordinal >= values.length ? ScanMode.LARGE : values[ordinal];
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        return use(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) cycle(player, stack);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        ScanMode mode = mode(stack);
        if (mode == ScanMode.NONE) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("gt6cescan.need_mode"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (!pay(stack, player)) {
                player.displayClientMessage(Component.translatable("gt6cescan.no_energy"), true);
                return InteractionResultHolder.fail(stack);
            }
            ProspectScan.Result result = ProspectScan.scan(serverPlayer, this, mode);
            PacketDistributor.sendToPlayer(serverPlayer, ScanPayload.from(result));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void cycle(Player player, ItemStack stack) {
        ScanMode next = mode(stack).next();
        update(stack, tag -> {
            tag.putInt(MODE, next.ordinal());
            tag.putInt(MODE_REV, MODE_REV_CURRENT);
        });
        player.sendSystemMessage(Component.translatable("gt6cescan.mode_changed", next.label())
                .withStyle(ChatFormatting.GOLD));
    }

    private boolean pay(ItemStack stack, Player player) {
        if (!ScanConfig.consumeEnergy() || player.getAbilities().instabuild) return true;
        long cost = scanCost();
        long stored = stored(stack);
        if (stored < cost) return false;
        setStored(stack, stored - cost);
        player.getInventory().setChanged();
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("gt6cescan.tooltip.shift").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("gt6cescan.tooltip.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("gt6cescan.tooltip.mode", mode(stack).label())
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("gt6cescan.tooltip.size", chunkSize()).withStyle(ChatFormatting.GRAY));
        if (ScanConfig.consumeEnergy()) {
            tooltip.add(Component.translatable("gt6cescan.tooltip.energy", stored(stack), capacity(), scanCost())
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return ScanConfig.consumeEnergy() && stored(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long capacity = capacity();
        return capacity <= 0 ? 0 : (int) Math.round(stored(stack) * 13.0 / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFF2EC8C8;
    }

    private long stored(ItemStack stack) {
        return Math.max(0L, data(stack).getLong(ENERGY));
    }

    private void setStored(ItemStack stack, long charge) {
        update(stack, tag -> {
            if (charge > 0) tag.putLong(ENERGY, charge);
            else tag.remove(ENERGY);
        });
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    private static void update(ItemStack stack, java.util.function.Consumer<CompoundTag> edit) {
        CompoundTag tag = data(stack);
        edit.accept(tag);
        if (tag.isEmpty()) stack.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        else stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public boolean isEnergyType(ItemStack stack, GregTechTags.Tag type) {
        return type == null || type == GregTechTags.Energy.EU;
    }

    @Override
    public long getEnergyCapacity(ItemStack stack, GregTechTags.Tag type) {
        return isEnergyType(stack, type) ? capacity() : 0;
    }

    @Override
    public long getEnergyStored(ItemStack stack, GregTechTags.Tag type) {
        return isEnergyType(stack, type) ? stored(stack) : 0;
    }

    @Override
    public boolean canEnergyExtraction(ItemStack stack, GregTechTags.Tag type, long size) {
        return false;
    }

    @Override
    public long doEnergyInjection(
            GregTechTags.Tag type,
            ItemStack stack,
            long size,
            long amount,
            Level level,
            BlockPos pos,
            boolean execute) {
        if (!isEnergyType(stack, type) || size <= 0 || size > voltage() || amount <= 0) return 0;
        long stored = stored(stack);
        long room = capacity() - stored;
        long packets = Math.min(amount, room / size);
        if (packets <= 0) return 0;
        if (execute) setStored(stack, stored + packets * size);
        return packets;
    }

    @Override
    public long doEnergyExtraction(
            GregTechTags.Tag type,
            ItemStack stack,
            long size,
            long amount,
            Level level,
            BlockPos pos,
            boolean execute) {
        return 0;
    }

}
