package gt6ce.scan;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Prospecting scanner for GregTech 6 CE. Port of bioastroiner/gt6scan. */
@Mod(GT6CEScan.MOD_ID)
public final class GT6CEScan {
    public static final String MOD_ID = "gt6cescan";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("scanner", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.gt6cescan"))
                    .icon(() -> new ItemStack(ScannerItem.IV.get()))
                    .displayItems((params, output) -> {
                        output.accept(ScannerItem.MV.get());
                        output.accept(ScannerItem.HV.get());
                        output.accept(ScannerItem.EV.get());
                        output.accept(ScannerItem.IV.get());
                    })
                    .build());

    public GT6CEScan(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ScanConfig.SPEC);
        // The creative-tab callback runs after RegisterEvent. Load the items here so their
        // DeferredRegister entries exist before that event fires.
        ScannerItem.MV.getId();
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(ScanPayload::registerServer);
    }
}
