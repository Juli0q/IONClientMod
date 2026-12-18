package de.ionnetwork.client.laby;

import net.labymod.api.addon.LabyAddon;
import net.labymod.api.models.addon.annotation.AddonMain;

/**
 * The ION Client inside LabyMod. Carries only what is ION's own (the pinned server, coins,
 * panorama); anything LabyMod already does is left to LabyMod.
 */
@AddonMain
public class IonClientAddon extends LabyAddon<IonClientConfiguration> {

  @Override
  protected void enable() {
    this.registerSettingCategory();
    this.registerListener(new CoinsBadge(this));

    PinnedServer pinnedServer = new PinnedServer(this);
    this.registerListener(pinnedServer);

    // Switching Pinned Server back on adds the entry again, right away.
    this.configuration().pinnedServer().addChangeListener(on -> {
      if (on) {
        this.configuration().pinnedServerAdded().set(false);
        pinnedServer.apply();
      }
    });
    this.logger().info("ION Client addon enabled");
  }

  @Override
  protected Class<IonClientConfiguration> configurationClass() {
    return IonClientConfiguration.class;
  }
}
