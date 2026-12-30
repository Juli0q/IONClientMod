package de.ionnetwork.client.laby;

import de.ionnetwork.client.laby.core.generated.DefaultReferenceStorage;
import net.labymod.api.addon.LabyAddon;
import net.labymod.api.models.addon.annotation.AddonMain;

/**
 * The ION Client inside LabyMod: the pinned server and ION Coins through LabyMod's API, and on
 * 1.8.9 IONClient's own game code (the hello to ION's servers, glowing, modern sound names, the
 * 1.13 command line and Modern Textures; see game-runner). Anything LabyMod already does, its
 * menus and background included, is left to LabyMod.
 */
@AddonMain
public class IonClientAddon extends LabyAddon<IonClientConfiguration> {

  @Override
  protected void enable() {
    this.registerSettingCategory();
    this.registerListener(new CoinsBadge(this));
    this.registerListener(new UpdateNotice(this));

    // Modern Textures lives in IONClient's own settings file (the Resource Packs screen changes it
    // too), so the switch shows that value and writes it back.
    ModernTexturesSwitch modernTextures =
        this.<DefaultReferenceStorage>referenceStorageAccessor().modernTexturesSwitch();
    if (modernTextures != null && modernTextures.available()) {
      this.configuration().modernTextures().set(modernTextures.enabled());
      this.configuration().modernTextures().addChangeListener(modernTextures::setEnabled);
    }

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
