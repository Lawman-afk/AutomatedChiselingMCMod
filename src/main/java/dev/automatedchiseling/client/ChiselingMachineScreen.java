package dev.automatedchiseling.client;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.machine.ChiselingMachineMenu;
import dev.automatedchiseling.machine.MachineStatus;
import dev.automatedchiseling.network.ACNetwork;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.Variants;
import dev.automatedchiseling.port.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import dev.automatedchiseling.port.input.KeyEvent;
import dev.automatedchiseling.port.input.MouseButtonEvent;
import dev.automatedchiseling.port.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import dev.automatedchiseling.legacy.net.PacketDistributor;

/**
 * The machine's screen (DESIGN.md §4, §5), in Minecraft's own container style: the energy bar, the input, the arrow and
 * the outputs, the status lamp and the on/off switch along the top; under them the search box and a grid of the block
 * in the input's variants (as the stonecutter shows its results); the tool row; the inventory. A click chooses a
 * variant for the input's group; a click on the chosen one (or a right-click) clears it. Redstone and the faces are in
 * the config tab on the right.
 */
public class ChiselingMachineScreen extends AbstractContainerScreen<ChiselingMachineMenu> {
    @Override
    protected void renderBg(net.minecraft.client.gui.GuiGraphics gg_, float partial_, int mouseX_, int mouseY_) {}

    static final ResourceLocation TEXTURE = new ResourceLocation(AutomatedChiseling.MODID, "textures/gui/chiseler.png");
    private static final NumberFormat NUM = NumberFormat.getIntegerInstance(Locale.ROOT);
    private static final String KEY = AutomatedChiseling.MODID + ".screen.";
    /** Minecraft's container text colours. */
    private static final int TEXT = 0xFF404040, TEXT_LIGHT = 0xFFE0E0E0, TEXT_HINT = 0xFF8A8A8A;
    // Layout (mirrored from tools/gui.py).
    private static final int W = 176, H = 222;
    private static final int ENERGY_X = 8, ENERGY_Y = 18, ENERGY_W = 12, ENERGY_H = 92;
    private static final int ARROW_X = 46, ARROW_Y = 19, ARROW_W = 22, ARROW_H = 15, LAMP_X = 11, LAMP_Y = 7, LAMP_S = 6;
    private static final int POWER_X = 143, POWER_Y = 18, SEARCH_X = 26, SEARCH_Y = 40, SEARCH_W = 126, SEARCH_H = 12;
    private static final int GRID_X = 26, GRID_Y = 54, COLS = 7, ROWS = 3, TILE_W = 18, TILE_H = 18;
    /** The scroll bar's track (its frame: the grid's frame's height), and its thumb, a pixel wider than it on each side. */
    private static final int SCROLL_X = 157, SCROLL_Y = 53, SCROLL_W = 10, SCROLL_H = 56, THUMB_X = 156;
    private static final int TOOLS_X = 8, TOOLS_Y = 114, GHOST_U = 180, GHOST_V = 112;
    private static final int ENERGY_FILL_U = 180, ENERGY_FILL_V = 0, POWER_U = 192, POWER_V = 0, POWER_S = 16, THUMB_W = 12, THUMB_H = 15;
    private static final int ARROW_FILL_U = 192, ARROW_FILL_V = 18, TILE_U = 180, TILE_V = 92;
    // Vanilla's own sprites: the stonecutter's scroll bar, the button.
    private static final ResourceLocation SCROLLER = new ResourceLocation("container/stonecutter/scroller");
    private static final ResourceLocation SCROLLER_OFF = new ResourceLocation("container/stonecutter/scroller_disabled");
    static final ResourceLocation BUTTON = new ResourceLocation("widget/button");
    static final ResourceLocation BUTTON_OVER = new ResourceLocation("widget/button_highlighted");
    static final ResourceLocation BUTTON_DOWN = new ResourceLocation("widget/button_disabled");

    /** One tile of the grid: a variant of a group. */
    private record Cell(Group group, Item item) {}

    private final SideConfigTab sideTab;
    private @Nullable EditBox search;
    private String query = "";
    private int scroll;
    private boolean draggingThumb;
    private List<List<Cell>> rows = List.of();
    /**
     * The block the grid shows: the input's, kept after the input empties until the screen closes, so the grid does not
     * flash as stacks come and go (and a choice can be changed between them).
     */
    private @Nullable Item shown;

    public ChiselingMachineScreen(ChiselingMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.sideTab = new SideConfigTab(menu);
        this.titleLabelX = 26;                             // in line with the slots and the grid
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.search = new EditBox(this.font, this.leftPos + SEARCH_X + 2, this.topPos + SEARCH_Y + 2, SEARCH_W - 4, SEARCH_H - 2,
                Component.translatable(KEY + "search"));
        this.search.setBordered(false);
        this.search.setMaxLength(50);
        this.search.setTextColor(TEXT_LIGHT);
        this.search.setHint(Component.translatable(KEY + "search").withStyle(s_ -> s_.withColor(TEXT_HINT)));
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

    /** The rows: the variants of each group the input belongs to, each group starting a row of its own. */
    private void layoutCells() {
        List<List<Cell>> out = new ArrayList<>();
        ItemStack input = input();
        if (!input.isEmpty()) {
            this.shown = input.getItem();
        }
        if (this.shown != null) {
            for (Group g : Variants.client().groupsFor(this.shown, active())) {
                List<Cell> row = new ArrayList<>();
                for (Item item : g.members()) {
                    if (g.oneWay() && item == dev.automatedchiseling.legacy.J21.first(g.members()) || !matches(item)) {
                        continue;                         // a one-way group's input isn't something to choose
                    }
                    row.add(new Cell(g, item));
                    if (row.size() == COLS) {
                        out.add(row);
                        row = new ArrayList<>();
                    }
                }
                if (!row.isEmpty()) {
                    out.add(row);
                }
            }
        }
        this.rows = out;
        this.scroll = Math.max(0, Math.min(this.scroll, maxScroll()));
    }

    /** Opens or closes the config tab (the Lab's pictures). */
    public static void setConfigTabOpen(boolean open) {
        SideConfigTab.setOpen(open);
    }

    /** How many tiles the grid has now (the Lab's check that it fills). */
    public int cellsShown() {
        return this.rows.stream().mapToInt(List::size).sum();
    }

    private int maxScroll() {
        return Math.max(0, this.rows.size() - ROWS);
    }

    private @Nullable Cell cellAt(double mx, double my) {
        if (mx < this.leftPos + GRID_X || my < this.topPos + GRID_Y) {
            return null;
        }
        int cx = (int) ((mx - this.leftPos - GRID_X) / TILE_W), cy = (int) ((my - this.topPos - GRID_Y) / TILE_H);
        if (cx >= COLS || cy >= ROWS) {
            return null;
        }
        int r = cy + this.scroll;
        return r < this.rows.size() && cx < this.rows.get(r).size() ? this.rows.get(r).get(cx) : null;
    }

    private boolean chosen(Cell c) {
        return this.menu.machine().choices().get(c.group().key()) == c.item();
    }

    // --- drawing ------------------------------------------------------------------------------------------------------
    public void renderBackground(net.minecraft.client.gui.GuiGraphics gg_, int mouseX, int mouseY, float partial) { GuiGraphicsExtractor g = new GuiGraphicsExtractor(gg_);
        super.renderBackground(g.unwrap());
        layoutCells();
        int x = this.leftPos, y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, W, H, 256, 256);
        int inner = ENERGY_H - 2;
        int fill = (int) ((long) this.menu.energy() * inner / Math.max(1, this.menu.capacity()));
        if (fill > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ENERGY_X + 1, y + ENERGY_Y + 1 + inner - fill, ENERGY_FILL_U, ENERGY_FILL_V + inner - fill,
                    ENERGY_W - 2, fill, 256, 256);
        }
        int aw = this.menu.progress() * ARROW_W / this.menu.maxProgress();
        if (aw > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ARROW_X, y + ARROW_Y, ARROW_FILL_U, ARROW_FILL_V, aw, ARROW_H, 256, 256);
        }
        MachineStatus status = this.menu.status();
        lamp(g, x + LAMP_X, y + LAMP_Y, status.lampColor());
        // The on/off switch: a button with the power sign, green on, red off.
        boolean overPower = in(mouseX - x, mouseY - y, POWER_X, POWER_Y, 18, 18);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, overPower ? BUTTON_OVER : BUTTON, x + POWER_X, y + POWER_Y, 18, 18);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + POWER_X + 1, y + POWER_Y, POWER_U + (this.menu.enabled() ? 0 : 18), POWER_V,
                POWER_S, POWER_S, 256, 256);
        // The tool slots' chisel, only in the empty ones.
        for (int i = 0; i < ChiselingMachineBlockEntity.TOOL_SLOTS; i++) {
            if (this.menu.machine().inventory().getItem(i).isEmpty()) {
                g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + TOOLS_X + i * 18, y + TOOLS_Y, GHOST_U, GHOST_V, 16, 16, 256, 256);
            }
        }
        // The grid: raised tiles, the chosen one pressed in with a green edge.
        for (int r = 0; r < ROWS && r + this.scroll < this.rows.size(); r++) {
            List<Cell> row = this.rows.get(r + this.scroll);
            for (int c = 0; c < row.size(); c++) {
                Cell cell = row.get(c);
                int cx = x + GRID_X + c * TILE_W, cy = y + GRID_Y + r * TILE_H;
                boolean over = mouseX >= cx && mouseX < cx + TILE_W && mouseY >= cy && mouseY < cy + TILE_H;
                g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx, cy, TILE_U + (chosen(cell) ? 40 : over ? 20 : 0), TILE_V, TILE_W, TILE_H, 256, 256);
                g.fakeItem(new ItemStack(cell.item()), cx + 1, cy + 1);
            }
        }
        if (this.rows.isEmpty()) {
            List<FormattedCharSequence> lines = this.font.split(Component.translatable(KEY + emptyReason()), COLS * TILE_W - 8);
            for (int i = 0; i < lines.size() && i < 4; i++) {
                g.text(this.font, lines.get(i), x + GRID_X + 4, y + GRID_Y + 5 + i * 11, TEXT_HINT, false);
            }
        }
        int max = maxScroll();
        int ty = y + SCROLL_Y + 1 + (max == 0 ? 0 : this.scroll * (SCROLL_H - 2 - THUMB_H) / max);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, max == 0 ? SCROLLER_OFF : SCROLLER, x + THUMB_X, ty, THUMB_W, THUMB_H);
    }

    /**
     * The status lamp, 6 x 6: its colour lit from the top left, a lighter middle shading to a darker rim (a lamp's glass, no
     * white glint).
     */
    private static void lamp(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int py = 0; py < LAMP_S; py++) {
            for (int px = 0; px < LAMP_S; px++) {
                double d = Math.hypot(px + 0.5 - 2.6, py + 0.5 - 2.6) / 4.2;   // 0 in the light, toward 1 at the far rim
                g.fill(x + px, y + py, x + px + 1, y + py + 1, shade(color, 1.35 - 0.75 * Math.min(1, d)));
            }
        }
    }

    private static int shade(int argb, double k) {
        int r = (int) Math.min(255, ((argb >> 16) & 0xFF) * k), gr = (int) Math.min(255, ((argb >> 8) & 0xFF) * k), b = (int) Math.min(255, (argb & 0xFF) * k);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** Why the grid is empty. */
    private String emptyReason() {
        if (active().isEmpty()) {
            return "no_tool";
        }
        if (this.shown == null) {
            return "put_block_in";
        }
        return this.query.isBlank() ? "no_group_for_input" : "no_match";
    }

    @Override
    protected void renderLabels(net.minecraft.client.gui.GuiGraphics gg_, int mouseX, int mouseY) { GuiGraphicsExtractor g = new GuiGraphicsExtractor(gg_);
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT, false);
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics gg_, int mouseX, int mouseY, float partial) { GuiGraphicsExtractor g = new GuiGraphicsExtractor(gg_);
        this.renderBackground(g.unwrap(), mouseX, mouseY, partial);   // (1.20.1's Screen.render draws no background)
        super.render(g.unwrap(), mouseX, mouseY, partial);
        this.sideTab.render(g, this.font, this.leftPos, this.topPos, this.imageWidth, mouseX, mouseY);
        int mx = mouseX - this.leftPos, my = mouseY - this.topPos;
        if (in(mx, my, ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H)) {
            g.setTooltipForNextFrame(Component.translatable(KEY + "energy", NUM.format(this.menu.energy()), NUM.format(this.menu.capacity())), mouseX, mouseY);
        } else if (in(mx, my, LAMP_X - 1, LAMP_Y - 1, LAMP_S + 2, LAMP_S + 2) || in(mx, my, ARROW_X, ARROW_Y, ARROW_W, ARROW_H)) {
            g.setTooltipForNextFrame(Component.translatable(this.menu.status().translationKey()), mouseX, mouseY);
        } else if (in(mx, my, POWER_X, POWER_Y, 18, 18)) {
            g.setTooltipForNextFrame(this.font, List.of(Component.translatable(KEY + (this.menu.enabled() ? "power_on" : "power_off")),
                    Component.translatable(KEY + "power_hint").withStyle(s_ -> s_.withColor(TEXT_HINT))), Optional.empty(), mouseX, mouseY);
        } else {
            Cell cell = cellAt(mouseX, mouseY);
            if (cell != null) {
                g.setTooltipForNextFrame(this.font, List.of(new ItemStack(cell.item()).getHoverName(),
                        Component.translatable(KEY + "source." + cell.group().source()).withStyle(s_ -> s_.withColor(TEXT_HINT)),
                        Component.translatable(KEY + (chosen(cell) ? "hint_chosen" : "hint_choose")).withStyle(s_ -> s_.withColor(TEXT_HINT))), Optional.empty(), mouseX, mouseY);
            }
        }
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    // --- input --------------------------------------------------------------------------------------------------------
    @Override
    public boolean mouseClicked(double mouseX_, double mouseY_, int button_) { MouseButtonEvent event = new MouseButtonEvent(mouseX_, mouseY_, button_); boolean doubleClick = false;
        if (this.sideTab.click(event.x(), event.y(), event.button(), this.leftPos, this.topPos, this.imageWidth)) {
            return true;
        }
        int mx = (int) event.x() - this.leftPos, my = (int) event.y() - this.topPos;
        if (in(mx, my, POWER_X, POWER_Y, 18, 18) && this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, ChiselingMachineMenu.BUTTON_POWER);
            click();
            return true;
        }
        if (in(mx, my, THUMB_X, SCROLL_Y, THUMB_W, SCROLL_H) && maxScroll() > 0) {
            this.draggingThumb = true;
            dragTo(event.y());
            return true;
        }
        Cell cell = cellAt(event.x(), event.y());
        if (cell != null) {
            boolean clear = event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT || chosen(cell);
            PacketDistributor.sendToServer(new ACNetwork.Choose(this.menu.machine().getBlockPos(), cell.group().key(),
                    clear ? Optional.empty() : Optional.of(cell.item())));
            click();
            return true;
        }
        return super.mouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(double mouseX_, double mouseY_, int button_, double dx, double dy) { MouseButtonEvent event = new MouseButtonEvent(mouseX_, mouseY_, button_);
        if (this.draggingThumb) {
            dragTo(event.y());
            return true;
        }
        return super.mouseDragged(event.x(), event.y(), event.button(), dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX_, double mouseY_, int button_) { MouseButtonEvent event = new MouseButtonEvent(mouseX_, mouseY_, button_);
        this.draggingThumb = false;
        return super.mouseReleased(event.x(), event.y(), event.button());
    }

    private void dragTo(double mouseY) {
        double f = (mouseY - this.topPos - SCROLL_Y - 1 - THUMB_H / 2.0) / (SCROLL_H - 2 - THUMB_H);
        this.scroll = (int) Math.round(Math.max(0, Math.min(1, f)) * maxScroll());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollY) { double scrollX = 0;
        if (in((int) x - this.leftPos, (int) y - this.topPos, GRID_X, GRID_Y, THUMB_X + THUMB_W - GRID_X, ROWS * TILE_H)) {
            this.scroll = Math.max(0, Math.min(maxScroll(), this.scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(x, y, scrollY);
    }

    @Override
    public boolean keyPressed(int key_, int scancode_, int modifiers_) { KeyEvent event = new KeyEvent(key_, scancode_, modifiers_);
        // While typing a search, keys go to the box (the inventory key would close the screen otherwise).
        if (this.search != null && this.search.isFocused() && event.key() != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            return this.search.keyPressed(event.key(), event.scancode(), event.modifiers()) || true;
        }
        return super.keyPressed(event.key(), event.scancode(), event.modifiers());
    }

    private void click() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo, int button_) {
        return super.hasClickedOutside(mx, my, xo, yo, button_) && !this.sideTab.area(xo, yo, this.imageWidth).contains((int) mx, (int) my);
    }
}
