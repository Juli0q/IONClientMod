package de.ionnetwork.client.laby;

import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.resources.ResourceLocation;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.gui.screen.MainMenuInitializeEvent;
import net.labymod.api.models.OperatingSystem;
import net.labymod.api.notification.Notification;
import net.labymod.api.notification.Notification.NotificationButton;

/**
 * Says on the main menu, once per start, that a newer version of the addon is out. ION Launcher
 * put the addon here and updates it whenever it starts, but players who play through Laby Launcher
 * may not open it for a long time; the button does, and the launcher updates the addon.
 */
public class UpdateNotice {

  private static final Icon ICON = Icon.texture(ResourceLocation.create("ionclient", "textures/icon.png"));
  private static final String DOWNLOAD_PAGE = "https://ion-network.de/launcher";
  private static final long DURATION_MILLIS = 20_000L;

  private final IonClientAddon addon;
  private boolean checked;

  public UpdateNotice(IonClientAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onMainMenu(MainMenuInitializeEvent event) {
    IonClientConfiguration config = this.addon.configuration();
    if (this.checked || !config.enabled().get() || !config.updateNotice().get()) {
      return;
    }
    this.checked = true;
    this.inBackground(this::check);
  }

  private void check() {
    try {
      String installed = this.addon.addonInfo().getVersion();
      String latest = AddonReleases.latest();
      if (latest != null && AddonReleases.isNewer(latest, installed)) {
        this.addon.logger().info("ION Client " + latest + " is available (installed: " + installed + ")");
        Laby.labyAPI().minecraft().executeOnRenderThread(() -> this.show(latest));
      }
    } catch (Exception e) {
      this.addon.logger().info("Could not check for a newer ION Client: " + e);
    }
  }

  private void show(String latest) {
    Notification.builder()
        .title(Component.translatable("ionclient.update.title"))
        .text(Component.translatable("ionclient.update.text", Component.text(latest)))
        .icon(ICON)
        .duration(DURATION_MILLIS)
        .addButton(NotificationButton.primary(Component.translatable("ionclient.update.button"),
            () -> this.inBackground(this::openLauncher)))
        .buildAndPush();
  }

  private void openLauncher() {
    boolean opened = false;
    try {
      opened = LauncherLink.open(LauncherLink.UPDATE_ADDON);
    } catch (Exception e) {
      this.addon.logger().info("Could not open ION Launcher: " + e);
    }
    if (!opened) {
      OperatingSystem.getPlatform().openUrl(DOWNLOAD_PAGE);
    }
  }

  private void inBackground(Runnable task) {
    Thread thread = new Thread(task, "ION Client update");
    thread.setDaemon(true);
    thread.start();
  }
}
