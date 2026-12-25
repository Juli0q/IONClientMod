package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.mixin.GuiContainerAccessor;
import de.ionnetwork.client.mixin.GuiIngameAccessor;
import de.ionnetwork.client.chat.IonChatRules;
import de.ionnetwork.client.mixin.GuiNewChatAccessor;
import de.ionnetwork.client.mixin.GuiPlayerTabOverlayAccessor;
import de.ionnetwork.client.mixin.GuiScreenAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.BlockPos;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL12;
import java.nio.IntBuffer;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * What 1.8.9 tells a feedback comment: the frame, the telemetry, and what the player points at,
 * in the world (crosshair) or in a screen (mouse: a slot, a chat line, a button, the screen).
 */
public final class FeedbackGame {

    private FeedbackGame() {
    }

    /** The account and Mojang's join, for {@link FeedbackApi}. */
    public static FeedbackApi.Session session() {
        return new FeedbackApi.Session() {
            @Override
            public String name() {
                return Minecraft.getMinecraft().getSession().getUsername();
            }

            @Override
            public String uuid() {
                return Minecraft.getMinecraft().getSession().getPlayerID();
            }

            @Override
            public void joinServer(String serverId) throws Exception {
                if (Boolean.getBoolean("ionclient.feedback.offline")) {
                    return; // local runs against a Strapi with DEV_FEEDBACK_GAME_OFFLINE
                }
                Minecraft mc = Minecraft.getMinecraft();
                mc.getSessionService().joinServer(mc.getSession().getProfile(), mc.getSession().getToken(), serverId);
            }
        };
    }

    /** Starts a comment: the last frame, the telemetry, where the player is. Main thread only. */
    public static Feedback.Draft begin() {
        Minecraft mc = Minecraft.getMinecraft();
        BufferedImage frame = null;
        try {
            frame = frame(mc);
        } catch (Throwable e) {
            IonClient.LOGGER.warn("Feedback screenshot failed", e);
        }
        Feedback.Draft draft = Feedback.begin(frame, telemetry(), place());
        draft.hud.addAll(hud());
        return draft;
    }

    /** The HUD texts showing right now: they cannot be clicked, so the composer offers them. */
    private static List<FeedbackTarget> hud() {
        Minecraft mc = Minecraft.getMinecraft();
        List<FeedbackTarget> out = new ArrayList<>();
        if (mc.ingameGUI == null || mc.theWorld == null) {
            return out;
        }
        GuiIngameAccessor gui = (GuiIngameAccessor) mc.ingameGUI;
        if (gui.ionclient$actionBarTicks() > 0) {
            out.add(text(FeedbackTarget.ACTIONBAR, "Action bar", gui.ionclient$actionBar()));
        }
        if (gui.ionclient$titleTicks() > 0) {
            out.add(text(FeedbackTarget.TITLE, "Title", gui.ionclient$title()));
            out.add(text(FeedbackTarget.SUBTITLE, "Subtitle", gui.ionclient$subtitle()));
        }
        if (BossStatus.bossName != null && BossStatus.statusBarTime > 0) {
            out.add(text(FeedbackTarget.BOSSBAR, "Boss bar", BossStatus.bossName));
        }
        JsonObject sidebar = sidebar(mc.theWorld.getScoreboard());
        if (sidebar.has("title")) {
            out.add(new FeedbackTarget(FeedbackTarget.SIDEBAR, "Sidebar \"" + sidebar.get("title").getAsString() + "\"", sidebar, null, "hud:sidebar"));
        }
        out.removeIf(t -> t == null);
        return out;
    }

    private static FeedbackTarget text(String kind, String name, String formatted) {
        String plain = FeedbackText.plain(formatted == null ? "" : formatted).trim();
        if (plain.isEmpty()) {
            return null;
        }
        JsonObject data = new JsonObject();
        data.addProperty("text", plain);
        data.addProperty("formatted", formatted);
        return new FeedbackTarget(kind, name + " \"" + FeedbackText.clip(plain, 60) + "\"", data, plain, "hud:" + kind);
    }

    /** The last frame, read the way vanilla's screenshot key reads it. */
    private static BufferedImage frame(Minecraft mc) {
        Framebuffer fb = mc.getFramebuffer();
        boolean useFb = OpenGlHelper.isFramebufferEnabled();
        int w = useFb ? fb.framebufferTextureWidth : mc.displayWidth;
        int h = useFb ? fb.framebufferTextureHeight : mc.displayHeight;
        IntBuffer buffer = BufferUtils.createIntBuffer(w * h);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        if (useFb) {
            GlStateManager.bindTexture(fb.framebufferTexture);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
        } else {
            GL11.glReadPixels(0, 0, w, h, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
        }
        int[] pixels = new int[w * h];
        buffer.get(pixels);
        TextureUtil.processPixelValues(pixels, w, h);
        if (!useFb) {
            BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, w, h, pixels, 0, w);
            return image;
        }
        BufferedImage image = new BufferedImage(fb.framebufferWidth, fb.framebufferHeight, BufferedImage.TYPE_INT_RGB);
        int skip = fb.framebufferTextureHeight - fb.framebufferHeight;
        for (int y = skip; y < fb.framebufferTextureHeight; y++) {
            for (int x = 0; x < fb.framebufferWidth; x++) {
                image.setRGB(x, y - skip, pixels[y * fb.framebufferTextureWidth + x]);
            }
        }
        return image;
    }

    public static String place() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getCurrentServerData() != null) {
            return mc.getCurrentServerData().serverIP.toLowerCase(Locale.ROOT);
        }
        return mc.isSingleplayer() ? "singleplayer" : "menu";
    }

    // ---- what is pointed at ------------------------------------------------------------------

    /** The block or entity under the crosshair, or null. */
    public static FeedbackTarget crosshair() {
        Minecraft mc = Minecraft.getMinecraft();
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit == null || mc.theWorld == null) {
            return null;
        }
        if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && hit.getBlockPos() != null) {
            return block(hit.getBlockPos());
        }
        if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && hit.entityHit != null) {
            return entity(hit.entityHit);
        }
        return null;
    }

    /** What the player holds, or null with an empty hand. */
    public static FeedbackTarget held() {
        Minecraft mc = Minecraft.getMinecraft();
        ItemStack stack = mc.thePlayer == null ? null : mc.thePlayer.getHeldItem();
        if (stack == null) {
            return null;
        }
        JsonObject data = new JsonObject();
        data.add("item", item(stack));
        data.addProperty("hotbarSlot", mc.thePlayer.inventory.currentItem);
        return new FeedbackTarget(FeedbackTarget.HELD, "Held: " + FeedbackText.plain(stack.getDisplayName()), data, null, "held");
    }

    private static FeedbackTarget block(BlockPos pos) {
        Minecraft mc = Minecraft.getMinecraft();
        IBlockState state = mc.theWorld.getBlockState(pos);
        Block block = state.getBlock();
        JsonObject data = new JsonObject();
        Object id = Block.blockRegistry.getNameForObject(block);
        data.addProperty("id", String.valueOf(id));
        data.addProperty("state", state.toString());
        data.addProperty("name", block.getLocalizedName());
        data.add("pos", pos(pos.getX(), pos.getY(), pos.getZ()));
        data.addProperty("dimension", FeedbackMarks.dimension());
        TileEntity tile = mc.theWorld.getTileEntity(pos);
        String label = block.getLocalizedName() + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        if (tile instanceof TileEntitySign) {
            List<String> lines = new ArrayList<>();
            for (IChatComponent line : ((TileEntitySign) tile).signText) {
                lines.add(line == null ? "" : line.getUnformattedText());
            }
            data.add("signText", FeedbackTelemetry.lines(lines));
            label = "Sign \"" + FeedbackText.clip(String.join(" / ", lines).trim(), 60) + "\"";
        }
        return new FeedbackTarget(FeedbackTarget.BLOCK, label, data, null, "block:" + pos.toLong());
    }

    private static FeedbackTarget entity(Entity entity) {
        JsonObject data = new JsonObject();
        String type = EntityList.getEntityString(entity);
        data.addProperty("type", type == null ? entity.getClass().getSimpleName() : type);
        data.addProperty("name", FeedbackText.plain(entity.getName()));
        if (entity.hasCustomName()) {
            data.addProperty("customName", FeedbackText.plain(entity.getCustomNameTag()));
        }
        data.addProperty("uuid", entity.getUniqueID().toString());
        data.add("pos", pos(entity.posX, entity.posY, entity.posZ));
        data.addProperty("dimension", FeedbackMarks.dimension());
        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            data.addProperty("health", living.getHealth() + " / " + living.getMaxHealth());
            if (living.getHeldItem() != null) {
                data.add("heldItem", item(living.getHeldItem()));
            }
        }
        if (entity instanceof EntityItem && ((EntityItem) entity).getEntityItem() != null) {
            data.add("item", item(((EntityItem) entity).getEntityItem()));
        }
        String label = (entity instanceof EntityPlayer ? "Player " : "") + FeedbackText.plain(entity.getName());
        return new FeedbackTarget(FeedbackTarget.ENTITY, label, data, null, "entity:" + entity.getUniqueID());
    }

    /** The thing under the mouse in {@code screen}: a chat line, a slot, a button, or the screen. */
    public static FeedbackTarget underMouse(GuiScreen screen, int mouseX, int mouseY) {
        if (screen instanceof GuiChat) {
            FeedbackTarget line = chatLine();
            if (line != null) {
                return line;
            }
        }
        if (screen instanceof GuiContainer) {
            Slot slot = ((GuiContainerAccessor) screen).ionclient$hoveredSlot();
            if (slot != null) {
                return slot(slot);
            }
        }
        for (GuiButton button : ((GuiScreenAccessor) screen).ionclient$buttons()) {
            if (button.visible && button.isMouseOver()) {
                JsonObject data = new JsonObject();
                data.addProperty("text", FeedbackText.plain(button.displayString));
                data.addProperty("buttonId", button.id);
                data.addProperty("enabled", button.enabled);
                data.addProperty("screen", screen.getClass().getName());
                return new FeedbackTarget(FeedbackTarget.BUTTON, "Button \"" + FeedbackText.plain(button.displayString) + "\"", data, null,
                        "button:" + button.id + ":" + button.displayString);
            }
        }
        JsonObject data = new JsonObject();
        data.addProperty("screen", screen.getClass().getName());
        data.addProperty("title", screenTitle(screen));
        return new FeedbackTarget(FeedbackTarget.SCREEN, "Screen " + screenTitle(screen), data, null, "screen:" + screen.getClass().getName());
    }

    public static FeedbackTarget slot(Slot slot) {
        JsonObject data = new JsonObject();
        data.addProperty("slotNumber", slot.slotNumber);
        data.addProperty("inventory", FeedbackText.plain(slot.inventory.getDisplayName().getUnformattedText()));
        data.addProperty("playerInventory", slot.inventory == Minecraft.getMinecraft().thePlayer.inventory);
        ItemStack stack = slot.getStack();
        String label;
        if (stack != null) {
            data.add("item", item(stack));
            label = FeedbackText.plain(stack.getDisplayName()) + (stack.stackSize > 1 ? " x" + stack.stackSize : "");
        } else {
            label = "Empty slot " + slot.slotNumber;
        }
        return new FeedbackTarget(FeedbackTarget.SLOT, label, data, null, "slot:" + slot.slotNumber);
    }

    /** The whole chat message under the mouse (all its wrapped lines), or null. */
    private static FeedbackTarget chatLine() {
        Minecraft mc = Minecraft.getMinecraft();
        GuiNewChat chat = mc.ingameGUI.getChatGUI();
        if (!chat.getChatOpen()) {
            return null;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        int scale = sr.getScaleFactor();
        float chatScale = chat.getChatScale();
        int x = MathHelper.floor_float((Mouse.getX() / scale - 3) / chatScale);
        int y = MathHelper.floor_float((Mouse.getY() / scale - 27) / chatScale);
        if (x < 0 || y < 0) {
            return null;
        }
        GuiNewChatAccessor access = (GuiNewChatAccessor) chat;
        List<ChatLine> lines = access.ionclient$drawnLines();
        int shown = Math.min(chat.getLineCount(), lines.size());
        int height = mc.fontRendererObj.FONT_HEIGHT;
        if (x > MathHelper.floor_float(chat.getChatWidth() / chatScale) || y >= height * shown + shown) {
            return null;
        }
        int index = y / height + access.ionclient$scrollPos();
        if (index < 0 || index >= lines.size()) {
            return null;
        }
        ChatLine hit = lines.get(index);
        // A message wraps into several drawn lines with one counter; the oldest part sits highest.
        int first = index;
        int last = index;
        while (first + 1 < lines.size() && same(lines.get(first + 1), hit)) {
            first++;
        }
        while (last - 1 >= 0 && same(lines.get(last - 1), hit)) {
            last--;
        }
        StringBuilder plain = new StringBuilder();
        StringBuilder formatted = new StringBuilder();
        for (int i = first; i >= last; i--) {
            plain.append(lines.get(i).getChatComponent().getUnformattedText());
            formatted.append(lines.get(i).getChatComponent().getFormattedText());
        }
        // A line that already has feedback ends in " ✎#3" (FeedbackMarks.markChat): match the line itself.
        // The timestamp and repeat count the chat additions put around it are not the message either.
        String text = IonChatRules.undecorate(FeedbackText.plain(plain.toString())).replaceFirst(" \u270e#\\d+(,#\\d+)*$", "");
        JsonObject data = new JsonObject();
        data.addProperty("text", text);
        data.addProperty("formatted", formatted.toString());
        data.addProperty("lineId", hit.getChatLineID());
        return new FeedbackTarget(FeedbackTarget.CHAT, "Chat \"" + FeedbackText.clip(text, 70) + "\"", data, text,
                "chat:" + hit.getUpdatedCounter() + ":" + text.hashCode());
    }

    private static boolean same(ChatLine a, ChatLine b) {
        return a.getUpdatedCounter() == b.getUpdatedCounter() && a.getChatLineID() == b.getChatLineID();
    }

    public static String screenTitle(GuiScreen screen) {
        if (screen instanceof GuiContainer) {
            GuiContainer container = (GuiContainer) screen;
            for (Slot slot : container.inventorySlots.inventorySlots) {
                if (slot.inventory != Minecraft.getMinecraft().thePlayer.inventory) {
                    return "\"" + FeedbackText.plain(slot.inventory.getDisplayName().getUnformattedText()) + "\"";
                }
            }
            return "Inventory";
        }
        return screen.getClass().getSimpleName();
    }

    /** Where a picked slot is drawn in {@code screen}, to mark it; null when it is not there. */
    public static int[] slotBox(GuiScreen screen, FeedbackTarget target) {
        if (!(screen instanceof GuiContainer) || !FeedbackTarget.SLOT.equals(target.kind)) {
            return null;
        }
        int number = target.data.get("slotNumber").getAsInt();
        GuiContainer container = (GuiContainer) screen;
        if (number < 0 || number >= container.inventorySlots.inventorySlots.size()) {
            return null;
        }
        Slot slot = container.inventorySlots.inventorySlots.get(number);
        GuiContainerAccessor access = (GuiContainerAccessor) screen;
        return new int[]{access.ionclient$left() + slot.xDisplayPosition, access.ionclient$top() + slot.yDisplayPosition};
    }

    // ---- telemetry ---------------------------------------------------------------------------

    private static JsonObject telemetry() {
        Minecraft mc = Minecraft.getMinecraft();
        JsonObject t = FeedbackTelemetry.base(IonClient.VERSION, "1.8.9", "Forge");
        try {
            t.addProperty("gpu", GL11.glGetString(GL11.GL_RENDERER) + " / " + GL11.glGetString(GL11.GL_VENDOR) + " / " + GL11.glGetString(GL11.GL_VERSION));
        } catch (Throwable ignored) {
            // No GL context on this thread.
        }
        t.addProperty("fps", Minecraft.getDebugFPS());
        t.addProperty("window", mc.displayWidth + "x" + mc.displayHeight);
        t.addProperty("guiScale", mc.gameSettings.guiScale);
        t.addProperty("language", mc.gameSettings.language);
        t.addProperty("renderDistance", mc.gameSettings.renderDistanceChunks);
        t.addProperty("place", place());
        if (mc.getCurrentServerData() != null) {
            t.addProperty("server", mc.getCurrentServerData().serverIP);
        }
        t.addProperty("screen", mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName());
        if (mc.currentScreen != null) {
            t.addProperty("screenTitle", screenTitle(mc.currentScreen));
        }
        List<String> packs = new ArrayList<>();
        for (ResourcePackRepository.Entry entry : mc.getResourcePackRepository().getRepositoryEntries()) {
            packs.add(entry.getResourcePackName());
        }
        t.add("resourcePacks", FeedbackTelemetry.lines(packs));
        EntityPlayer player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return t;
        }
        NetworkPlayerInfo me = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(player.getUniqueID());
        if (me != null) {
            t.addProperty("pingMs", me.getResponseTime());
        }
        JsonObject p = new JsonObject();
        p.add("pos", pos(player.posX, player.posY, player.posZ));
        p.addProperty("yaw", Math.round(MathHelper.wrapAngleTo180_float(player.rotationYaw)));
        p.addProperty("pitch", Math.round(player.rotationPitch));
        p.addProperty("dimension", player.dimension);
        p.addProperty("biome", mc.theWorld.getBiomeGenForCoords(new BlockPos(player)).biomeName);
        if (mc.playerController != null) {
            p.addProperty("gameMode", mc.playerController.getCurrentGameType().getName());
        }
        p.addProperty("health", player.getHealth());
        p.addProperty("food", player.getFoodStats().getFoodLevel());
        p.addProperty("xpLevel", player.experienceLevel);
        if (player.getHeldItem() != null) {
            p.add("heldItem", item(player.getHeldItem()));
        }
        List<String> effects = new ArrayList<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            effects.add(effect.toString());
        }
        p.add("effects", FeedbackTelemetry.lines(effects));
        t.add("player", p);
        t.add("sidebar", sidebar(mc.theWorld.getScoreboard()));
        GuiPlayerTabOverlayAccessor tab = (GuiPlayerTabOverlayAccessor) mc.ingameGUI.getTabList();
        if (tab.ionclient$header() != null) {
            t.addProperty("tabHeader", FeedbackText.plain(tab.ionclient$header().getUnformattedText()));
        }
        if (tab.ionclient$footer() != null) {
            t.addProperty("tabFooter", FeedbackText.plain(tab.ionclient$footer().getUnformattedText()));
        }
        if (BossStatus.bossName != null && BossStatus.statusBarTime > 0) {
            t.addProperty("bossBar", FeedbackText.plain(BossStatus.bossName));
        }
        return t;
    }

    private static JsonObject sidebar(Scoreboard board) {
        JsonObject out = new JsonObject();
        ScoreObjective objective = board.getObjectiveInDisplaySlot(1);
        if (objective == null) {
            return out;
        }
        out.addProperty("title", FeedbackText.plain(objective.getDisplayName()));
        List<String> lines = new ArrayList<>();
        Collection<Score> scores = board.getSortedScores(objective);
        for (Score score : scores) {
            ScorePlayerTeam team = board.getPlayersTeam(score.getPlayerName());
            lines.add(0, ScorePlayerTeam.formatPlayerName(team, score.getPlayerName()) + "  [" + score.getScorePoints() + "]");
        }
        out.add("lines", FeedbackTelemetry.lines(lines));
        return out;
    }

    static JsonObject item(ItemStack stack) {
        JsonObject out = new JsonObject();
        Object id = Item.itemRegistry.getNameForObject(stack.getItem());
        out.addProperty("id", String.valueOf(id));
        out.addProperty("meta", stack.getMetadata());
        out.addProperty("count", stack.stackSize);
        out.addProperty("name", FeedbackText.plain(stack.getDisplayName()));
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            List<String> tooltip = stack.getTooltip(mc.thePlayer, false);
            out.add("tooltip", FeedbackTelemetry.lines(tooltip));
        }
        if (stack.hasTagCompound()) {
            out.addProperty("nbt", FeedbackText.clip(stack.getTagCompound().toString(), 2000));
        }
        return out;
    }

    private static JsonArray pos(double x, double y, double z) {
        JsonArray out = new JsonArray();
        out.add(new JsonPrimitive(Math.round(x * 100) / 100.0));
        out.add(new JsonPrimitive(Math.round(y * 100) / 100.0));
        out.add(new JsonPrimitive(Math.round(z * 100) / 100.0));
        return out;
    }
}
