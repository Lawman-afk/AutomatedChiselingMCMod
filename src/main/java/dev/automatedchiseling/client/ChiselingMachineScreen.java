package dev.automatedchiseling.client;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.machine.ChiselingMachineMenu;
import dev.automatedchiseling.network.ACNetwork;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.Variants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The machine's screen (DESIGN.md §4, §5): Ground Burst's machine window (energy bar, progress arrow, status lamp,
 * redstone button, the config tab) with the picker in its middle: a grid of block pictures for the group of the block in
 * the input, or with the input empty every group the tools open, to set choices ahead. A click chooses a variant for its
 * group; right-click clears it.
 */
public class ChiselingMachineScreen extends AbstractContainerScreen<ChiselingMachineMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(AutomatedChiseling.MODID, "textures/gui/chiseler.png");
    private static final NumberFormat NUM = NumberFormat.getIntegerInstance(Locale.ROOT);
    private static final String KEY = AutomatedChiseling.MODID + ".screen.";
    private static final int TEXT = 0xFFE6E2D2, TEXT_DIM = 0xFF9AA0A8;
    // Layout (mirrored from tools/gui.py).
    private static final int W = 176, H = 222;
    private static final int STATUS_X = 160, STATUS_Y = 6, ENERGY_X = 8, ENERGY_Y = 18, ENERGY_W = 14, ENERGY_H = 88;
    private static final int PROGRESS_X = 48, PROGRESS_Y = 19, PROGRESS_W = 22, PROGRESS_H = 16, TARGET_X = 114, TARGET_Y = 18;
    private static final int REDSTONE_X = 151, REDSTONE_Y = 18, SEARCH_X = 28, SEARCH_Y = 40, SEARCH_W = 128, SEARCH_H = 12;
    private static final int GRID_X = 28, GRID_Y = 54, COLS = 7, ROWS = 3, SCROLL_X = 158, SCROLL_Y = 54, SCROLL_H = 54;
    private static final int ENERGY_FILL_U = 180, ENERGY_FILL_V = 0, PROGRESS_FILL_U = 196, PROGRESS_FILL_V = 0;
    private static final int THUMB_U = 196, THUMB_V = 20, THUMB_H = 15, CHOSEN_U = 196, CHOSEN_V = 40, HOVER_U = 216, HOVER_V = 40;
    private static final int REDSTONE_U = 180, REDSTONE_V = 90;

    /** One cell of the grid: a variant of a group, a group to open (browsing), or the way back. */
    private record Cell(@Nullable Group group, @Nullable Item item, boolean opens, boolean back) {}

    private final SideConfigTab sideTab;
    private @Nullable EditBox search;
    private String query = "";
    /** With the input empty: the group opened from the list of all, or null for the list. */
    private @Nullable String browsing;
    private int scroll;
    private boolean draggingThumb;
    private List<List<Cell>> rows = List.of();

    public ChiselingMachineScreen(ChiselingMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.sideTab = new SideConfigTab(menu);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 10_000;                       // no "Inventory" label: the slots speak for themselves
    }

    @Override
    protected void init() {
        super.init();
        this.search = new EditBox(this.font, this.leftPos + SEARCH_X + 2, this.topPos + SEARCH_Y + 2, SEARCH_W - 4, SEARCH_H - 2,
                Component.translatable(KEY + "search"));
        this.search.setBordered(false);
        this.search.setMaxLength(50);
        this.search.setTextColor(TEXT);
        this.search.setHint(Component.translatable(KEY + "search").withColor(TEXT_DIM));
        this.search.setValue(this.query);
        this.search.setResponder(s -> {
            this.query = s;
            this.scroll = 0;
        });
        addRenderableWidget(this.search);
    }

    // --- what the grid shows ---------------------------------------------------------------------------------------
    private ItemStack input() {
        return this.menu.machine().inventory().getItem(ChiselingMachineBlockEntity.INPUT);
    }

    private List<String> active() {
        return Variants.activeSources(this.menu.machine().tools());
    }

    private boolean matches(Item item) {
        return this.query.isBlank() || new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT).contains(this.query.toLowerCase(Locale.ROOT));
    }

    /** Rebuilds the rows: each group starts a row of its own, its members in the mod's order. */
    private void layoutCells() {
        List<List<Cell>> out = new ArrayList<>();
        Variants.Catalog catalog = Variants.client();
        List<String> active = active();
        ItemStack input = input();
        if (!input.isEmpty()) {
            this.browsing = null;
            for (Group g : catalog.groupsFor(input.getItem(), active)) {
                addGroupRows(out, g, false);
            }
        } else if (this.browsing != null && catalog.group(this.browsing) != null) {
            addGroupRows(out, catalog.group(this.browsing), true);
        } else {
            this.browsing = null;
            List<Cell> row = new ArrayList<>();
            for (Group g : catalog.groups()) {
                if (!active.contains(g.source()) || g.members().stream().noneMatch(this::matches)) {
                    continue;
                }
                row.add(new Cell(g, g.icon(), true, false));
                if (row.size() == COLS) {
                    out.add(row);
                    row = new ArrayList<>();
                }
            }
            if (!row.isEmpty()) {
                out.add(row);
            }
        }
        this.rows = out;
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll()));
    }

    private void addGroupRows(List<List<Cell>> out, Group g, boolean withBack) {
        List<Cell> row = new ArrayList<>();
        if (withBack) {
            row.add(new Cell(null, null, false, true));
        }
        for (Item item : g.members()) {
            if (g.oneWay() && item == g.members().getFirst() || !matches(item)) {
                continue;                                 // a one-way group's input isn't something to choose
            }
            row.add(new Cell(g, item, false, false));
            if (row.size() == COLS) {
                out.add(row);
                row = new ArrayList<>();
            }
        }
        if (!row.isEmpty()) {
            out.add(row);
        }
    }

    /** How many cells the grid has now (the Lab's check that it fills). */
    public int cellsShown() {
        return this.rows.stream().mapToInt(List::size).sum();
    }

    private int maxScroll() {
        return Math.max(0, this.rows.size() - ROWS);
    }

    private @Nullable Cell cellAt(double mx, double my) {
        int cx = (int) Math.floor((mx - this.leftPos - GRID_X) / 18), cy = (int) Math.floor((my - this.topPos - GRID_Y) / 18);
        if (mx < this.leftPos + GRID_X || my < this.topPos + GRID_Y || cx >= COLS || cy >= ROWS) {
            return null;
        }
        int r = cy + this.scroll;
        return r < this.rows.size() && cx < this.rows.get(r).size() ? this.rows.get(r).get(cx) : null;
    }

    private boolean chosen(Cell c) {
        return c.group() != null && c.item() != null && this.menu.machine().choices().get(c.group().key()) == c.item();
    }

    /** The variant chosen for the block in the input (for the picture beside the outputs). */
    private @Nullable Item target() {
        ItemStack input = input();
        if (input.isEmpty()) {
            return null;
        }
        Map<String, Item> choices = this.menu.machine().choices();
        for (Group g : Variants.client().groupsFor(input.getItem(), active())) {
            Item t = choices.get(g.key());
            if (t != null && g.converts(input.getItem(), t)) {
                return t;
            }
        }
        return null;
    }

    // --- drawing ------------------------------------------------------------------------------------------------------
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractBackground(g, mouseX, mouseY, partial);
        layoutCells();
        int x = this.leftPos, y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, W, H, 256, 256);
        // Energy: filled bottom-up.
        int inner = ENERGY_H - 2;
        int fill = (int) ((long) this.menu.energy() * inner / Math.max(1, this.menu.capacity()));
        if (fill > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ENERGY_X + 1, y + ENERGY_Y + 1 + inner - fill, ENERGY_FILL_U, ENERGY_FILL_V + inner - fill,
                    ENERGY_W - 2, fill, 256, 256);
        }
        // Progress: filled left to right.
        int pw = this.menu.progress() * PROGRESS_W / ChiselingMachineBlockEntity.TICKS;
        if (pw > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + PROGRESS_X, y + PROGRESS_Y, PROGRESS_FILL_U, PROGRESS_FILL_V, pw, PROGRESS_H, 256, 256);
        }
        // Status lamp.
        int lamp = this.menu.status().lampColor();
        g.fill(x + STATUS_X, y + STATUS_Y, x + STATUS_X + 8, y + STATUS_Y + 8, lamp);
        g.fill(x + STATUS_X + 1, y + STATUS_Y + 1, x + STATUS_X + 3, y + STATUS_Y + 3, 0xC0FFFFFF);
        // Redstone mode.
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + REDSTONE_X + 1, y + REDSTONE_Y + 1, REDSTONE_U + this.menu.redstoneMode().ordinal() * 16,
                REDSTONE_V, 16, 16, 256, 256);
        // The chosen variant for the input, beside the outputs.
        Item target = target();
        if (target != null) {
            g.fakeItem(new ItemStack(target), x + TARGET_X + 1, y + TARGET_Y + 1);
        }
        // The grid.
        for (int r = 0; r < ROWS && r + this.scroll < this.rows.size(); r++) {
            List<Cell> row = this.rows.get(r + this.scroll);
            for (int c = 0; c < row.size(); c++) {
                Cell cell = row.get(c);
                int cx = x + GRID_X + c * 18, cy = y + GRID_Y + r * 18;
                if (cell.back()) {
                    g.text(this.font, "<", cx + 6, cy + 5, TEXT, false);
                } else if (cell.item() != null) {
                    g.fakeItem(new ItemStack(cell.item()), cx + 1, cy + 1);
                }
                if (chosen(cell)) {
                    g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx, cy, CHOSEN_U, CHOSEN_V, 18, 18, 256, 256);
                }
                if (mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18) {
                    g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx, cy, HOVER_U, HOVER_V, 18, 18, 256, 256);
                }
            }
        }
        if (this.rows.isEmpty()) {
            Component empty = Component.translatable(KEY + emptyReason()).withColor(TEXT_DIM);
            List<net.minecraft.util.FormattedCharSequence> lines = this.font.split(empty, COLS * 18 - 8);
            for (int i = 0; i < lines.size() && i < 4; i++) {
                g.text(this.font, lines.get(i), x + GRID_X + 4, y + GRID_Y + 4 + i * 10, TEXT_DIM, false);
            }
        }
        // The scroll thumb.
        int max = maxScroll();
        int ty = y + SCROLL_Y + 1 + (max == 0 ? 0 : this.scroll * (SCROLL_H - 2 - THUMB_H) / max);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + SCROLL_X + 1, ty, THUMB_U + (max == 0 ? 10 : 0), THUMB_V, 8, THUMB_H, 256, 256);
    }

    /** Why the grid is empty. */
    private String emptyReason() {
        if (Variants.client().groups().isEmpty()) {
            return "no_groups";
        }
        if (active().isEmpty()) {
            return "no_tool";
        }
        if (!input().isEmpty()) {
            return this.query.isBlank() ? "no_group_for_input" : "no_match";
        }
        return this.query.isBlank() ? "no_group_for_tools" : "no_match";
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int room = STATUS_X - 6 - this.titleLabelX;
        int width = this.font.width(this.title);
        if (width > room) {
            float s = room / (float) width;
            g.pose().pushMatrix();
            g.pose().translate(this.titleLabelX, this.titleLabelY + (1 - s) * this.font.lineHeight / 2f);
            g.pose().scale(s, s);
            g.text(this.font, this.title, 0, 0, TEXT, false);
            g.pose().popMatrix();
        } else {
            g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        this.sideTab.render(g, this.font, this.leftPos, this.topPos, this.imageWidth, mouseX, mouseY);
        int mx = mouseX - this.leftPos, my = mouseY - this.topPos;
        if (in(mx, my, ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H)) {
            g.setTooltipForNextFrame(Component.translatable(KEY + "energy", NUM.format(this.menu.energy()), NUM.format(this.menu.capacity())), mouseX, mouseY);
        } else if (in(mx, my, STATUS_X - 2, STATUS_Y - 2, 12, 12)) {
            g.setTooltipForNextFrame(Component.translatable(this.menu.status().translationKey()), mouseX, mouseY);
        } else if (in(mx, my, REDSTONE_X, REDSTONE_Y, 18, 18)) {
            g.setTooltipForNextFrame(Component.translatable(KEY + "redstone", Component.translatable(this.menu.redstoneMode().translationKey())),
                    mouseX, mouseY);
        } else if (in(mx, my, TARGET_X, TARGET_Y, 18, 18)) {
            Item target = target();
            g.setTooltipForNextFrame(target == null ? Component.translatable(KEY + "target_none")
                    : Component.translatable(KEY + "target", new ItemStack(target).getHoverName()), mouseX, mouseY);
        } else {
            Cell cell = cellAt(mouseX, mouseY);
            if (cell != null) {
                List<Component> lines = new ArrayList<>();
                if (cell.back()) {
                    lines.add(Component.translatable(KEY + "back"));
                } else if (cell.item() != null && cell.group() != null) {
                    lines.add(new ItemStack(cell.item()).getHoverName());
                    lines.add(Component.translatable(KEY + "source." + cell.group().source()).withColor(TEXT_DIM));
                    lines.add(Component.translatable(KEY + (cell.opens() ? "hint_open" : chosen(cell) ? "hint_chosen" : "hint_choose")).withColor(TEXT_DIM));
                }
                g.setTooltipForNextFrame(this.font, lines, Optional.empty(), mouseX, mouseY);
            }
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    // --- input --------------------------------------------------------------------------------------------------------
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.sideTab.click(event.x(), event.y(), event.button(), this.leftPos, this.topPos, this.imageWidth)) {
            return true;
        }
        int mx = (int) event.x() - this.leftPos, my = (int) event.y() - this.topPos;
        if (in(mx, my, REDSTONE_X, REDSTONE_Y, 18, 18) && this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, ChiselingMachineMenu.BUTTON_REDSTONE);
            click();
            return true;
        }
        if (in(mx, my, SCROLL_X, SCROLL_Y, 10, SCROLL_H) && maxScroll() > 0) {
            this.draggingThumb = true;
            dragTo(event.y());
            return true;
        }
        Cell cell = cellAt(event.x(), event.y());
        if (cell != null) {
            boolean right = event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
            if (cell.back()) {
                this.browsing = null;
                this.scroll = 0;
            } else if (cell.opens() && cell.group() != null) {
                this.browsing = cell.group().key();
                this.scroll = 0;
            } else if (cell.group() != null && cell.item() != null) {
                boolean clear = right || chosen(cell);
                ClientPacketDistributor.sendToServer(new ACNetwork.Choose(this.menu.machine().getBlockPos(), cell.group().key(),
                        clear ? Optional.empty() : Optional.of(cell.item())));
            }
            click();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.draggingThumb) {
            dragTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingThumb = false;
        return super.mouseReleased(event);
    }

    private void dragTo(double mouseY) {
        double f = (mouseY - this.topPos - SCROLL_Y - THUMB_H / 2.0) / (SCROLL_H - THUMB_H);
        this.scroll = (int) Math.round(Math.max(0, Math.min(1, f)) * maxScroll());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (in((int) x - this.leftPos, (int) y - this.topPos, GRID_X, GRID_Y, COLS * 18 + 12, ROWS * 18)) {
            this.scroll = Math.max(0, Math.min(maxScroll(), this.scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // While typing a search, keys go to the box (the inventory key would close the screen otherwise).
        if (this.search != null && this.search.isFocused() && event.key() != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            return this.search.keyPressed(event) || true;
        }
        return super.keyPressed(event);
    }

    private void click() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        return super.hasClickedOutside(mx, my, xo, yo) && !this.sideTab.area(xo, yo, this.imageWidth).contains((int) mx, (int) my);
    }
}
