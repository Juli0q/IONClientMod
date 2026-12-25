package de.ionnetwork.client.feedback;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.mixin.GuiScreenAccessor;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.event.HoverEvent;
import net.minecraft.inventory.Slot;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MovingObjectPosition;
import de.ionnetwork.client.mixin.GuiContainerAccessor;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Open feedback drawn where it was made, so players work on it together: a tag over each
 * commented block or entity (only if the block there is still the same one), the comments by the
 * crosshair when it rests on one, a mark on commented menu slots and buttons with the comments on
 * hover, and a ✎#id after a commented chat line. Off with the Feedback setting's "Chat Only"/OFF.
 */
public final class FeedbackMarks {

    private static final int TAG_RANGE = 48;

    private FeedbackMarks() {
    }

    private static boolean on() {
        return IonSettings.feedbackMarkers() && !FeedbackMarkers.all().isEmpty();
    }

    static String dimension() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.thePlayer == null ? null : String.valueOf(mc.thePlayer.dimension);
    }

    // ---- the world ----------------------------------------------------------------------------

    /** The markers on what the crosshair is on, or an empty list. */
    public static List<FeedbackMarkers.Marker> underCrosshair() {
        Minecraft mc = Minecraft.getMinecraft();
        MovingObjectPosition hit = mc.objectMouseOver;
        List<FeedbackMarkers.Marker> none = new ArrayList<>();
        if (!on() || hit == null || mc.theWorld == null) {
            return none;
        }
        String place = FeedbackGame.place();
        if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && hit.getBlockPos() != null) {
            BlockPos p = hit.getBlockPos();
            return stillThere(FeedbackMarkers.onBlock(place, dimension(), p.getX(), p.getY(), p.getZ()), p);
        }
        if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && hit.entityHit != null) {
            Entity e = hit.entityHit;
            return FeedbackMarkers.onEntity(place, dimension(), e.getUniqueID().toString(), name(e), e.posX, e.posY, e.posZ);
        }
        return none;
    }

    private static String name(Entity e) {
        return FeedbackText.plain(e.hasCustomName() ? e.getCustomNameTag() : e.getName());
    }

    /** Only the markers whose block is still the one that was commented on. */
    private static List<FeedbackMarkers.Marker> stillThere(List<FeedbackMarkers.Marker> markers, BlockPos pos) {
        Minecraft mc = Minecraft.getMinecraft();
        String id = String.valueOf(Block.blockRegistry.getNameForObject(mc.theWorld.getBlockState(pos).getBlock()));
        List<FeedbackMarkers.Marker> out = new ArrayList<>();
        for (FeedbackMarkers.Marker m : markers) {
            if (m.blockId == null || m.blockId.isEmpty() || m.blockId.equals(id)) {
                out.add(m);
            }
        }
        return out;
    }

    /** Tags over every commented block and entity in range. Called after the world is drawn. */
    public static void drawWorld(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!on() || mc.theWorld == null || mc.getRenderViewEntity() == null) {
            return;
        }
        Entity view = mc.getRenderViewEntity();
        double vx = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        double vy = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks;
        double vz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;
        String place = FeedbackGame.place();
        String dimension = dimension();
        // Several comments on one spot share one tag.
        Map<String, List<FeedbackMarkers.Marker>> spots = new LinkedHashMap<>();
        Map<String, double[]> where = new LinkedHashMap<>();
        for (FeedbackMarkers.Marker m : FeedbackMarkers.all()) {
            if (!m.in(place, dimension) || m.pos == null) {
                continue;
            }
            double[] at = null;
            if (FeedbackTarget.BLOCK.equals(m.kind)) {
                BlockPos pos = new BlockPos(m.pos[0], m.pos[1], m.pos[2]);
                if (stillThere(java.util.Collections.singletonList(m), pos).isEmpty()) {
                    continue;
                }
                at = new double[]{pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5};
            } else if (FeedbackTarget.ENTITY.equals(m.kind)) {
                for (Entity e : mc.theWorld.loadedEntityList) {
                    if (!FeedbackMarkers.onEntity(place, dimension, e.getUniqueID().toString(), name(e), e.posX, e.posY, e.posZ).contains(m)) {
                        continue;
                    }
                    double ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * partialTicks;
                    double ey = e.lastTickPosY + (e.posY - e.lastTickPosY) * partialTicks;
                    double ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partialTicks;
                    at = new double[]{ex, ey + e.height + 0.9, ez};
                    break;
                }
            }
            if (at == null || Math.abs(at[0] - vx) > TAG_RANGE || Math.abs(at[1] - vy) > TAG_RANGE || Math.abs(at[2] - vz) > TAG_RANGE) {
                continue;
            }
            String key = Math.round(at[0] * 2) + ":" + Math.round(at[1] * 2) + ":" + Math.round(at[2] * 2);
            spots.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
            where.put(key, at);
        }
        for (Map.Entry<String, List<FeedbackMarkers.Marker>> spot : spots.entrySet()) {
            double[] at = where.get(spot.getKey());
            List<FeedbackMarkers.Marker> markers = spot.getValue();
            List<String> lines = new ArrayList<>();
            FeedbackMarkers.Marker first = markers.get(0);
            lines.add("§e✎ #" + first.id + " §f" + first.author + (markers.size() > 1 ? " §7+" + (markers.size() - 1) : ""));
            lines.add("§f" + FeedbackText.clip(FeedbackText.plain(first.body), 40));
            tag(lines, at[0] - vx, at[1] - vy, at[2] - vz);
        }
    }

    /** A billboard like a name tag, seen through walls faintly and in full where it is visible. */
    private static void tag(List<String> lines, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager rm = mc.getRenderManager();
        FontRenderer font = mc.fontRendererObj;
        double distance = Math.sqrt(x * x + y * y + z * z);
        float scale = 0.025F * (float) Math.max(1.0, distance / 10.0);
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, font.getStringWidth(line));
        }
        int half = width / 2;
        int height = lines.size() * 10;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y, (float) z);
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(rm.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(-scale, -scale, scale);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Gui.drawRect(-half - 3, -2, half + 3, height, 0x90000000);
        Gui.drawRect(-half - 3, -2, -half - 1, height, 0xFFF5A623);
        for (int i = 0; i < lines.size(); i++) {
            font.drawString(lines.get(i), -half, i * 10, 0x60FFFFFF);
        }
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        for (int i = 0; i < lines.size(); i++) {
            font.drawString(lines.get(i), -half, i * 10, 0xFFFFFFFF);
        }
        // Lighting stays off, as it was: nothing after the world turns it off again for a spectator, who has
        // no hand and no hotbar, and the title, action bar and chat would be drawn grey.
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    /** The comments on what the crosshair rests on, under the crosshair. */
    public static void drawCrosshairNote(int width, int height, String keyName) {
        List<FeedbackMarkers.Marker> markers = underCrosshair();
        if (markers.isEmpty()) {
            return;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < Math.min(3, markers.size()); i++) {
            lines.add(markers.get(i).headline(70));
        }
        if (markers.size() > 3) {
            lines.add("§7+" + (markers.size() - 3) + " more");
        }
        lines.add("§7" + keyName + ": open the feedback");
        int y = height / 2 + 14;
        for (String line : lines) {
            int w = font.getStringWidth(line);
            Gui.drawRect((width - w) / 2 - 3, y - 1, (width + w) / 2 + 3, y + 9, 0x90000000);
            font.drawString(line, (width - w) / 2, y, 0xFFFFFF);
            y += 10;
        }
    }

    // ---- menus ---------------------------------------------------------------------------------

    /** Marks on commented slots and buttons, and their comments when the mouse is on one. */
    public static void drawScreen(GuiScreen screen, int mouseX, int mouseY) {
        if (!on()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        String place = FeedbackGame.place();
        List<FeedbackMarkers.Marker> hovered = new ArrayList<>();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        if (screen instanceof GuiContainer && mc.thePlayer != null) {
            GuiContainer container = (GuiContainer) screen;
            GuiContainerAccessor access = (GuiContainerAccessor) screen;
            for (Slot slot : container.inventorySlots.inventorySlots) {
                String inventory = FeedbackText.plain(slot.inventory.getDisplayName().getUnformattedText());
                List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onSlot(place, inventory, slot.slotNumber);
                if (markers.isEmpty()) {
                    continue;
                }
                int x = access.ionclient$left() + slot.xDisplayPosition;
                int y = access.ionclient$top() + slot.yDisplayPosition;
                corner(x + 12, y);
                if (mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17) {
                    hovered.addAll(markers);
                }
            }
        }
        for (GuiButton button : ((GuiScreenAccessor) screen).ionclient$buttons()) {
            if (!button.visible) {
                continue;
            }
            List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onButton(place, FeedbackText.plain(button.displayString));
            if (markers.isEmpty()) {
                continue;
            }
            corner(button.xPosition + button.getButtonWidth() - 5, button.yPosition + 1);
            if (button.isMouseOver()) {
                hovered.addAll(markers);
            }
        }
        if (!hovered.isEmpty()) {
            note(hovered, mouseX, mouseY, screen.width);
        }
        GlStateManager.enableDepth();
    }

    private static void corner(int x, int y) {
        Gui.drawRect(x, y, x + 4, y + 4, 0xFFF5A623);
        Gui.drawRect(x + 1, y + 1, x + 3, y + 3, 0xFFFFE08A);
    }

    /** The comments, to the left of the mouse so the item's own tooltip stays readable. */
    private static void note(List<FeedbackMarkers.Marker> markers, int mouseX, int mouseY, int screenWidth) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        List<String> lines = new ArrayList<>();
        for (FeedbackMarkers.Marker m : markers) {
            lines.addAll(font.listFormattedStringToWidth("§e✎ " + m.headline(200), 180));
        }
        int w = 0;
        for (String line : lines) {
            w = Math.max(w, font.getStringWidth(line));
        }
        int x = mouseX - w - 12;
        if (x < 4) {
            x = Math.min(mouseX + 12, screenWidth - w - 4);
        }
        int y = Math.max(4, mouseY - 4);
        Gui.drawRect(x - 3, y - 3, x + w + 3, y + lines.size() * 10 + 1, 0xF0100010);
        Gui.drawRect(x - 3, y - 3, x - 2, y + lines.size() * 10 + 1, 0xFFF5A623);
        for (String line : lines) {
            font.drawStringWithShadow(line, x, y, 0xFFFFFF);
            y += 10;
        }
    }

    // ---- chat ----------------------------------------------------------------------------------

    /** The message with "✎#12" after it when it has feedback; hovering the mark shows it. */
    public static IChatComponent markChat(IChatComponent message) {
        if (!on()) {
            return message;
        }
        List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onChat(FeedbackText.plain(message.getUnformattedText()));
        if (markers.isEmpty()) {
            return message;
        }
        StringBuilder hover = new StringBuilder();
        StringBuilder ids = new StringBuilder();
        for (FeedbackMarkers.Marker m : markers) {
            hover.append(hover.length() == 0 ? "" : "\n").append(m.headline(200));
            ids.append(ids.length() == 0 ? "" : ",").append('#').append(m.id);
        }
        ChatComponentText mark = new ChatComponentText(" ✎" + ids);
        mark.setChatStyle(new ChatStyle().setColor(EnumChatFormatting.GOLD)
                .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(hover.toString()))));
        return message.createCopy().appendSibling(mark);
    }
}
