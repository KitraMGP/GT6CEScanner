package gt6ce.scan;

import gt6ce.scan.ProspectScan.Hit;
import gt6ce.scan.ProspectScan.Result;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client scan. The server reads the held tool, so the client cannot pick the area. */
public record ScanPayload(
        int originX,
        int originZ,
        int chunkSize,
        int mode,
        int playerX,
        int playerZ,
        int skippedChunks,
        List<String> names,
        int[] colors,
        int[] counts,
        List<Hit> hits) implements CustomPacketPayload {
    private static final java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<ScanPayload>> OPENER =
            new java.util.concurrent.atomic.AtomicReference<>(ignored -> {});

    public static final Type<ScanPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GT6CEScan.MOD_ID, "scan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScanPayload> STREAM_CODEC =
            StreamCodec.of(ScanPayload::write, ScanPayload::read);

    /** Installed by the client entry. Dedicated servers keep the empty opener. */
    public static void openWith(java.util.function.Consumer<ScanPayload> opener) {
        OPENER.set(opener);
    }

    public static ScanPayload from(Result result) {
        return new ScanPayload(
                result.originX(),
                result.originZ(),
                result.chunkSize(),
                result.mode().ordinal(),
                result.playerX(),
                result.playerZ(),
                result.skippedChunks(),
                result.names(),
                result.colors(),
                result.counts(),
                result.hits());
    }

    public ScanMode scanMode() {
        ScanMode[] values = ScanMode.values();
        return mode < 0 || mode >= values.length ? ScanMode.NONE : values[mode];
    }

    static void registerServer(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> OPENER.get().accept(payload)));
    }

    private static void write(RegistryFriendlyByteBuf buf, ScanPayload payload) {
        buf.writeVarInt(payload.originX);
        buf.writeVarInt(payload.originZ);
        buf.writeVarInt(payload.chunkSize);
        buf.writeVarInt(payload.mode);
        buf.writeVarInt(payload.playerX);
        buf.writeVarInt(payload.playerZ);
        buf.writeVarInt(payload.skippedChunks);
        buf.writeVarInt(payload.names.size());
        for (int i = 0; i < payload.names.size(); i++) {
            buf.writeUtf(payload.names.get(i));
            buf.writeInt(payload.colors[i]);
            buf.writeVarInt(payload.counts[i]);
        }
        buf.writeVarInt(payload.hits.size());
        for (Hit hit : payload.hits) {
            buf.writeByte(hit.x());
            buf.writeByte(hit.z());
            buf.writeVarInt(hit.palette());
        }
    }

    private static ScanPayload read(RegistryFriendlyByteBuf buf) {
        int originX = buf.readVarInt();
        int originZ = buf.readVarInt();
        int chunkSize = buf.readVarInt();
        int mode = buf.readVarInt();
        int playerX = buf.readVarInt();
        int playerZ = buf.readVarInt();
        int skipped = buf.readVarInt();
        int materials = buf.readVarInt();
        List<String> names = new ArrayList<>(materials);
        int[] colors = new int[materials];
        int[] counts = new int[materials];
        for (int i = 0; i < materials; i++) {
            names.add(buf.readUtf());
            colors[i] = buf.readInt();
            counts[i] = buf.readVarInt();
        }
        int hitCount = buf.readVarInt();
        List<Hit> hits = new ArrayList<>(hitCount);
        for (int i = 0; i < hitCount; i++) {
            hits.add(new Hit(buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readVarInt()));
        }
        return new ScanPayload(originX, originZ, chunkSize, mode, playerX, playerZ, skipped,
                names, colors, counts, hits);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
