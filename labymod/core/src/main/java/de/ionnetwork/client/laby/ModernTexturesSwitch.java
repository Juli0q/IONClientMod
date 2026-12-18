package de.ionnetwork.client.laby;

import net.labymod.api.reference.annotation.Referenceable;

/**
 * IONClient's Modern Textures pack, reached from the addon's settings. Implemented per Minecraft
 * version in game-runner: on 1.8.9 by IONClient's own ModernTexturesSelection, elsewhere not at all.
 */
@Referenceable
public interface ModernTexturesSwitch {

  /** Whether this Minecraft version has the pack. */
  boolean available();

  /** Whether the pack is selected, as IONClient's settings file says. */
  boolean enabled();

  /** Select or deselect the pack, save the setting and reload the resources. */
  void setEnabled(boolean enabled);
}
