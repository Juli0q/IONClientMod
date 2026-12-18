package de.ionnetwork.client.laby;

import de.ionnetwork.client.IonCoins;
import de.ionnetwork.client.IonCoinsApi;
import de.ionnetwork.client.IonBrand;
import net.labymod.api.Laby;
import net.labymod.api.client.gfx.pipeline.renderer.text.FontFlags;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.gui.mouse.MutableMouse;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.state.RoundedData;
import net.labymod.api.client.gui.screen.state.ScreenCanvas;
import net.labymod.api.client.gui.window.Window;
import net.labymod.api.client.gfx.pipeline.renderer.text.TextRenderer;
import net.labymod.api.client.resources.ResourceLocation;
import net.labymod.api.client.session.Session;
import net.labymod.api.event.Phase;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.gui.screen.title.TitleScreenRenderEvent;
import net.labymod.api.event.client.render.ScreenRenderEvent;

/**
 * The player's ION Coins on LabyMod's main menu: a small "ION | coin balance" pill in the
 * bottom-right corner, styled after LabyMod's own buttons. Hidden until the balance is known, and
 * when the account has no ION profile.
 *
 * <p>LabyMod collects a screen's drawing on a canvas, so the badge is submitted there at the end
 * of the frame. TitleScreenRenderEvent marks the frames that belong to the main menu.
 */
public class CoinsBadge {

  private static final Icon COIN = Icon.texture(ResourceLocation.create("ionclient", "textures/gui/coin_hd.png"));
  private static final Icon STAR = Icon.texture(ResourceLocation.create("ionclient", "textures/gui/ion_star.png"));

  // A pill in the style of LabyMod's menu buttons: dark, see-through, rounded, with a periwinkle
  // edge so it reads as ION's at a glance.
  private static final String LABEL = "ION";
  private static final String TOOLTIP = "Your ION Coins on " + IonBrand.SERVER_ADDRESS;
  private static final float MARGIN = 6F;
  private static final float HEIGHT = 18F;
  private static final float PAD_X = 6F;
  private static final float ICON = 10F;
  private static final float GAP = 5F;
  private static final float GAP_SMALL = 3F;
  private static final float RADIUS = 5F;
  private static final int FILL = 0xB0141824;
  private static final int FILL_HOVER = 0xD01E212B;
  private static final int BORDER = 0x997777DF;
  private static final int DIVIDER = 0x40FFFFFF;
  /** The house periwinkle, a touch lighter so it holds up on LabyMod's darker backgrounds. */
  private static final int LABEL_COLOR = 0xFF9A9AF0;

  private final IonClientAddon addon;
  private boolean titleScreenFrame;
  private IonCoins.State loggedState;

  public CoinsBadge(IonClientAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onTitleScreen(TitleScreenRenderEvent event) {
    this.titleScreenFrame = true;
  }

  @Subscribe
  public void onScreenRender(ScreenRenderEvent event) {
    if (event.phase() == Phase.PRE) {
      this.titleScreenFrame = false;
      return;
    }
    if (!this.titleScreenFrame) {
      return;
    }
    IonClientConfiguration config = this.addon.configuration();
    if (!config.enabled().get() || !config.coins().get()) {
      return;
    }

    Session session = Laby.labyAPI().minecraft().sessionAccessor().getSession();
    if (session == null || session.getUniqueId() == null) {
      return;
    }
    IonCoins.refreshIfStale(IonCoins.playerUuid(session.getUniqueId()),
        IonCoins.playerName(session.getUsername()), IonCoinsApi::fetch);
    IonCoins.State state = IonCoins.state();
    if (state != this.loggedState) {
      this.loggedState = state;
      this.addon.logger().info("ION Coins: " + state);
    }
    if (state != IonCoins.State.READY) {
      return;
    }
    this.render(event.screenContext());
  }

  private void render(ScreenContext context) {
    ScreenCanvas canvas = context.canvas();
    TextRenderer text = Laby.labyAPI().renderPipeline().textRenderer();
    MutableMouse mouse = context.mouse();
    Window window = Laby.labyAPI().minecraft().minecraftWindow();
    float lineHeight = text.getLineHeight();

    String number = IonCoins.format(IonCoins.balance());
    float labelWidth = text.getWidth(LABEL);
    float numberWidth = text.getWidth(number);
    float width = PAD_X + ICON + GAP + labelWidth + GAP + 1F + GAP + ICON + GAP_SMALL + numberWidth + PAD_X;

    // Bottom-right, just above LabyMod's copyright line: the only corner LabyMod leaves free (both
    // top corners carry its announcement lists, whose length changes).
    float right = window.getScaledWidth() - MARGIN;
    float bottom = window.getScaledHeight() - MARGIN - lineHeight - MARGIN;
    float left = right - width;
    float top = bottom - HEIGHT;
    boolean hovered = mouse.getX() >= left && mouse.getX() < right
        && mouse.getY() >= top && mouse.getY() < bottom;

    canvas.submitAbsoluteRoundedRect(left, top, right, bottom, hovered ? FILL_HOVER : FILL,
        RoundedData.builder()
            .setBounds(left, top, right, bottom)
            .setRadius(RADIUS)
            .setBorderThickness(1F)
            .setBorderSoftness(0.5F)
            .setBorderColor(hovered ? IonBrand.AQUA : BORDER)
            .build());

    float centerY = top + HEIGHT / 2F;
    float iconY = centerY - ICON / 2F;
    float textY = centerY - lineHeight / 2F + 0.5F;
    float x = left + PAD_X;

    canvas.submitIcon(STAR, x, iconY, ICON, ICON);
    x += ICON + GAP;
    canvas.submitText(LABEL, x, textY, LABEL_COLOR, FontFlags.SHADOW);
    x += labelWidth + GAP;
    canvas.submitAbsoluteRect(x, top + 4F, x + 1F, bottom - 4F, DIVIDER);
    x += 1F + GAP;
    canvas.submitIcon(COIN, x, iconY, ICON, ICON);
    x += ICON + GAP_SMALL;
    canvas.submitText(number, x, textY, IonBrand.WHITE, FontFlags.SHADOW);

    if (hovered) {
      float tipWidth = text.getWidth(TOOLTIP);
      canvas.submitText(TOOLTIP, right - tipWidth, top - lineHeight - 3F, IonBrand.TEXT_MUTED, FontFlags.SHADOW);
    }
  }
}
