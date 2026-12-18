package de.ionnetwork.client.laby.v1_21_1;

import de.ionnetwork.client.laby.ModernTexturesSwitch;
import net.labymod.api.models.Implements;

import javax.inject.Singleton;

/** Modern Textures is a 1.8.9 feature: 1.21.1 already has these textures. */
@Singleton
@Implements(ModernTexturesSwitch.class)
public class VersionedModernTextures implements ModernTexturesSwitch {

  @Override
  public boolean available() {
    return false;
  }

  @Override
  public boolean enabled() {
    return false;
  }

  @Override
  public void setEnabled(boolean enabled) {
  }
}
