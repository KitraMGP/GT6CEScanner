package gt6ce.scan;

import gregtech.api.material.GTMaterial;
import gregtech.content.block.BlackSandBlock;
import gregtech.content.block.CrystalOreBlock;
import gregtech.content.block.OreBlock;
import gregtech.content.block.RockOreBlock;
import gregtech.content.block.VanillaOreBlock;
import gregtech.content.block.misc.DiggableBlock;
import gregtech.content.blockentity.FluidSpringBlockEntity;
import gregtech.content.blockentity.RockBlockEntity;
import gregtech.engine.material.GTMaterialRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * Reads already loaded chunks. Unloaded chunks are skipped instead of generated.
 * The map keeps the highest match in each column; the list counts every match.
 */
public final class ProspectScan {
    private static final String[][] FLUID_HINTS = {
            {"geothermal", "DistilledWater"},
            {"natural", "Methane"},
            {"methane", "Methane"},
            {"sulfuric", "SulfuricAcid"},
            {"honey", "Honey"},
            {"oil", "Oil"},
            {"lava", "Lava"},
            {"infused", "InfusedWater"},
            {"poison", "DirtyWater"},
            {"mana", "Magic"},
            {"water", "Water"}
    };

    private ProspectScan() {}

    public static Result scan(ServerPlayer player, ScannerItem item, ScanMode mode) {
        ServerLevel level = player.serverLevel();
        int chunkSize = item.chunkSize();
        int half = (chunkSize - 1) / 2;
        int originChunkX = (player.getBlockX() >> 4) - half;
        int originChunkZ = (player.getBlockZ() >> 4) - half;
        int originX = originChunkX << 4;
        int originZ = originChunkZ << 4;
        int blocks = chunkSize * 16;
        Accumulator found = new Accumulator();
        int skipped = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int cx = 0; cx < chunkSize; cx++) {
            for (int cz = 0; cz < chunkSize; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(originChunkX + cx, originChunkZ + cz);
                if (chunk == null) {
                    skipped++;
                    continue;
                }
                if (mode.scansBlockEntities()) scanEntities(chunk, originX, originZ, blocks, mode, found);
                else scanColumns(level, chunk, originX, originZ, cx, cz, mode, found, cursor);
            }
        }
        return found.result(originX, originZ, chunkSize, mode,
                player.getBlockX() - originX, player.getBlockZ() - originZ, skipped);
    }

    private static void scanEntities(
            LevelChunk chunk, int originX, int originZ, int blocks, ScanMode mode, Accumulator found) {
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            Sample sample = entitySample(entity, mode);
            if (sample == null) continue;
            BlockPos pos = entity.getBlockPos();
            int lx = pos.getX() - originX;
            int lz = pos.getZ() - originZ;
            if (lx < 0 || lz < 0 || lx >= blocks || lz >= blocks) continue;
            found.add(lx, lz, pos.getY(), sample);
        }
    }

    private static void scanColumns(
            ServerLevel level,
            LevelChunk chunk,
            int originX,
            int originZ,
            int chunkX,
            int chunkZ,
            ScanMode mode,
            Accumulator found,
            BlockPos.MutableBlockPos cursor) {
        int floor = level.getMinBuildHeight();
        int bedrockTop = floor + 4;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int lx = chunkX * 16 + x;
                int lz = chunkZ * 16 + z;
                int top = mode == ScanMode.BEDROCK
                        ? bedrockTop
                        : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                int bottom = floor;
                for (int y = top; y >= bottom; y--) {
                    cursor.set(originX + lx, y, originZ + lz);
                    BlockState state = chunk.getBlockState(cursor);
                    Sample sample = blockSample(state, mode);
                    if (sample == null) continue;
                    found.add(lx, lz, y, sample);
                    if (mode == ScanMode.FLUID || mode == ScanMode.BEDROCK) break;
                }
            }
        }
    }

    private static Sample entitySample(BlockEntity entity, ScanMode mode) {
        if (mode == ScanMode.ROCK && entity instanceof RockBlockEntity rock) {
            return material(rock.getMaterial());
        }
        if (mode == ScanMode.FLUID_BEDROCK && entity instanceof FluidSpringBlockEntity spring) {
            return fluid(spring.fluidId());
        }
        return null;
    }

    private static Sample blockSample(BlockState state, ScanMode mode) {
        return switch (mode) {
            case LARGE, SMALL, BEDROCK -> ore(state, mode);
            case DENSE -> dense(state);
            case FLUID -> fluid(state.getFluidState());
            default -> null;
        };
    }

    private static Sample ore(BlockState state, ScanMode mode) {
        if (!(state.getBlock() instanceof OreBlock ore)) return null;
        boolean bedrock = OreBlock.isBedrockOre(state);
        if (mode == ScanMode.BEDROCK) return bedrock ? material(ore.material()) : null;
        if (bedrock) return null;
        boolean small = ore.isSmall();
        if (mode == ScanMode.SMALL) return small ? material(ore.material()) : null;
        return small ? null : material(ore.material());
    }

    private static Sample dense(BlockState state) {
        var block = state.getBlock();
        if (block instanceof RockOreBlock rock) return material(rock.material());
        if (block instanceof CrystalOreBlock crystal) return material(crystal.material());
        if (block instanceof VanillaOreBlock vanilla) return material(vanilla.material());
        if (block instanceof DiggableBlock diggable) return material(diggable.variant().material());
        if (block instanceof BlackSandBlock sand) return material(sand.material());
        return null;
    }

    private static Sample fluid(FluidState state) {
        if (state.isEmpty()) return null;
        var id = BuiltInRegistries.FLUID.getKey(state.getType());
        return id == null ? null : fluid(id.toString());
    }

    private static Sample fluid(String id) {
        if (id == null || id.isEmpty()) return null;
        String lower = id.toLowerCase();
        for (String[] hint : FLUID_HINTS) {
            if (lower.contains(hint[0])) {
                Sample mapped = material(hint[1]);
                if (mapped != null) return mapped;
            }
        }
        int hash = id.hashCode();
        int color = 0xFF000000 | (hash & 0x00FFFFFF);
        if ((color & 0x00F0F0F0) == 0) color |= 0x00404040;
        return new Sample("fluid:" + id, color);
    }

    private static Sample material(GTMaterial material) {
        if (material == null || !material.isValid()) return null;
        return new Sample(material.getName(), 0xFF000000 | (material.getColor() & 0xFFFFFF));
    }

    private static Sample material(String name) {
        if (name == null || name.isEmpty()) return null;
        return material(GTMaterialRegistry.get(name));
    }

    public record Sample(String name, int color) {}

    public record Hit(int x, int z, int palette) {}

    public record Result(
            int originX,
            int originZ,
            int chunkSize,
            ScanMode mode,
            int playerX,
            int playerZ,
            int skippedChunks,
            List<String> names,
            int[] colors,
            int[] counts,
            List<Hit> hits) {}

    private static final class Accumulator {
        private final Map<String, Integer> index = new LinkedHashMap<>();
        private final List<String> names = new ArrayList<>();
        private final List<Integer> colors = new ArrayList<>();
        private final List<Integer> counts = new ArrayList<>();
        private final int[] topPalette = new int[256 * 256];
        private final int[] topY = new int[256 * 256];
        private final List<Hit> hits = new ArrayList<>();

        Accumulator() {
            java.util.Arrays.fill(topPalette, -1);
            java.util.Arrays.fill(topY, Integer.MIN_VALUE);
        }

        void add(int x, int z, int y, Sample sample) {
            int palette = index.computeIfAbsent(sample.name(), name -> {
                names.add(name);
                colors.add(sample.color());
                counts.add(0);
                return names.size() - 1;
            });
            counts.set(palette, counts.get(palette) + 1);
            int cell = (x << 8) | z;
            if (y >= topY[cell]) {
                boolean fresh = topPalette[cell] < 0;
                topY[cell] = y;
                topPalette[cell] = palette;
                if (fresh) hits.add(new Hit(x, z, palette));
                else {
                    for (int i = hits.size() - 1; i >= 0; i--) {
                        Hit hit = hits.get(i);
                        if (hit.x == x && hit.z == z) {
                            hits.set(i, new Hit(x, z, palette));
                            break;
                        }
                    }
                }
            }
        }

        Result result(int originX, int originZ, int chunkSize, ScanMode mode, int playerX, int playerZ, int skipped) {
            int[] colorArray = new int[colors.size()];
            int[] countArray = new int[counts.size()];
            for (int i = 0; i < colors.size(); i++) {
                colorArray[i] = colors.get(i);
                countArray[i] = counts.get(i);
            }
            List<Hit> painted = new ArrayList<>(hits.size());
            for (Hit hit : hits) painted.add(new Hit(hit.x, hit.z, topPalette[(hit.x << 8) | hit.z]));
            return new Result(originX, originZ, chunkSize, mode, playerX, playerZ, skipped,
                    List.copyOf(names), colorArray, countArray, List.copyOf(painted));
        }
    }
}
