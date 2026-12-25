package de.ionnetwork.client.screenshots;

import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonBrandText;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.List;

/**
 * The game's screenshots, newest first: a heading per day over rows of thumbnails, laid out by
 * {@link ScreenshotGrid}. Pointing at one shows its name, time and size under the title; a click
 * opens it in {@link ScreenshotViewScreen}. Framed like the ION Client settings (and vanilla's
 * option screens): a header, a darker band that scrolls, a footer with the buttons.
 */
public class ScreenshotsScreen extends GuiScreen {

    private static final int DONE = 1;
    private static final int FOLDER = 2;
    /** Space between the band's edges and the first and last row. */
    private static final int PADDING = 6;
    private static final int MIN_BAR_HEIGHT = 16;

    private final GuiScreen parent;
    private ShotTextures textures;
    private List<Screenshots.Shot> shots;
    private ScreenshotGrid grid;
    private int scroll;
    private int scaleFactor = 1;
    /** Where in the scrollbar's handle the drag took hold, or -1 when it is not being dragged. */
    private int barGrab = -1;
    /** Set while the full view takes over, which keeps the thumbnails for the way back. */
    private boolean keepTextures;
    /** A screenshot to bring into view once the list is laid out (the one the full view was left on). */
    private int reveal = -1;
    /** A screenshot to open as soon as the list is read (from chat's "Saved screenshot" link). */
    private File openFirst;

    public ScreenshotsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** Opens straight on {@code file}. */
    public ScreenshotsScreen(GuiScreen parent, File file) {
        this.parent = parent;
        this.openFirst = file;
    }

    @Override
    public void initGui() {
        if (textures == null || textures.closed()) {
            textures = new ShotTextures(mc.mcDataDir);
            shots = null;
        }
        scaleFactor = new ScaledResolution(mc).getScaleFactor();
        grid = null;
        barGrab = -1;
        buttonList.clear();
        int y = IonSettingsMenu.doneY(height);
        buttonList.add(new GuiButton(FOLDER, width / 2 - 154, y, 150, IonSettingsMenu.BUTTON_HEIGHT, "Open Folder"));
        buttonList.add(new GuiButton(DONE, width / 2 + 4, y, 150, IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.done")));
    }

    @Override
    public void onGuiClosed() {
        if (!keepTextures && textures != null) {
            textures.close();
        }
        keepTextures = false;
    }

    /** Called by the full view on the way back: the list scrolls to the screenshot it was left on. */
    void reveal(int index) {
        reveal = index;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == DONE) {
            mc.displayGuiScreen(parent);
        } else if (button.id == FOLDER) {
            File folder = ScreenshotsGame.folder();
            folder.mkdirs();
            ScreenshotsGame.open(folder);
        }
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
        mc.displayGuiScreen(new ScreenshotViewScreen(this, textures, shots, index));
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
    private int hovered(int mouseX, int mouseY) {
        if (grid == null || mouseY < bandTop() || mouseY >= bandBottom() || mouseX >= width - ScreenshotGrid.SCROLLBAR_WIDTH) {
            return -1;
        }
        return grid.tileAt(mouseX - gridLeft(), mouseY - gridTop());
    }

    @Override
    public void updateScreen() {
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
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        textures.update();
        prepare();

        int top = bandTop();
        int bottom = bandBottom();
        drawRect(0, top, width, bottom, IonSettingsMenu.BAND_FILL);
        int hovered = barGrab >= 0 ? -1 : hovered(mouseX, mouseY);
        if (shots == null) {
            drawCenteredString(fontRendererObj, "Loading...", width / 2, (top + bottom) / 2 - 4, IonSettingsMenu.HEADING_COLOR);
        } else if (shots.isEmpty()) {
            String key = GameSettings.getKeyDisplayString(mc.gameSettings.keyBindScreenshot.getKeyCode());
            drawCenteredString(fontRendererObj, "No screenshots yet. Press " + key + " to take one.", width / 2, (top + bottom) / 2 - 4,
                    IonSettingsMenu.HEADING_COLOR);
        } else {
            drawGrid(top, bottom, hovered);
            drawScrollbar(top, bottom);
        }
        IonBrandText.drawGradientLine(0, top - IonSettingsMenu.SEPARATOR_HEIGHT, width, top, width);
        drawRect(0, bottom, width, bottom + 1, IonSettingsMenu.FOOTER_LINE_DARK);
        drawRect(0, bottom + 1, width, bottom + 2, IonSettingsMenu.FOOTER_LINE_LIGHT);

        // Vanilla's two-line header (as in Resource Packs): the title, and a grey line under it.
        drawCenteredString(fontRendererObj, Screenshots.TITLE, width / 2, 8, 0xFFFFFF);
        if (shots != null) {
            String line = hovered >= 0 ? Screenshots.listLine(shots.get(hovered)) : Screenshots.summary(shots);
            drawCenteredString(fontRendererObj, fontRendererObj.trimStringToWidth(line, width - 16), width / 2, 19, IonSettingsMenu.HEADING_COLOR);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawGrid(int top, int bottom, int hovered) {
        int left = gridLeft();
        int gridTop = gridTop();
        // Rows scroll under the header and footer: nothing is drawn outside the band.
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(0, (height - bottom) * scaleFactor, mc.displayWidth, (bottom - top) * scaleFactor);
        for (ScreenshotGrid.Heading heading : grid.headings) {
            int y = gridTop + heading.y;
            if (y + ScreenshotGrid.HEADING_HEIGHT > top && y < bottom) {
                fontRendererObj.drawStringWithShadow(heading.text, left, y, IonSettingsMenu.HEADING_COLOR);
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
                drawRect(x - 1, y - 1, x + grid.tileWidth + 1, y + grid.tileHeight + 1, 0xFFFFFFFF);
            }
            drawRect(x, y, x + grid.tileWidth, y + grid.tileHeight, 0xFF101010);
            ShotTextures.Tex tex = textures.thumb(shot);
            if (tex != null) {
                int[] crop = grid.crop(tex.width, tex.height);
                ShotTextures.draw(tex, x, y, grid.tileWidth, grid.tileHeight, crop[0], crop[1], crop[2], crop[3]);
            } else if (textures.broken(shot)) {
                drawCenteredString(fontRendererObj, "?", x + grid.tileWidth / 2, y + grid.tileHeight / 2 - 4, IonSettingsMenu.HEADING_COLOR);
            }
        }
        textures.showing(showing);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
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

    /** Vanilla's list scrollbar, at the right edge. */
    private void drawScrollbar(int top, int bottom) {
        int[] bar = bar();
        if (bar == null) {
            return;
        }
        int x = width - ScreenshotGrid.SCROLLBAR_WIDTH;
        drawRect(x, top, width, bottom, 0xFF000000);
        drawRect(x, bar[1], width, bar[1] + bar[0], 0xFF808080);
        drawRect(x, bar[1], width - 1, bar[1] + bar[0] - 1, 0xFFC0C0C0);
    }

    private void scrollBy(int amount) {
        if (grid != null) {
            scroll = grid.clampScroll(scroll + amount, viewHeight());
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && grid != null) {
            scrollBy((wheel > 0 ? -1 : 1) * (grid.tileHeight + ScreenshotGrid.GAP) * 2 / 3);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0 || grid == null || mouseY < bandTop() || mouseY >= bandBottom()) {
            return;
        }
        int[] bar = bar();
        if (bar != null && mouseX >= width - ScreenshotGrid.SCROLLBAR_WIDTH) {
            // On the handle: drag it from where it was taken. Beside it: the handle jumps there.
            barGrab = mouseY >= bar[1] && mouseY < bar[1] + bar[0] ? mouseY - bar[1] : bar[0] / 2;
            dragBar(mouseY);
            return;
        }
        int index = hovered(mouseX, mouseY);
        if (index >= 0) {
            ScreenshotsGame.playClick();
            openView(index);
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (barGrab >= 0) {
            dragBar(mouseY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        barGrab = -1;
        super.mouseReleased(mouseX, mouseY, state);
    }

    private void dragBar(int mouseY) {
        int[] bar = bar();
        if (bar == null) {
            return;
        }
        int room = bandBottom() - bandTop() - bar[0];
        if (room > 0) {
            scroll = grid.clampScroll((int) ((long) (mouseY - bandTop() - barGrab) * maxScroll() / room), viewHeight());
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        int page = viewHeight();
        switch (keyCode) {
            case Keyboard.KEY_ESCAPE:
                mc.displayGuiScreen(parent);
                break;
            case Keyboard.KEY_UP:
                scrollBy(-(grid == null ? 0 : grid.tileHeight + ScreenshotGrid.GAP));
                break;
            case Keyboard.KEY_DOWN:
                scrollBy(grid == null ? 0 : grid.tileHeight + ScreenshotGrid.GAP);
                break;
            case Keyboard.KEY_PRIOR:
                scrollBy(-page);
                break;
            case Keyboard.KEY_NEXT:
                scrollBy(page);
                break;
            case Keyboard.KEY_HOME:
                scrollBy(-Integer.MAX_VALUE / 2);
                break;
            case Keyboard.KEY_END:
                scrollBy(Integer.MAX_VALUE / 2);
                break;
            default:
                break;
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
