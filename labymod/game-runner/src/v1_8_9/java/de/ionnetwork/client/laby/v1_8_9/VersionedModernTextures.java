package de.ionnetwork.client.laby.v1_8_9;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.laby.ModernTexturesSwitch;
import de.ionnetwork.client.textures.ModernTextures;
import de.ionnetwork.client.textures.ModernTexturesSelection;
import net.labymod.api.models.Implements;
import net.minecraft.client.Minecraft;

import javax.inject.Singleton;
import java.io.File;
import java.io.IOException;

@Singleton
@Implements(ModernTexturesSwitch.class)
public class VersionedModernTextures implements ModernTexturesSwitch {

  @Override
  public boolean available() {
    return ModernTextures.enabled();
  }

  @Override
  public boolean enabled() {
    IonClient.loadSettings(new File(Minecraft.getMinecraft().mcDataDir, "config"));
    return IonSettings.modernTextures();
  }

  @Override
  public void setEnabled(boolean enabled) {
    if (enabled == this.enabled()) {
      return;
    }
    IonSettings.setModernTextures(enabled);
    try {
      IonSettings.save();
    } catch (IOException e) {
      IonClient.LOGGER.warn("Could not save the ION Client settings", e);
    }
    Minecraft mc = Minecraft.getMinecraft();
    mc.addScheduledTask(() -> ModernTexturesSelection.apply(mc));
  }
}
