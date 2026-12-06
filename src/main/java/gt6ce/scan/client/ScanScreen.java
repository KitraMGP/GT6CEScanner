package gt6ce.scan.client;

import gregtech.api.material.GTMaterial;
import gregtech.engine.material.GTMaterialRegistry;
import gt6ce.scan.ProspectScan.Hit;
import gt6ce.scan.ScanPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Color map of the scan plus a counted material list. Left click copies the hovered cell. */
public final class ScanScreen extends Screen {
    private static final int MAP = 160;
    private static final int LIST_W = 150;
    private static final int ROW = 12;
    private static final int BUTTON_H = 14;
    private static final int BORDER = 0xFF808080;
    private static final int PLAYER = 0xFFFF2020;

    private final ScanPayload scan;
    private final int[][] color;
    private final int[][] material;
    private final List<Integer> order = new ArrayList<>();
    private int scroll;
    /** Palette index of the material drawn alone, or -1 for every material. */
    private int highlight = -1;
    private int hoverX = -1;
    private int hoverZ = -1;

    private ScanScreen(ScanPayload scan) {
        super(scan.scanMode().label());
        this.scan = scan;
        int blocks = scan.chunkSize() * 16;
        color = new int[blocks][blocks];
        material = new int[blocks][blocks];
        for (int i = 0; i < scan.names().size(); i++) order.add(i);
        order.sort(Comparator.comparingInt((Integer i) -> scan.counts()[i]).reversed()
                .thenComparing(i -> label(scan.names().get(i)).getString()));
        for (Hit hit : scan.hits()) {
            if (hit.x() < 0 || hit.z() < 0 || hit.x() >= blocks || hit.z() >= blocks) continue;
            if (hit.palette() < 0 || hit.palette() >= scan.colors().length) continue;
            color[hit.x()][hit.z()] = scan.colors()[hit.palette()];
            material[hit.x()][hit.z()] = hit.palette() + 1;
        }
    }

    public static void open(ScanPayload payload) {
        Minecraft.getInstance().setScreen(new ScanScreen(payload));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int blocks = scan.chunkSize() * 16;
        int scale = Math.max(1, MAP / blocks);
        int mapSize = blocks * scale;
        int panelW = mapSize + LIST_W + 28;
        int panelH = Math.max(mapSize, 150) + 36;
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;
        graphics.fill(left, top, left + panelW, top + panelH, 0xE0101010);
        graphics.drawString(font, title, left + 8, top + 6, 0xFFFFFF, true);
        if (scan.skippedChunks() > 0) {
            graphics.drawString(font, Component.translatable("gt6cescan.skipped", scan.skippedChunks()),
                    left + 8, top + 16, 0xFFCC66, false);
        }
        int mapX = left + 8;
        int mapY = top + 28;
        Frame frame = frame(mapX, mapY, mapSize, scale, blocks);
        graphics.fill(mapX - 1, mapY - 1, mapX + mapSize + 1, mapY + mapSize + 1, 0xFF202020);
        hoverX = -1;
        hoverZ = -1;
        for (int x = 0; x < blocks; x++) {
            for (int z = 0; z < blocks; z++) {
                boolean ore = shown(x, z);
                int cell = ore ? color[x][z] : 0xFFFFFFFF;
                if (!ore && (x % 16 == 0 || z % 16 == 0 || x % 16 == 15 || z % 16 == 15)) cell = BORDER;
                int x0 = mapX + x * scale;
                int z0 = mapY + z * scale;
                graphics.fill(x0, z0, x0 + scale, z0 + scale, cell);
            }
        }
        if (scan.playerX() >= 0 && scan.playerZ() >= 0 && scan.playerX() < blocks && scan.playerZ() < blocks) {
            int x0 = mapX + scan.playerX() * scale;
            int z0 = mapY + scan.playerZ() * scale;
            graphics.fill(x0, z0, x0 + scale, z0 + scale, PLAYER);
        }
        if (mouseX >= mapX && mouseY >= mapY && mouseX < mapX + mapSize && mouseY < mapY + mapSize) {
            hoverX = (mouseX - mapX) / scale;
            hoverZ = (mouseY - mapY) / scale;
            Component line = Component.literal("X " + (scan.originX() + hoverX) + "  Z " + (scan.originZ() + hoverZ));
            int index = material[hoverX][hoverZ] - 1;
            int text = 0xFFFFFF;
            if (index >= 0 && shown(hoverX, hoverZ)) {
                line = line.copy().append("  ").append(label(scan.names().get(index)));
                text = readable(scan.colors()[index]);
            }
            graphics.drawString(font, line, mapX, mapY - 12, text, true);
        }
        int listX = frame.listX();
        int listY = frame.listY();
        int listH = frame.listH();
        graphics.fill(frame.buttonX(), frame.buttonY(), frame.buttonX() + LIST_W, frame.buttonY() + BUTTON_H,
                highlight >= 0 ? 0xFF3A3A3A : 0xFF2A2A2A);
        graphics.drawString(font, Component.translatable("gt6cescan.clear_highlight"),
                frame.buttonX() + 4, frame.buttonY() + 3, highlight >= 0 ? 0xFFFFFF : 0xFF888888, false);
        graphics.fill(listX - 2, listY - 2, listX + LIST_W, listY + listH, 0xFF181818);
        graphics.enableScissor(listX, listY, listX + LIST_W - 4, listY + listH);
        int maxScroll = Math.max(0, order.size() * ROW - listH);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        for (int row = 0; row < order.size(); row++) {
            int y = listY + row * ROW - scroll;
            if (y + ROW < listY || y > listY + listH) continue;
            int index = order.get(row);
            int swatch = scan.colors()[index];
            graphics.fill(listX, y + 2, listX + 8, y + 10, swatch == 0 ? 0xFFFFFFFF : swatch);
            Component line = label(scan.names().get(index)).copy().append(": " + scan.counts()[index]);
            if (index == highlight) line = line.copy().withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE);
            graphics.drawString(font, line,
                    listX + 12, y + 2, readable(swatch), false);
        }
        graphics.disableScissor();
    }

    private boolean shown(int x, int z) {
        return color[x][z] != 0 && (highlight < 0 || material[x][z] == highlight + 1);
    }

    private Frame frame(int mapX, int mapY, int mapSize, int scale, int blocks) {
        int listX = mapX + mapSize + 10;
        return new Frame(mapX, mapY, mapSize, scale, blocks, listX, mapY + BUTTON_H + 4, mapSize - BUTTON_H - 4, listX, mapY);
    }

    private Frame frame() {
        int blocks = scan.chunkSize() * 16;
        int scale = Math.max(1, MAP / blocks);
        int mapSize = blocks * scale;
        int panelW = mapSize + LIST_W + 28;
        int panelH = Math.max(mapSize, 150) + 36;
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;
        return frame(left + 8, top + 28, mapSize, scale, blocks);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY) * ROW;
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button > 1) return super.mouseClicked(mouseX, mouseY, button);
        Frame frame = frame();
        if (button == 0 && inside(mouseX, mouseY, frame.buttonX(), frame.buttonY(), LIST_W, BUTTON_H)) {
            highlight = -1;
            return true;
        }
        int row = listRow(frame, mouseX, mouseY);
        if (button == 0 && row >= 0) {
            highlight = order.get(row);
            return true;
        }
        if (hoverX < 0) return super.mouseClicked(mouseX, mouseY, button);
        int worldX = scan.originX() + hoverX;
        int worldZ = scan.originZ() + hoverZ;
        int index = material[hoverX][hoverZ] - 1;
        Component name = index >= 0 && shown(hoverX, hoverZ)
                ? label(scan.names().get(index))
                : Component.translatable("gt6cescan.empty");
        String text = worldX + " " + worldZ + " " + name.getString();
        if (button == 0 && minecraft != null) minecraft.keyboardHandler.setClipboard(text);
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.sendSystemMessage(Component.translatable(
                    button == 0 ? "gt6cescan.copied" : "gt6cescan.marked", worldX, worldZ, name));
        }
        return true;
    }

    private int listRow(Frame frame, double mouseX, double mouseY) {
        if (!inside(mouseX, mouseY, frame.listX(), frame.listY(), LIST_W, frame.listH())) return -1;
        int row = (int) ((mouseY - frame.listY() + scroll) / ROW);
        return row >= 0 && row < order.size() ? row : -1;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    private record Frame(int mapX, int mapY, int mapSize, int scale, int blocks, int listX, int listY, int listH,
                         int buttonX, int buttonY) {}

    private static Component label(String name) {
        if (name.startsWith("fluid:")) {
            ResourceLocation id = ResourceLocation.tryParse(name.substring(6));
            if (id == null) return Component.literal(name);
            String block = "block." + id.getNamespace() + "." + id.getPath();
            if (I18n.exists(block)) return Component.translatable(block);
            return Component.translatable("fluid." + id.getNamespace() + "." + id.getPath());
        }
        String key = "gt.material." + name;
        if (I18n.exists(key)) return Component.translatable(key);
        GTMaterial material = GTMaterialRegistry.get(name);
        if (material != null && material.isValid()) return Component.literal(material.getDisplayNameFallback());
        return Component.literal(name);
    }

    private static int readable(int color) {
        int r = (color >> 16) & 255;
        int g = (color >> 8) & 255;
        int b = color & 255;
        return r + g + b < 160 ? 0xFFE8E8E8 : 0xFF000000 | (color & 0xFFFFFF);
    }
}
