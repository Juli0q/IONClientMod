package de.ionnetwork.client.laby;

import net.labymod.api.addon.AddonConfig;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.configuration.loader.annotation.ConfigName;
import net.labymod.api.configuration.loader.property.ConfigProperty;

/** Mirrors the switches of the ION Client settings screen (IonSettings in common/). */
@ConfigName("settings")
public class IonClientConfiguration extends AddonConfig {

  @SwitchSetting
  private final ConfigProperty<Boolean> enabled = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> coins = new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> pinnedServer = new ConfigProperty<>(true);

  /** IONClient's Modern Textures pack (1.8.9); mirrors the setting in config/ionclient.json. */
  @SwitchSetting
  private final ConfigProperty<Boolean> modernTextures = new ConfigProperty<>(true);

  /** Says on the main menu when a newer version of the addon is out. */
  @SwitchSetting
  private final ConfigProperty<Boolean> updateNotice = new ConfigProperty<>(true);

  /** Whether ION was put into the server list; it is added once and then left to the player. */
  private final ConfigProperty<Boolean> pinnedServerAdded = new ConfigProperty<>(false);

  @Override
  public ConfigProperty<Boolean> enabled() {
    return this.enabled;
  }

  public ConfigProperty<Boolean> coins() {
    return this.coins;
  }

  public ConfigProperty<Boolean> pinnedServer() {
    return this.pinnedServer;
  }

  public ConfigProperty<Boolean> modernTextures() {
    return this.modernTextures;
  }

  public ConfigProperty<Boolean> updateNotice() {
    return this.updateNotice;
  }

  public ConfigProperty<Boolean> pinnedServerAdded() {
    return this.pinnedServerAdded;
  }
}
