package de.ionnetwork.client.feedback;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.mixin.AbstractContainerScreenAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Open feedback drawn where it was made, so players work on it together: a tag over each
 * commented block or entity (only if the block there is still the same one), the comments by the
 * crosshair when it rests on one, a mark on commented menu slots and buttons with the comments on
 * hover, and a ✎#id after a commented chat line. Off with the Feedback setting's "Chat Only"/OFF.
 * The 1.8.9 twin is {@code mc-1.8.9/.../feedback/FeedbackMarks}; matching is {@link FeedbackMarkers}.
 */
public final class FeedbackMarks {

    private static final int TAG_RANGE = 48;
    /** A trailing chat pen, " ✎#12" or " ✎#12,#14", as {@link #markChat} appends it. */
    static final String PEN = " ✎#\\d+(,#\\d+)*$";

    private FeedbackMarks() {
    }

    private static boolean on() {
        return IonSettings.feedbackMarkers() && !FeedbackMarkers.all().isEmpty();
    }

    /** The level's dimension as a target records it ("minecraft:overworld"), or null outside a world. */
    static String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.dimension().location().toString();
    }

    // ---- the world ----------------------------------------------------------------------------

    /** The markers on what the crosshair is on, or an empty list. */
    public static List<FeedbackMarkers.Marker> underCrosshair() {
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = mc.hitResult;
        if (!on() || hit == null || mc.level == null) {
            return new ArrayList<>();
        }
        String place = FeedbackGame.place();
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult block) {
            BlockPos p = block.getBlockPos();
            return stillThere(FeedbackMarkers.onBlock(place, dimension(), p.getX(), p.getY(), p.getZ()), p);
        }
        if (hit.getType() == HitResult.Type.ENTITY && hit instanceof EntityHitResult entity) {
            Entity e = entity.getEntity();
            return FeedbackMarkers.onEntity(place, dimension(), e.getUUID().toString(), name(e), e.getX(), e.getY(), e.getZ());
        }
        return new ArrayList<>();
    }

    /** The name a target records: the custom name when there is one. */
    private static String name(Entity e) {
        Component name = e.hasCustomName() && e.getCustomName() != null ? e.getCustomName() : e.getName();
        return FeedbackText.plain(name.getString());
    }

    /** Only the markers whose block is still the one that was commented on. */
    private static List<FeedbackMarkers.Marker> stillThere(List<FeedbackMarkers.Marker> markers, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        String id = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).toString();
        List<FeedbackMarkers.Marker> out = new ArrayList<>();
        for (FeedbackMarkers.Marker m : markers) {
            if (m.blockId == null || m.blockId.isEmpty() || m.blockId.equals(id)) {
                out.add(m);
            }
        }
        return out;
    }

    /**
     * Tags over every commented block and entity in range, called at the end of the level's
     * render. The view rotation is put back on the model-view stack the way the level's own pass
     * has it, so a tag lands where an entity's name tag would.
     */
    public static void drawWorld(float partialTick, Camera camera, Matrix4f viewRotation) {
        Minecraft mc = Minecraft.getInstance();
        if (!on() || mc.level == null) {
            return;
        }
        Vec3 view = camera.getPosition();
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
                BlockPos pos = BlockPos.containing(m.pos[0], m.pos[1], m.pos[2]);
                if (stillThere(Collections.singletonList(m), pos).isEmpty()) {
                    continue;
                }
                at = new double[]{pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5};
            } else if (FeedbackTarget.ENTITY.equals(m.kind)) {
                for (Entity e : mc.level.entitiesForRendering()) {
                    if (!FeedbackMarkers.onEntity(place, dimension, e.getUUID().toString(), name(e), e.getX(), e.getY(), e.getZ()).contains(m)) {
                        continue;
                    }
                    at = new double[]{Mth.lerp(partialTick, e.xo, e.getX()), Mth.lerp(partialTick, e.yo, e.getY()) + e.getBbHeight() + 0.9,
                            Mth.lerp(partialTick, e.zo, e.getZ())};
                    break;
                }
            }
            if (at == null || Math.abs(at[0] - view.x) > TAG_RANGE || Math.abs(at[1] - view.y) > TAG_RANGE || Math.abs(at[2] - view.z) > TAG_RANGE) {
                continue;
            }
            String key = Math.round(at[0] * 2) + ":" + Math.round(at[1] * 2) + ":" + Math.round(at[2] * 2);
            spots.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
            where.put(key, at);
        }
        if (spots.isEmpty()) {
            return;
        }
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.mul(viewRotation);
        RenderSystem.applyModelViewMatrix();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        for (Map.Entry<String, List<FeedbackMarkers.Marker>> spot : spots.entrySet()) {
            double[] at = where.get(spot.getKey());
            List<FeedbackMarkers.Marker> markers = spot.getValue();
            FeedbackMarkers.Marker first = markers.get(0);
            List<String> lines = new ArrayList<>();
            lines.add("§e✎ #" + first.id + " §f" + first.author + (markers.size() > 1 ? " §7+" + (markers.size() - 1) : ""));
            lines.add("§f" + FeedbackText.clip(FeedbackText.plain(first.body), 40));
            tag(pose, buffers, camera, lines, at[0] - view.x, at[1] - view.y, at[2] - view.z);
        }
        buffers.endBatch();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** A billboard like a name tag: faint through walls, in full where it is visible. */
    private static void tag(PoseStack pose, MultiBufferSource buffers, Camera camera, List<String> lines, double x, double y, double z) {
        Font font = Minecraft.getInstance().font;
        double distance = Math.sqrt(x * x + y * y + z * z);
        float scale = 0.025F * (float) Math.max(1.0, distance / 10.0);
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, font.width(line));
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(camera.rotation());
        pose.scale(scale, -scale, scale);
        Matrix4f matrix = pose.last().pose();
        int light = LightTexture.FULL_BRIGHT;
        float half = width / 2.0F;
        int height = lines.size() * 10;
        // One box behind all lines and the amber edge down its left, as on 1.8.9; seen through walls.
        VertexConsumer back = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        quad(back, matrix, -half - 3, -2, half + 3, height, 0x90000000, light);
        quad(back, matrix, -half - 3, -2, -half - 1, height, 0xFFF5A623, light);
        for (int i = 0; i < lines.size(); i++) {
            font.drawInBatch(lines.get(i), -half, i * 10, 0x60FFFFFF, false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, 0, light);
            font.drawInBatch(lines.get(i), -half, i * 10, 0xFFFFFFFF, false, matrix, buffers, Font.DisplayMode.NORMAL, 0, light);
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, float x0, float y0, float x1, float y1, int argb, int light) {
        out.addVertex(matrix, x0, y0, 0.01F).setColor(argb).setLight(light);
        out.addVertex(matrix, x0, y1, 0.01F).setColor(argb).setLight(light);
        out.addVertex(matrix, x1, y1, 0.01F).setColor(argb).setLight(light);
        out.addVertex(matrix, x1, y0, 0.01F).setColor(argb).setLight(light);
    }

    /** The comments on what the crosshair rests on, under the crosshair. */
    public static void drawCrosshairNote(GuiGraphics graphics, String keyName) {
        List<FeedbackMarkers.Marker> markers = underCrosshair();
        if (markers.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < Math.min(3, markers.size()); i++) {
            lines.add(markers.get(i).headline(70));
        }
        if (markers.size() > 3) {
            lines.add("§7+" + (markers.size() - 3) + " more");
        }
        lines.add("§7" + keyName + ": open the feedback");
        int width = graphics.guiWidth();
        int y = graphics.guiHeight() / 2 + 14;
        for (String line : lines) {
            int w = font.width(line);
            graphics.fill((width - w) / 2 - 3, y - 1, (width + w) / 2 + 3, y + 9, 0xB0000000);
            graphics.drawString(font, line, (width - w) / 2, y, 0xFFFFFF, false);
            y += 10;
        }
    }

    // ---- menus ---------------------------------------------------------------------------------

    /** Marks on commented slots and buttons, and their comments when the mouse is on one. */
    public static void drawScreen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!on()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        String place = FeedbackGame.place();
        List<FeedbackMarkers.Marker> hovered = new ArrayList<>();
        graphics.pose().pushPose();
        // Above the items in their slots, under nothing else.
        graphics.pose().translate(0.0F, 0.0F, 450.0F);
        if (screen instanceof AbstractContainerScreen<?> container && mc.player != null) {
            AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
            for (Slot slot : container.getMenu().slots) {
                List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onSlot(place, FeedbackGame.inventoryName(screen, slot), slot.index);
                if (markers.isEmpty() || !slot.isActive()) {
                    continue;
                }
                int x = access.ionclient$left() + slot.x;
                int y = access.ionclient$top() + slot.y;
                corner(graphics, x + 12, y);
                if (mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17) {
                    hovered.addAll(markers);
                }
            }
        }
        List<AbstractWidget> widgets = new ArrayList<>();
        widgets(screen.children(), widgets, 0);
        for (AbstractWidget widget : widgets) {
            List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onButton(place, FeedbackText.plain(widget.getMessage().getString()));
            if (markers.isEmpty()) {
                continue;
            }
            corner(graphics, widget.getX() + widget.getWidth() - 5, widget.getY() + 1);
            if (mouseX >= widget.getX() && mouseY >= widget.getY() && mouseX < widget.getX() + widget.getWidth() && mouseY < widget.getY() + widget.getHeight()) {
                hovered.addAll(markers);
            }
        }
        if (!hovered.isEmpty()) {
            note(graphics, hovered, mouseX, mouseY, screen.width);
        }
        graphics.pose().popPose();
    }

    /**
     * The screen's visible widgets, inside layouts and rows; not inside scrolling lists, whose
     * rows keep the place they were last drawn at once scrolled away.
     */
    private static void widgets(List<? extends GuiEventListener> children, List<AbstractWidget> out, int depth) {
        for (GuiEventListener child : children) {
            if (child instanceof AbstractSelectionList<?>) {
                continue;
            }
            if (child instanceof ContainerEventHandler container) {
                if (depth < 4) {
                    widgets(container.children(), out, depth + 1);
                }
                continue;
            }
            if (child instanceof AbstractWidget w && w.visible) {
                out.add(w);
            }
        }
    }

    private static void corner(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 4, y + 4, 0xFFF5A623);
        graphics.fill(x + 1, y + 1, x + 3, y + 3, 0xFFFFE08A);
    }

    /** The comments, to the left of the mouse so the item's own tooltip stays readable. */
    private static void note(GuiGraphics graphics, List<FeedbackMarkers.Marker> markers, int mouseX, int mouseY, int screenWidth) {
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (FeedbackMarkers.Marker m : markers) {
            lines.addAll(font.split(Component.literal("§e✎ " + m.headline(200)), 180));
        }
        int w = 0;
        for (FormattedCharSequence line : lines) {
            w = Math.max(w, font.width(line));
        }
        int x = mouseX - w - 12;
        if (x < 4) {
            x = Math.min(mouseX + 12, screenWidth - w - 4);
        }
        int y = Math.max(4, mouseY - 4);
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        graphics.fill(x - 3, y - 3, x + w + 3, y + lines.size() * 10 + 1, 0xF0100010);
        graphics.fill(x - 3, y - 3, x - 2, y + lines.size() * 10 + 1, 0xFFF5A623);
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x, y, 0xFFFFFF, true);
            y += 10;
        }
    }

    // ---- chat ----------------------------------------------------------------------------------

    /** The message with " ✎#12" after it when it has feedback; hovering the mark shows it. */
    public static Component markChat(Component message) {
        if (!on() || message == null) {
            return message;
        }
        List<FeedbackMarkers.Marker> markers = FeedbackMarkers.onChat(FeedbackText.plain(message.getString()));
        if (markers.isEmpty()) {
            return message;
        }
        StringBuilder hover = new StringBuilder();
        StringBuilder ids = new StringBuilder();
        for (FeedbackMarkers.Marker m : markers) {
            hover.append(hover.length() == 0 ? "" : "\n").append(m.headline(200));
            ids.append(ids.length() == 0 ? "" : ",").append('#').append(m.id);
        }
        Component mark = Component.literal(" ✎" + ids).withStyle(style -> style.withColor(ChatFormatting.GOLD)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover.toString()))));
        return message.copy().append(mark);
    }
}
