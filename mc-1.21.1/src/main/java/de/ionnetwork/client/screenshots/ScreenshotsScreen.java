package de.ionnetwork.client.screenshots;

import com.mojang.blaze3d.systems.RenderSystem;
import de.ionnetwork.client.IonSettingsMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.List;

/**
 * The game's screenshots, newest first: a heading per day over rows of thumbnails, laid out by
 * {@link ScreenshotGrid}. Pointing at one shows its name, time and size under the title; a click
 * opens it in {@link ScreenshotViewScreen}. Framed like the ION Client settings (and vanilla's
 * option screens): a header, a darker band that scrolls, a footer with the buttons. Same layout
 * and words as the 1.8.9 screen.
 */
public class ScreenshotsScreen extends Screen {

    // AbstractSelectionList keeps these private; the band is drawn like one of its lists.
    private static final ResourceLocation LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    /** Space between the band's edges and the first and last row. */
    private static final int PADDING = 6;
    private static final int MIN_BAR_HEIGHT = 16;

    private final Screen parent;
    private ShotTextures textures;
    private List<Screenshots.Shot> shots;
    private ScreenshotGrid grid;
    private int scroll;
    /** Wheel movement not yet turned into whole pixels (touchpads scroll in small fractions). */
    private double scrollRest;
    /** Where in the scrollbar's handle the drag took hold, or -1 when it is not being dragged. */
    private int barGrab = -1;
    /** Set while the full view takes over, which keeps the thumbnails for the way back. */
    private boolean keepTextures;
    /** A screenshot to bring into view once the list is laid out (the one the full view was left on). */
    private int reveal = -1;
    /** A screenshot to open as soon as the list is read (from chat's "Saved screenshot" link). */
    private File openFirst;

    public ScreenshotsScreen(Screen parent) {
        super(Component.literal(Screenshots.TITLE));
        this.parent = parent;
    }

    /** Opens straight on {@code file}. */
    public ScreenshotsScreen(Screen parent, File file) {
        this(parent);
        this.openFirst = file;
    }

    @Override
    protected void init() {
        if (textures == null || textures.closed()) {
            textures = new ShotTextures(minecraft.gameDirectory);
            shots = null;
        }
        grid = null;
        barGrab = -1;
        int y = IonSettingsMenu.doneY(height);
        addRenderableWidget(Button.builder(Component.literal("Open Folder"), button -> {
            File folder = ScreenshotsClient.folder();
            folder.mkdirs();
            Util.getPlatform().openFile(folder);
        }).bounds(width / 2 - 154, y, 150, IonSettingsMenu.BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 4, y, 150, IonSettingsMenu.BUTTON_HEIGHT).build());
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        if (!keepTextures && textures != null) {
            textures.close();
        }
        keepTextures = false;
    }

    /** Called by the full view on the way back: the list scrolls to the screenshot it was left on. */
    void reveal(int index) {
        reveal = index;
    }

    private int bandTop() {
        return IonSettingsMenu.HEADER_HEIGHT;
    }

    private int bandBottom() {
        return height - IonSettingsMenu.FOOTER_HEIGHT;
    }

    /** The height the rows scroll in: the band without its padding. */
    private int viewHeight() {
        return bandBottom() - bandTop() - 2 * PADDING;
    }

    private int maxScroll() {
        return grid == null ? 0 : Math.max(0, grid.height - viewHeight());
    }

    private int gridLeft() {
        return (width - grid.width) / 2;
    }

    /** The top of the grid's contents on screen, scrolled. */
    private int gridTop() {
        return bandTop() + PADDING - scroll;
    }

    private void openView(int index) {
        keepTextures = true;
        minecraft.setScreen(new ScreenshotViewScreen(this, textures, shots, index));
    }

    /** The list as it is once the folder has been read; lays it out when the screen's size changed. */
    private void prepare() {
        if (shots == null) {
            shots = textures.shots();
            if (shots == null) {
                return;
            }
            grid = null;
        }
        if (grid == null) {
            grid = ScreenshotGrid.layout(shots, width - 2 * ScreenshotGrid.MARGIN, System.currentTimeMillis());
            scroll = grid.clampScroll(scroll, viewHeight());
        }
        if (reveal >= 0) {
            scroll = grid.scrollTo(reveal, scroll, viewHeight());
            reveal = -1;
        }
    }

    /** The screenshot under the mouse, or -1. */
    private int hovered(double mouseX, double mouseY) {
        if (grid == null || mouseY < bandTop() || mouseY >= bandBottom() || mouseX >= width - ScreenshotGrid.SCROLLBAR_WIDTH) {
            return -1;
        }
        return grid.tileAt((int) Math.floor(mouseX) - gridLeft(), (int) Math.floor(mouseY) - gridTop());
    }

    @Override
    public void tick() {
        // Opening a screen is not for the middle of a frame, so the chat link's screenshot is opened here.
        if (openFirst != null && textures != null && textures.shots() != null) {
            File wanted = openFirst;
            openFirst = null;
            prepare();
            for (int i = 0; i < shots.size(); i++) {
                if (shots.get(i).file.getName().equals(wanted.getName())) {
                    openView(i);
                    return;
                }
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        boolean inWorld = minecraft.level != null;
        int top = bandTop();
        int bottom = bandBottom();
        Screen.renderMenuBackgroundTexture(graphics, inWorld ? INWORLD_LIST_BACKGROUND : LIST_BACKGROUND, 0, top, 0.0F, 0.0F, width, bottom - top);
        RenderSystem.enableBlend();
        graphics.blit(inWorld ? Screen.INWORLD_FOOTER_SEPARATOR : Screen.FOOTER_SEPARATOR, 0, bottom, 0.0F, 0.0F, width, 2, 32, 2);
        RenderSystem.disableBlend();
        // In place of vanilla's grey header separator: the logo gradient, swept across the screen.
        for (int x = 0; x < width; x++) {
            graphics.fill(x, top - IonSettingsMenu.SEPARATOR_HEIGHT, x + 1, top, IonSettingsMenu.separatorColor(x, width));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        textures.update();
        prepare();

        int top = bandTop();
        int bottom = bandBottom();
        int hovered = barGrab >= 0 ? -1 : hovered(mouseX, mouseY);
        if (shots == null) {
            graphics.drawCenteredString(font, "Loading...", width / 2, (top + bottom) / 2 - 4, IonSettingsMenu.HEADING_COLOR);
        } else if (shots.isEmpty()) {
            String key = minecraft.options.keyScreenshot.getTranslatedKeyMessage().getString();
            graphics.drawCenteredString(font, "No screenshots yet. Press " + key + " to take one.", width / 2, (top + bottom) / 2 - 4,
                    IonSettingsMenu.HEADING_COLOR);
        } else {
            drawGrid(graphics, top, bottom, hovered);
            drawScrollbar(graphics, top, bottom);
        }

        // Vanilla's two-line header (as in Resource Packs): the title, and a grey line under it.
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        if (shots != null) {
            String line = hovered >= 0 ? Screenshots.listLine(shots.get(hovered)) : Screenshots.summary(shots);
            graphics.drawCenteredString(font, font.plainSubstrByWidth(line, width - 16), width / 2, 19, IonSettingsMenu.HEADING_COLOR);
        }
    }

    private void drawGrid(GuiGraphics graphics, int top, int bottom, int hovered) {
        int left = gridLeft();
        int gridTop = gridTop();
        // Rows scroll under the header and footer: nothing is drawn outside the band.
        graphics.enableScissor(0, top, width, bottom);
        for (ScreenshotGrid.Heading heading : grid.headings) {
            int y = gridTop + heading.y;
            if (y + ScreenshotGrid.HEADING_HEIGHT > top && y < bottom) {
                graphics.drawString(font, heading.text, left, y, IonSettingsMenu.HEADING_COLOR, true);
            }
        }
        int showing = 0;
        for (ScreenshotGrid.Tile tile : grid.tiles) {
            int x = left + tile.x;
            int y = gridTop + tile.y;
            if (y + grid.tileHeight <= top || y >= bottom) {
                continue;
            }
            showing++;
            Screenshots.Shot shot = shots.get(tile.index);
            if (tile.index == hovered) {
                graphics.fill(x - 1, y - 1, x + grid.tileWidth + 1, y + grid.tileHeight + 1, 0xFFFFFFFF);
            }
            graphics.fill(x, y, x + grid.tileWidth, y + grid.tileHeight, 0xFF101010);
            ShotTextures.Tex tex = textures.thumb(shot);
            if (tex != null) {
                int[] crop = grid.crop(tex.width, tex.height);
                ShotTextures.draw(graphics, tex, x, y, grid.tileWidth, grid.tileHeight, crop[0], crop[1], crop[2], crop[3]);
            } else if (textures.broken(shot)) {
                graphics.drawCenteredString(font, "?", x + grid.tileWidth / 2, y + grid.tileHeight / 2 - 4, IonSettingsMenu.HEADING_COLOR);
            }
        }
        textures.showing(showing);
        graphics.disableScissor();
    }

    /** The handle's height and top edge, or null when everything fits. */
    private int[] bar() {
        int max = maxScroll();
        if (max <= 0) {
            return null;
        }
        int track = bandBottom() - bandTop();
        int barHeight = Math.max(MIN_BAR_HEIGHT, Math.min(track, (int) ((long) track * track / (grid.height + 2 * PADDING))));
        return new int[]{barHeight, bandTop() + (int) ((long) scroll * (track - barHeight) / max)};
    }

    /** The list scrollbar of older versions (as on the 1.8.9 screen), at the right edge. */
    private void drawScrollbar(GuiGraphics graphics, int top, int bottom) {
        int[] bar = bar();
        if (bar == null) {
            return;
        }
        int x = width - ScreenshotGrid.SCROLLBAR_WIDTH;
        graphics.fill(x, top, width, bottom, 0xFF000000);
        graphics.fill(x, bar[1], width, bar[1] + bar[0], 0xFF808080);
        graphics.fill(x, bar[1], width - 1, bar[1] + bar[0] - 1, 0xFFC0C0C0);
    }

    private void scrollBy(int amount) {
        if (grid != null) {
            scroll = grid.clampScroll(scroll + amount, viewHeight());
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (grid == null || scrollY == 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        scrollRest -= scrollY * ((grid.tileHeight + ScreenshotGrid.GAP) * 2 / 3);
        int whole = (int) scrollRest;
        scrollRest -= whole;
        scrollBy(whole);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || grid == null || mouseY < bandTop() || mouseY >= bandBottom()) {
            return false;
        }
        int[] bar = bar();
        if (bar != null && mouseX >= width - ScreenshotGrid.SCROLLBAR_WIDTH) {
            // On the handle: drag it from where it was taken. Beside it: the handle jumps there.
            barGrab = mouseY >= bar[1] && mouseY < bar[1] + bar[0] ? (int) mouseY - bar[1] : bar[0] / 2;
            dragBar(mouseY);
            return true;
        }
        int index = hovered(mouseX, mouseY);
        if (index >= 0) {
            ScreenshotsClient.playClick();
            openView(index);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (barGrab >= 0) {
            dragBar(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        barGrab = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void dragBar(double mouseY) {
        int[] bar = bar();
        if (bar == null) {
            return;
        }
        int room = bandBottom() - bandTop() - bar[0];
        if (room > 0) {
            scroll = grid.clampScroll((int) ((long) ((int) mouseY - bandTop() - barGrab) * maxScroll() / room), viewHeight());
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int row = grid == null ? 0 : grid.tileHeight + ScreenshotGrid.GAP;
        switch (keyCode) {
            case GLFW.GLFW_KEY_UP:
                scrollBy(-row);
                return true;
            case GLFW.GLFW_KEY_DOWN:
                scrollBy(row);
                return true;
            case GLFW.GLFW_KEY_PAGE_UP:
                scrollBy(-viewHeight());
                return true;
            case GLFW.GLFW_KEY_PAGE_DOWN:
                scrollBy(viewHeight());
                return true;
            case GLFW.GLFW_KEY_HOME:
                scrollBy(-Integer.MAX_VALUE / 2);
                return true;
            case GLFW.GLFW_KEY_END:
                scrollBy(Integer.MAX_VALUE / 2);
                return true;
            default:
                return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    /** For the dev autotest: opens the full view on the newest screenshot, if the list is read and has one. */
    public boolean openNewest() {
        if (shots == null || shots.isEmpty()) {
            return false;
        }
        openView(0);
        return true;
    }
}
