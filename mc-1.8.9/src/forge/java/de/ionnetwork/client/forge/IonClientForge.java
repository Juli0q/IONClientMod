package de.ionnetwork.client.forge;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonFeatures;
import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.hud.IonBossBarHud;
import de.ionnetwork.client.capes.CapeTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(modid = IonClient.MOD_ID, name = "ION Client", version = IonClient.VERSION, useMetadata = true, clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
        guiFactory = "de.ionnetwork.client.forge.IonGuiFactory")
public class IonClientForge {

    @Mod.EventHandler
    public void onInit(FMLInitializationEvent event) {
        IonClient.init("Forge", Loader.instance().getConfigDir());
        CapeTextures.init();
        MinecraftForge.EVENT_BUS.register(this);
        IonFeatures.drawsBossBars();
        FeedbackForge feedback = new FeedbackForge();
        MinecraftForge.EVENT_BUS.register(feedback);
        FMLCommonHandler.instance().bus().register(feedback);
        GameForge game = new GameForge();
        MinecraftForge.EVENT_BUS.register(game);
        FMLCommonHandler.instance().bus().register(game);
        ScreenshotsForge screenshots = new ScreenshotsForge();
        MinecraftForge.EVENT_BUS.register(screenshots);
        FMLCommonHandler.instance().bus().register(screenshots);
    }

    /** The server's boss bars, in the HUD's own boss bar step, so whatever hides or moves that one applies to them too. */
    @SubscribeEvent
    public void onRenderBossBars(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH && IonFeatures.bossBars()) {
            IonBossBarHud.draw(Minecraft.getMinecraft(), event.resolution);
        }
    }

    /** Moves the chat messages up with the chat input while Steam's keyboard is docked (see GuiChatMixin). */
    @SubscribeEvent
    public void onRenderChat(RenderGameOverlayEvent.Chat event) {
        if (Minecraft.getMinecraft().currentScreen instanceof GuiChat) {
            event.posY -= IonSteamKeyboard.chatLift(event.resolution.getScaledHeight());
        }
    }
}
