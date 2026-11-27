package dev.automatedchiseling.client;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineMenu;
import dev.automatedchiseling.machine.RedstoneMode;
import dev.automatedchiseling.machine.SideConfig;
import dev.automatedchiseling.machine.SideConfig.Face;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import dev.automatedchiseling.port.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import dev.automatedchiseling.port.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * The config tab on the right edge of the screen (the tech mods' way), in Minecraft's container style: collapsed a small
 * tab with a gear; open, the item and energy channels on the left, the machine's six faces unfolded on the right,
 * auto-eject, and the redstone modes. Items cycle None, Input, Output, Input & Output (right-click goes back); energy
 * toggles; auto-eject pushes the outputs out of every Output face.
 */
final class SideConfigTab {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(AutomatedChiseling.MODID, "textures/gui/side_config.png");
    // Sprites (mirrored from tools/gui.py's side_config()).
    private static final int TAB_W = 24, TAB_H = 26, PANEL_V = 32, PANEL_W = 118, PANEL_H = 150;
    private static final int GEAR_U = 130, GEAR_V = 0, BOLT_U = 150, BOLT_V = 0;
    /** The check mark, in the window's texture: drawn over vanilla's empty checkbox. */
    private static final int TICK_U = 200, TICK_V = 112;
    // Vanilla's checkbox; the faces are the machine's own block textures.
    private static final ResourceLocation CHECK = ResourceLocation.withDefaultNamespace("widget/checkbox");
    private static final ResourceLocation CHECK_OVER = ResourceLocation.withDefaultNamespace("widget/checkbox_highlighted");
    private static final ResourceLocation FACE_FRONT = ResourceLocation.fromNamespaceAndPath(AutomatedChiseling.MODID, "textures/block/chiseling_machine_front.png");
    private static final ResourceLocation FACE_SIDE = ResourceLocation.fromNamespaceAndPath(AutomatedChiseling.MODID, "textures/block/chiseling_machine_side.png");
    private static final ResourceLocation FACE_TOP = ResourceLocation.fromNamespaceAndPath(AutomatedChiseling.MODID, "textures/block/chiseling_machine_top.png");
    /** The redstone modes' icons: ignore it (gunpowder), run with a signal (dust), run without one (the torch, an inverter). */
    private static final net.minecraft.world.item.Item[] RS_ICONS = {net.minecraft.world.item.Items.GUNPOWDER,
            net.minecraft.world.item.Items.REDSTONE, net.minecraft.world.item.Items.REDSTONE_TORCH};
    // Where things are on the open panel.
    private static final int CHANNEL_X = 6, CHANNEL_Y = 22, CHANNEL_W = 44, CHANNEL_H = 12, CHANNEL_STEP = 14;
    private static final int GRID_X = 55, GRID_Y = 22, CELL = 20, EJECT_Y = 88, RS_LABEL_Y = 110, RS_Y = 122, RS_STEP = 22;
    private static final int TEXT = 0xFF404040, TEXT_DIM = 0xFF707070;
    private static final String KEY = AutomatedChiseling.MODID + ".sides.";

    private record Cell(Face face, int col, int row) {}

    private static final List<Cell> CELLS = List.of(new Cell(Face.TOP, 1, 0), new Cell(Face.LEFT, 0, 1), new Cell(Face.FRONT, 1, 1),
            new Cell(Face.RIGHT, 2, 1), new Cell(Face.BOTTOM, 1, 2), new Cell(Face.BACK, 2, 2));

    private enum Channel { ITEMS, ENERGY }

    /** Remembered across screens, as other tech mods' tabs are. */
    private static boolean open;
    private static Channel selected = Channel.ITEMS;

    private final ChiselingMachineMenu menu;

    /** Opens or closes the tab (the Lab's pictures). */
    static void setOpen(boolean open) {
        SideConfigTab.open = open;
    }

    SideConfigTab(ChiselingMachineMenu menu) {
        this.menu = menu;
    }

    Rect2i area(int left, int top, int imageWidth) {
        return open ? new Rect2i(left + imageWidth - 3, top + 4, PANEL_W, PANEL_H) : new Rect2i(left + imageWidth - 3, top + 4, TAB_W, TAB_H);
    }

    void render(GuiGraphicsExtractor g, Font font, int left, int top, int imageWidth, int mouseX, int mouseY) {
        Rect2i a = area(left, top, imageWidth);
        int x = a.getX(), y = a.getY();
        if (!open) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, TAB_W, TAB_H, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 4, y + 5, GEAR_U, GEAR_V, 16, 16, 256, 256);
            if (a.contains(mouseX, mouseY)) {
                g.setTooltipForNextFrame(Component.translatable(KEY + "tab"), mouseX, mouseY);
            }
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, PANEL_V, PANEL_W, PANEL_H, 256, 256);
        // The gear where it is on the closed tab (it stays put as the tab opens), the title clear of it.
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 4, y + 5, GEAR_U, GEAR_V, 16, 16, 256, 256);
        g.text(font, Component.translatable(KEY + "title"), x + 24, y + 9, TEXT, false);
        for (Channel c : Channel.values()) {
            channelButton(g, font, x + CHANNEL_X, y + CHANNEL_Y + c.ordinal() * CHANNEL_STEP, c == selected, c);
        }
        SideConfig sides = this.menu.sides();
        @Nullable Cell hovered = null;
        for (Cell cell : CELLS) {
            Face face = cell.face();
            int fx = x + GRID_X + cell.col() * CELL, fy = y + GRID_Y + cell.row() * CELL;
            slotFrame(g, fx, fy);
            ResourceLocation tex = face == Face.FRONT ? FACE_FRONT : face == Face.TOP || face == Face.BOTTOM ? FACE_TOP : FACE_SIDE;
            g.blit(RenderPipelines.GUI_TEXTURED, tex, fx + 1, fy + 1, 0, 0, 16, 16, 16, 16);
            if (selected == Channel.ENERGY) {
                if (sides.energy(face)) {
                    g.fill(fx + 1, fy + 1, fx + 17, fy + 17, 0x70FFD23C);
                } else {
                    g.fill(fx + 1, fy + 1, fx + 17, fy + 17, 0x70303030);
                }
            } else {
                SideConfig.ItemMode mode = sides.items(face);
                // (a lighter wash than the item mode's own colour, so the block's face shows through)
                g.fill(fx + 1, fy + 1, fx + 17, fy + 17, mode == SideConfig.ItemMode.NONE ? 0x70303030 : (mode.color() & 0x00FFFFFF) | 0x80000000);
            }
            if (inside(mouseX, mouseY, fx, fy, 18, 18)) {
                g.fill(fx + 1, fy + 1, fx + 17, fy + 17, 0x50FFFFFF);
                hovered = cell;
            }
        }
        boolean overEject = inside(mouseX, mouseY, x + 6, y + EJECT_Y - 2, 90, 18);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, overEject ? CHECK_OVER : CHECK, x + 8, y + EJECT_Y - 2, 17, 17);
        if (sides.autoEject()) {
            g.blit(RenderPipelines.GUI_TEXTURED, ChiselingMachineScreen.TEXTURE, x + 8, y + EJECT_Y - 1, TICK_U, TICK_V, 17, 17, 256, 256);
        }
        g.text(font, Component.translatable(KEY + "auto_eject"), x + 29, y + EJECT_Y + 2, TEXT, false);
        // Redstone: the three modes as buttons, the one in use pressed.
        g.text(font, Component.translatable(KEY + "redstone"), x + 8, y + RS_LABEL_Y, TEXT, false);
        RedstoneMode current = this.menu.redstoneMode();
        @Nullable RedstoneMode hoveredMode = null;
        for (RedstoneMode mode : RedstoneMode.values()) {
            int bx = x + 8 + mode.ordinal() * RS_STEP, by = y + RS_Y;
            boolean over = inside(mouseX, mouseY, bx, by, 20, 20);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, mode == current ? ChiselingMachineScreen.BUTTON_DOWN
                    : over ? ChiselingMachineScreen.BUTTON_OVER : ChiselingMachineScreen.BUTTON, bx, by, 20, 20);
            // (the torch's picture sits low in its square: raised to sit in the button's middle)
            g.fakeItem(new net.minecraft.world.item.ItemStack(RS_ICONS[mode.ordinal()]), bx + 2, by + (mode == RedstoneMode.LOW ? -1 : 2));
            if (over) {
                hoveredMode = mode;
            }
        }
        if (hovered != null) {
            Face hf = hovered.face();
            Component value = selected == Channel.ENERGY ? Component.translatable(KEY + (sides.energy(hf) ? "energy_on" : "energy_off"))
                    : Component.translatable(sides.items(hf).translationKey());
            g.setTooltipForNextFrame(font, List.of(Component.translatable(KEY + "face_mode", Component.translatable(hf.translationKey()), value),
                    Component.translatable(KEY + (selected == Channel.ITEMS ? "hint_cycle" : "hint_toggle")).withColor(TEXT_DIM)),
                    Optional.empty(), mouseX, mouseY);
        } else if (hoveredMode != null) {
            g.setTooltipForNextFrame(Component.translatable(hoveredMode.translationKey()), mouseX, mouseY);
        } else if (overEject) {
            g.setTooltipForNextFrame(Component.translatable(KEY + "auto_eject_tip"), mouseX, mouseY);
        }
    }

    private void channelButton(GuiGraphicsExtractor g, Font font, int x, int y, boolean on, Channel channel) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, on ? ChiselingMachineScreen.BUTTON_DOWN : ChiselingMachineScreen.BUTTON, x, y, CHANNEL_W, CHANNEL_H);
        if (channel == Channel.ITEMS) {
            // A chest, at half size.
            g.pose().pushMatrix();
            g.pose().translate(x + 1, y + 1);
            g.pose().scale(0.625f, 0.625f);
            g.fakeItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST), 0, 0);
            g.pose().popMatrix();
        } else {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 1, y + 1, BOLT_U, BOLT_V, 10, 10, 256, 256);
        }
        small(g, font, Component.translatable(KEY + (channel == Channel.ITEMS ? "items" : "energy")), x + 13, y + 3, on ? TEXT_DIM : 0xFFFFFFFF);
    }

    /** A slot's frame round a face: dark top and left, white bottom and right. */
    private static void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    /** Text at 3/4 size, for the channel buttons. */
    private static void small(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** A click; true if the tab took it. */
    boolean click(double mx, double my, int button, int left, int top, int imageWidth) {
        Rect2i a = area(left, top, imageWidth);
        if (!a.contains((int) mx, (int) my)) {
            return false;
        }
        int x = a.getX(), y = a.getY();
        if (!open) {
            open = true;
            sound();
            return true;
        }
        if (inside(mx, my, x, y, 20, 18)) {
            open = false;
            sound();
            return true;
        }
        for (Channel c : Channel.values()) {
            if (inside(mx, my, x + CHANNEL_X, y + CHANNEL_Y + c.ordinal() * CHANNEL_STEP, CHANNEL_W, CHANNEL_H)) {
                selected = c;
                sound();
                return true;
            }
        }
        for (Cell cell : CELLS) {
            if (inside(mx, my, x + GRID_X + cell.col() * CELL, y + GRID_Y + cell.row() * CELL, 18, 18)) {
                int id = selected == Channel.ENERGY ? ChiselingMachineMenu.BUTTON_ENERGY
                        : button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT ? ChiselingMachineMenu.BUTTON_ITEMS_PREV
                        : ChiselingMachineMenu.BUTTON_ITEMS_NEXT;
                send(id + cell.face().ordinal());
                return true;
            }
        }
        for (RedstoneMode mode : RedstoneMode.values()) {
            if (inside(mx, my, x + 8 + mode.ordinal() * RS_STEP, y + RS_Y, 20, 20)) {
                send(ChiselingMachineMenu.BUTTON_REDSTONE_SET + mode.ordinal());
                return true;
            }
        }
        if (inside(mx, my, x + 6, y + EJECT_Y - 2, 90, 18)) {
            send(ChiselingMachineMenu.BUTTON_AUTO_EJECT);
        }
        return true;                                      // the panel's background never drops the held item
    }

    private void send(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null) {
            mc.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
        sound();
    }

    private static void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }
}
