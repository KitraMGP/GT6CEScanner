package gt6ce.scan.client;

import gt6ce.scan.GT6CEScan;
import gt6ce.scan.ScanPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Loaded only on the physical client, so the dedicated server never resolves the screen. */
@EventBusSubscriber(modid = GT6CEScan.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ScanClient {
    private ScanClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        ScanPayload.openWith(ScanScreen::open);
    }
}
