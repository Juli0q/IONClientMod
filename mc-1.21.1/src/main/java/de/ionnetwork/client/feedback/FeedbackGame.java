package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.platform.GlUtil;
import com.mojang.blaze3d.platform.NativeImage;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.mixin.AbstractContainerScreenAccessor;
import de.ionnetwork.client.mixin.BossHealthOverlayAccessor;
import de.ionnetwork.client.chat.IonChatRules;
import de.ionnetwork.client.mixin.ChatComponentAccessor;
import de.ionnetwork.client.mixin.GuiAccessor;
import de.ionnetwork.client.mixin.PlayerTabOverlayAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.User;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What 1.21.1 tells a feedback comment: the frame, the telemetry, and what the player points at,
 * in the world (crosshair) or in a screen (mouse: a slot, a chat message, a button, the screen).
 * The 1.8.9 twin is {@code mc-1.8.9/.../feedback/FeedbackGame}; both send the same shapes.
 */
public final class FeedbackGame {

    private FeedbackGame() {
    }

    /** The account and Mojang's join, for {@link FeedbackApi}. */
    public static FeedbackApi.Session session() {
        return new FeedbackApi.Session() {
            @Override
            public String name() {
                return Minecraft.getInstance().getUser().getName();
            }

            @Override
            public String uuid() {
                return Minecraft.getInstance().getUser().getProfileId().toString();
            }

            @Override
            public void joinServer(String serverId) throws Exception {
                if (Boolean.getBoolean("ionclient.feedback.offline")) {
                    return; // local runs against a Strapi with DEV_FEEDBACK_GAME_OFFLINE
                }
                Minecraft mc = Minecraft.getInstance();
                User user = mc.getUser();
                mc.getMinecraftSessionService().joinServer(user.getProfileId(), user.getAccessToken(), serverId);
            }
        };
    }

    /** Starts a comment: the last frame, the telemetry, where the player is. Render thread only. */
    public static Feedback.Draft begin() {
        BufferedImage frame = null;
        try {
            frame = frame(Minecraft.getInstance());
        } catch (Throwable e) {
            IonClient.LOGGER.warn("Feedback screenshot failed", e);
        }
        JsonObject telemetry;
        try {
            telemetry = telemetry();
        } catch (Throwable e) {
            IonClient.LOGGER.warn("Feedback telemetry failed", e);
            telemetry = FeedbackTelemetry.base(IonClient.VERSION, "1.21.1", IonClient.loader());
        }
        Feedback.Draft draft = Feedback.begin(frame, telemetry, place());
        try {
            draft.hud.addAll(hud());
        } catch (Throwable e) {
            IonClient.LOGGER.warn("Feedback HUD snapshot failed", e);
        }
        return draft;
    }

    /** The HUD texts showing right now: they cannot be clicked, so the composer offers them. */
    private static List<FeedbackTarget> hud() {
        Minecraft mc = Minecraft.getInstance();
        List<FeedbackTarget> out = new ArrayList<>();
        if (mc.level == null) {
            return out;
        }
        GuiAccessor gui = (GuiAccessor) mc.gui;
        if (gui.ionclient$actionBarTicks() > 0) {
            out.add(text(FeedbackTarget.ACTIONBAR, "Action bar", gui.ionclient$actionBar(), "hud:" + FeedbackTarget.ACTIONBAR));
        }
        if (gui.ionclient$titleTicks() > 0) {
            out.add(text(FeedbackTarget.TITLE, "Title", gui.ionclient$title(), "hud:" + FeedbackTarget.TITLE));
            out.add(text(FeedbackTarget.SUBTITLE, "Subtitle", gui.ionclient$subtitle(), "hud:" + FeedbackTarget.SUBTITLE));
        }
        int bar = 0;
        for (LerpingBossEvent event : ((BossHealthOverlayAccessor) mc.gui.getBossOverlay()).ionclient$events().values()) {
            // 1.21 can show several boss bars; the first keeps 1.8.9's key.
            out.add(text(FeedbackTarget.BOSSBAR, "Boss bar", event.getName(), "hud:" + FeedbackTarget.BOSSBAR + (bar++ == 0 ? "" : ":" + bar)));
        }
        JsonObject sidebar = sidebar(mc.level.getScoreboard());
        if (sidebar.has("title")) {
            out.add(new FeedbackTarget(FeedbackTarget.SIDEBAR, "Sidebar \"" + sidebar.get("title").getAsString() + "\"", sidebar, null,
                    "hud:" + FeedbackTarget.SIDEBAR));
        }
        out.removeIf(t -> t == null);
        return out;
    }

    /** A HUD text as a target; null when it is empty. Its plain text can get a wording edit. */
    private static FeedbackTarget text(String kind, String name, Component text, String key) {
        String plain = text == null ? "" : FeedbackText.plain(text.getString()).trim();
        if (plain.isEmpty()) {
            return null;
        }
        JsonObject data = new JsonObject();
        data.addProperty("text", plain);
        data.addProperty("formatted", legacy(text));
        return new FeedbackTarget(kind, name + " \"" + FeedbackText.clip(plain, 60) + "\"", data, plain, key);
    }

    /** The last frame, read the way vanilla's screenshot key reads it. */
    private static BufferedImage frame(Minecraft mc) {
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] rgb = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    // NativeImage hands out its RGBA bytes as a little-endian int: ABGR.
                    int abgr = image.getPixelRGBA(x, y);
                    rgb[y * w + x] = (abgr & 0xFF) << 16 | (abgr & 0xFF00) | (abgr >> 16 & 0xFF);
                }
            }
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            out.setRGB(0, 0, w, h, rgb, 0, w);
            return out;
        }
    }

    public static String place() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getCurrentServer() != null) {
            return mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
        }
        return mc.hasSingleplayerServer() ? "singleplayer" : "menu";
    }

    // ---- what is pointed at ------------------------------------------------------------------

    /** The block or entity under the crosshair, or null. */
    public static FeedbackTarget crosshair() {
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (hit == null || mc.level == null) {
            return null;
        }
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult block) {
            return block(block.getBlockPos());
        }
        if (hit.getType() == HitResult.Type.ENTITY && hit instanceof EntityHitResult entity) {
            return entity(entity.getEntity());
        }
        return null;
    }

    /** What the player holds, or null with an empty hand. */
    public static FeedbackTarget held() {
        Minecraft mc = Minecraft.getInstance();
        ItemStack stack = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
        if (stack.isEmpty()) {
            return null;
        }
        JsonObject data = new JsonObject();
        data.add("item", item(stack));
        data.addProperty("hotbarSlot", mc.player.getInventory().selected);
        return new FeedbackTarget(FeedbackTarget.HELD, "Held: " + FeedbackText.plain(stack.getHoverName().getString()), data, null, "held");
    }

    private static FeedbackTarget block(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = mc.level.getBlockState(pos);
        String name = state.getBlock().getName().getString();
        JsonObject data = new JsonObject();
        data.addProperty("id", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        data.addProperty("state", state.toString());
        data.addProperty("name", name);
        data.add("pos", pos(pos.getX(), pos.getY(), pos.getZ()));
        data.addProperty("dimension", FeedbackMarks.dimension());
        String label = name + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        BlockEntity tile = mc.level.getBlockEntity(pos);
        if (tile instanceof SignBlockEntity sign) {
            List<String> lines = new ArrayList<>();
            for (Component line : sign.getFrontText().getMessages(false)) {
                lines.add(line == null ? "" : line.getString());
            }
            List<String> back = new ArrayList<>();
            for (Component line : sign.getBackText().getMessages(false)) {
                back.add(line == null ? "" : line.getString());
            }
            data.add("signText", FeedbackTelemetry.lines(lines));
            if (!String.join("", back).trim().isEmpty()) {
                data.add("signBackText", FeedbackTelemetry.lines(back));
            }
            label = "Sign \"" + FeedbackText.clip(String.join(" / ", lines).trim(), 60) + "\"";
        }
        return new FeedbackTarget(FeedbackTarget.BLOCK, label, data, null, "block:" + pos.asLong());
    }

    private static FeedbackTarget entity(Entity entity) {
        JsonObject data = new JsonObject();
        data.addProperty("type", EntityType.getKey(entity.getType()).toString());
        data.addProperty("name", FeedbackText.plain(entity.getName().getString()));
        if (entity.hasCustomName() && entity.getCustomName() != null) {
            data.addProperty("customName", FeedbackText.plain(entity.getCustomName().getString()));
        }
        data.addProperty("uuid", entity.getUUID().toString());
        data.add("pos", pos(entity.getX(), entity.getY(), entity.getZ()));
        data.addProperty("dimension", FeedbackMarks.dimension());
        if (entity instanceof LivingEntity living) {
            data.addProperty("health", living.getHealth() + " / " + living.getMaxHealth());
            if (!living.getMainHandItem().isEmpty()) {
                data.add("heldItem", item(living.getMainHandItem()));
            }
        }
        if (entity instanceof ItemEntity drop && !drop.getItem().isEmpty()) {
            data.add("item", item(drop.getItem()));
        }
        String label = (entity instanceof Player ? "Player " : "") + FeedbackText.plain(entity.getName().getString());
        return new FeedbackTarget(FeedbackTarget.ENTITY, label, data, null, "entity:" + entity.getUUID());
    }

    /** The thing under the mouse in {@code screen}: a chat message, a slot, a button, or the screen. */
    public static FeedbackTarget underMouse(Screen screen, double mouseX, double mouseY) {
        if (screen instanceof ChatScreen) {
            FeedbackTarget line = chatLine(screen, mouseX, mouseY);
            if (line != null) {
                return line;
            }
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            Slot slot = ((AbstractContainerScreenAccessor) screen).ionclient$hoveredSlot();
            if (slot != null) {
                return slot(screen, slot);
            }
        }
        AbstractWidget widget = widgetAt(screen.children(), mouseX, mouseY, 0);
        if (widget != null) {
            String text = FeedbackText.plain(widget.getMessage().getString());
            JsonObject data = new JsonObject();
            data.addProperty("text", text);
            data.addProperty("widget", widget.getClass().getName());
            data.addProperty("enabled", widget.active);
            data.addProperty("screen", screen.getClass().getName());
            String kind = widget instanceof AbstractButton ? "Button" : "Widget";
            return new FeedbackTarget(FeedbackTarget.BUTTON, kind + " \"" + text + "\"", data, null,
                    "button:" + widget.getClass().getName() + ":" + text);
        }
        JsonObject data = new JsonObject();
        data.addProperty("screen", screen.getClass().getName());
        data.addProperty("title", screenTitle(screen));
        return new FeedbackTarget(FeedbackTarget.SCREEN, "Screen " + screenTitle(screen), data, null, "screen:" + screen.getClass().getName());
    }

    /**
     * The widget at the mouse, looking into lists and their rows (an options list's buttons sit in
     * rows): only containers the mouse is over are entered, so rows scrolled away cannot match.
     */
    private static AbstractWidget widgetAt(List<? extends GuiEventListener> children, double x, double y, int depth) {
        for (GuiEventListener child : children) {
            if (child instanceof ContainerEventHandler container) {
                if (depth < 4 && child.isMouseOver(x, y)) {
                    AbstractWidget inner = widgetAt(container.children(), x, y, depth + 1);
                    if (inner != null) {
                        return inner;
                    }
                }
                continue;
            }
            if (child instanceof AbstractWidget w && w.visible
                    && x >= w.getX() && y >= w.getY() && x < w.getX() + w.getWidth() && y < w.getY() + w.getHeight()) {
                return w;
            }
        }
        return null;
    }

    /**
     * The name a slot's inventory goes by in a comment, and what a slot mark matches against:
     * "Inventory" for the player's own, the screen's title for a chest, a furnace, a server menu.
     */
    public static String inventoryName(Screen screen, Slot slot) {
        Minecraft mc = Minecraft.getInstance();
        boolean playerInventory = mc.player != null && slot.container == mc.player.getInventory();
        return playerInventory || slot.container instanceof Inventory ? "Inventory" : FeedbackText.plain(screen.getTitle().getString());
    }

    public static FeedbackTarget slot(Screen screen, Slot slot) {
        Minecraft mc = Minecraft.getInstance();
        boolean playerInventory = mc.player != null && slot.container == mc.player.getInventory();
        JsonObject data = new JsonObject();
        data.addProperty("slotNumber", slot.index);
        data.addProperty("containerSlot", slot.getContainerSlot());
        data.addProperty("inventory", inventoryName(screen, slot));
        data.addProperty("playerInventory", playerInventory);
        ItemStack stack = slot.getItem();
        String label;
        if (!stack.isEmpty()) {
            data.add("item", item(stack));
            label = FeedbackText.plain(stack.getHoverName().getString()) + (stack.getCount() > 1 ? " x" + stack.getCount() : "");
        } else {
            label = "Empty slot " + slot.index;
        }
        return new FeedbackTarget(FeedbackTarget.SLOT, label, data, null, "slot:" + slot.index);
    }

    /**
     * The whole chat message under the mouse (all its wrapped lines), or null. The chat keeps its
     * drawn lines newest first and marks each message's last line {@code endOfEntry}, so the
     * message is found by counting those marks, and its text comes from the message itself.
     */
    private static FeedbackTarget chatLine(Screen screen, double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = mc.gui.getChat();
        if (!chat.isChatFocused()) {
            return null;
        }
        // ChatScreenMixin draws the chat higher while Steam's keyboard is docked; follow it.
        double y = mouseY + IonSteamKeyboard.chatLift(screen.height);
        ChatComponentAccessor access = (ChatComponentAccessor) chat;
        int index = access.ionclient$lineIndexAt(access.ionclient$screenToChatX(mouseX), access.ionclient$screenToChatY(y));
        List<GuiMessage.Line> lines = access.ionclient$trimmedMessages();
        if (index < 0 || index >= lines.size()) {
            return null;
        }
        int end = index;
        while (end > 0 && !lines.get(end).endOfEntry()) {
            end--;
        }
        int message = -1;
        for (int i = 0; i <= end; i++) {
            if (lines.get(i).endOfEntry()) {
                message++;
            }
        }
        List<GuiMessage> messages = access.ionclient$allMessages();
        if (message < 0 || message >= messages.size()) {
            return null;
        }
        GuiMessage hit = messages.get(message);
        // A line already carrying our " ✎#12" is about the line, not the mark.
        // Nor about the timestamp and repeat count the chat additions put around it.
        String text = IonChatRules.undecorate(FeedbackText.plain(hit.content().getString())).replaceFirst(FeedbackMarks.PEN, "");
        JsonObject data = new JsonObject();
        data.addProperty("text", text);
        data.addProperty("formatted", legacy(hit.content()));
        data.addProperty("addedTime", hit.addedTime());
        if (hit.tag() != null && hit.tag().logTag() != null) {
            data.addProperty("tag", hit.tag().logTag());
        }
        return new FeedbackTarget(FeedbackTarget.CHAT, "Chat \"" + FeedbackText.clip(text, 70) + "\"", data, text,
                "chat:" + hit.addedTime() + ":" + text.hashCode());
    }

    /** A component as 1.8.9 would print it: § codes for named colours and styles, [#rrggbb] otherwise. */
    private static String legacy(Component component) {
        StringBuilder out = new StringBuilder();
        component.visit((FormattedText.StyledContentConsumer<Void>) (style, text) -> {
            out.append("§r");
            TextColor color = style.getColor();
            if (color != null) {
                ChatFormatting named = ChatFormatting.getByName(color.serialize());
                out.append(named != null ? "§" + named.getChar() : "[" + color.serialize() + "]");
            }
            if (style.isBold()) {
                out.append("§l");
            }
            if (style.isItalic()) {
                out.append("§o");
            }
            if (style.isUnderlined()) {
                out.append("§n");
            }
            if (style.isStrikethrough()) {
                out.append("§m");
            }
            if (style.isObfuscated()) {
                out.append("§k");
            }
            out.append(text);
            return Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }

    public static String screenTitle(Screen screen) {
        if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
            return "Inventory";
        }
        String title = FeedbackText.plain(screen.getTitle().getString());
        if (screen instanceof AbstractContainerScreen<?>) {
            return "\"" + title + "\"";
        }
        String name = screen.getClass().getSimpleName();
        return title.isEmpty() ? name : name + " \"" + title + "\"";
    }

    /** Where a picked slot is drawn in {@code screen}, to mark it; null when it is not there. */
    public static int[] slotBox(Screen screen, FeedbackTarget target) {
        if (!(screen instanceof AbstractContainerScreen<?> container) || !FeedbackTarget.SLOT.equals(target.kind)) {
            return null;
        }
        int number = target.data.get("slotNumber").getAsInt();
        List<Slot> slots = container.getMenu().slots;
        if (number < 0 || number >= slots.size()) {
            return null;
        }
        Slot slot = slots.get(number);
        AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
        return new int[]{access.ionclient$left() + slot.x, access.ionclient$top() + slot.y};
    }

    // ---- telemetry ---------------------------------------------------------------------------

    private static JsonObject telemetry() {
        Minecraft mc = Minecraft.getInstance();
        JsonObject t = FeedbackTelemetry.base(IonClient.VERSION, "1.21.1", IonClient.loader());
        try {
            t.addProperty("gpu", GlUtil.getRenderer() + " / " + GlUtil.getVendor() + " / " + GlUtil.getOpenGLVersion());
        } catch (Throwable ignored) {
            // No GL context on this thread.
        }
        t.addProperty("fps", mc.getFps());
        t.addProperty("window", mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
        t.addProperty("guiScale", mc.options.guiScale().get());
        t.addProperty("language", mc.options.languageCode);
        t.addProperty("renderDistance", mc.options.renderDistance().get());
        t.addProperty("place", place());
        if (mc.getCurrentServer() != null) {
            t.addProperty("server", mc.getCurrentServer().ip);
        }
        t.addProperty("screen", mc.screen == null ? "none" : mc.screen.getClass().getName());
        if (mc.screen != null) {
            t.addProperty("screenTitle", screenTitle(mc.screen));
        }
        t.add("resourcePacks", FeedbackTelemetry.lines(new ArrayList<>(mc.getResourcePackRepository().getSelectedIds())));
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return t;
        }
        PlayerInfo me = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
        if (me != null) {
            t.addProperty("pingMs", me.getLatency());
        }
        JsonObject p = new JsonObject();
        p.add("pos", pos(player.getX(), player.getY(), player.getZ()));
        p.addProperty("yaw", Math.round(Mth.wrapDegrees(player.getYRot())));
        p.addProperty("pitch", Math.round(player.getXRot()));
        p.addProperty("dimension", mc.level.dimension().location().toString());
        p.addProperty("biome", mc.level.getBiome(player.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("?"));
        if (mc.gameMode != null) {
            p.addProperty("gameMode", mc.gameMode.getPlayerMode().getName());
        }
        p.addProperty("health", player.getHealth());
        p.addProperty("food", player.getFoodData().getFoodLevel());
        p.addProperty("xpLevel", player.experienceLevel);
        if (!player.getMainHandItem().isEmpty()) {
            p.add("heldItem", item(player.getMainHandItem()));
        }
        List<String> effects = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            effects.add(effect.toString());
        }
        p.add("effects", FeedbackTelemetry.lines(effects));
        t.add("player", p);
        t.add("sidebar", sidebar(mc.level.getScoreboard()));
        PlayerTabOverlayAccessor tab = (PlayerTabOverlayAccessor) mc.gui.getTabList();
        if (tab.ionclient$header() != null) {
            t.addProperty("tabHeader", FeedbackText.plain(tab.ionclient$header().getString()));
        }
        if (tab.ionclient$footer() != null) {
            t.addProperty("tabFooter", FeedbackText.plain(tab.ionclient$footer().getString()));
        }
        List<String> bars = new ArrayList<>();
        for (LerpingBossEvent bar : ((BossHealthOverlayAccessor) mc.gui.getBossOverlay()).ionclient$events().values()) {
            bars.add(bar.getName().getString());
        }
        if (!bars.isEmpty()) {
            // 1.8.9 has one boss bar; the first one keeps the same field, all of them go alongside.
            t.addProperty("bossBar", FeedbackText.plain(bars.get(0)));
            t.add("bossBars", FeedbackTelemetry.lines(bars));
        }
        return t;
    }

    /** The sidebar as drawn: top line first, hidden scores left out, at most fifteen. */
    private static JsonObject sidebar(Scoreboard board) {
        JsonObject out = new JsonObject();
        Objective objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) {
            return out;
        }
        out.addProperty("title", FeedbackText.plain(objective.getDisplayName().getString()));
        List<String> lines = new ArrayList<>();
        board.listPlayerScores(objective).stream()
                .filter(score -> !score.isHidden())
                .sorted(Comparator.comparingInt(PlayerScoreEntry::value).reversed()
                        .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER))
                .limit(15)
                .forEach(score -> {
                    PlayerTeam team = board.getPlayersTeam(score.owner());
                    lines.add(PlayerTeam.formatNameForTeam(team, score.ownerName()).getString() + "  [" + score.value() + "]");
                });
        out.add("lines", FeedbackTelemetry.lines(lines));
        return out;
    }

    static JsonObject item(ItemStack stack) {
        JsonObject out = new JsonObject();
        out.addProperty("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        out.addProperty("damage", stack.getDamageValue());
        out.addProperty("count", stack.getCount());
        out.addProperty("name", FeedbackText.plain(stack.getHoverName().getString()));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            List<String> tooltip = new ArrayList<>();
            for (Component line : stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)) {
                tooltip.add(line.getString());
            }
            out.add("tooltip", FeedbackTelemetry.lines(tooltip));
        }
        if (!stack.getComponentsPatch().isEmpty()) {
            out.addProperty("components", FeedbackText.clip(stack.getComponentsPatch().toString(), 2000));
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
