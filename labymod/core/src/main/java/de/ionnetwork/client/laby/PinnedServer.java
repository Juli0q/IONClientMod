package de.ionnetwork.client.laby;

import de.ionnetwork.client.IonBrand;
import net.labymod.api.Laby;
import net.labymod.api.client.network.server.storage.MoveActionType;
import net.labymod.api.client.network.server.storage.ServerList;
import net.labymod.api.client.network.server.storage.StorageServerData;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.gui.screen.MainMenuInitializeEvent;

/**
 * Puts ION Network at the top of LabyMod's server list, once.
 *
 * <p>LabyMod draws its own multiplayer screen, and its API only knows saved entries, so unlike
 * the vanilla client the entry is a normal one in the player's list. It is added the first time
 * the main menu opens with the addon, or right when Pinned Server is switched back on, and never
 * again:
 * if the player moves or deletes it, that stays. A list that already has an ION entry, under any
 * of the network's addresses, is left as it is.
 */
public class PinnedServer {

  private final IonClientAddon addon;

  public PinnedServer(IonClientAddon addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onMainMenu(MainMenuInitializeEvent event) {
    this.apply();
  }

  /**
   * Add the entry unless that was done before. Runs when the main menu is built (LabyMod builds it
   * once per start) and right away when Pinned Server is switched on.
   */
  public void apply() {
    IonClientConfiguration config = this.addon.configuration();
    if (!config.enabled().get() || !config.pinnedServer().get() || config.pinnedServerAdded().get()) {
      return;
    }

    ServerList list = Laby.labyAPI().serverController().serverList();
    if (!hasIonEntry(list)) {
      list.add(StorageServerData.of(IonBrand.SERVER_NAME, IonBrand.SERVER_ADDRESS));
      int added = list.size() - 1;
      if (added > 0 && !list.move(added, 0, MoveActionType.INSERT_ABOVE, null)) {
        for (int i = added; i > 0; i--) {
          list.swap(i - 1, i);
        }
      }
      // Save now and read the list back: LabyMod's multiplayer screen rebuilds its entries when
      // the list has been loaded again, not when it merely changed, so without the reload the
      // entry would only show from the next start on.
      list.save();
      list.load();
      this.addon.logger().info("Added " + IonBrand.SERVER_ADDRESS + " to the top of the server list");
    }

    config.pinnedServerAdded().set(true);
    this.addon.saveConfiguration();
  }

  private static boolean hasIonEntry(ServerList list) {
    for (int i = 0; i < list.size(); i++) {
      StorageServerData server = list.get(i);
      if (server != null && server.address() != null
          && IonBrand.isIonAddress(server.address().getHost())) {
        return true;
      }
    }
    return false;
  }
}
