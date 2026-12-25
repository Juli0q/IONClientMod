package de.ionnetwork.client.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Draws the HUD widgets on 1.21.1. Which are on and where they go is {@link HudLayout}'s; their
 * wording, the keystrokes' boxes and the armor's arrangement are shared too ({@link HudText},
 * {@link Keystrokes}, {@link ArmorLayout}).
 */
public final class IonHud {

    public static final CpsCounter LEFT_CLICKS = new CpsCounter();
    public static final CpsCounter RIGHT_CLICKS = new CpsCounter();

    private static final int ITEM = 16;
    private static final int EFFECT = 18;
    private static final int EFFECT_ROW = EFFECT + 2;
    private static final int MUTED_COLOR = 0xFFAAAAAA;
    /** The HUD draws in layers, each 200 deeper than the last; the widgets go above all of them. */
    private static final float ABOVE_HUD = 8000.0F;

    private IonHud() {
    }

    /** Whether the potion widget stands in for vanilla's effect icons in the corner. */
    public static boolean replacesEffectIcons() {
        return HudLayout.on(HudWidget.POTIONS);
    }

    /** Over the game's own HUD, unless it is hidden, the debug screen has the corner, or the editor is drawing them itself. */
    public static void drawInGame(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!HudLayout.anyOn() || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()
                || mc.screen instanceof HudEditorScreen) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, ABOVE_HUD);
        draw(graphics, false);
        graphics.pose().popPose();
    }

    /**
     * Draws every widget that is on and answers where each went.
     *
     * @param editing in the layout editor: a widget with nothing to show (no armor worn, no effect
     *                active, no world at all) is drawn with a sample, so it can be seen and dragged
     */
    public static List<HudDrag.Box> draw(GuiGraphics graphics, boolean editing) {
        Minecraft mc = Minecraft.getInstance();
        List<HudDrag.Box> boxes = new ArrayList<>();
        HudLayout.Placer placer = new HudLayout.Placer(graphics.guiWidth(), graphics.guiHeight());
        Player player = mc.player;
        for (HudWidget widget : HudWidget.values()) {
            if (widget == HudWidget.SIDEBAR) {
                // The game's own; here only so the editor can take hold of it.
                if (editing) {
                    HudDrag.Box sidebar = IonSidebar.takeDrawn();
                    boxes.add(sidebar != null ? sidebar : IonSidebar.drawSample(graphics));
                }
                continue;
            }
            if (!HudLayout.on(widget) || widget.legacyOnly) {
                continue;
            }
            HudDrag.Box box;
            switch (widget) {
                case FPS:
                    box = text(graphics, widget, placer, Collections.singletonList(HudText.fps(mc.getFps())));
                    break;
                case PING:
                    box = text(graphics, widget, placer, Collections.singletonList(HudText.ping(ping(mc, editing))));
                    break;
                case CPS:
                    long now = System.currentTimeMillis();
                    box = text(graphics, widget, placer,
                            Collections.singletonList(HudText.cps(LEFT_CLICKS.count(now), RIGHT_CLICKS.count(now))));
                    break;
                case COORDS:
                    box = text(graphics, widget, placer, HudText.orName(widget, player == null ? HudText.coords(0, 64, 0, 180)
                            : HudText.coords(player.getX(), player.getY(), player.getZ(), player.getYRot()), editing));
                    break;
                case KEYSTROKES:
                    box = keystrokes(graphics, placer, mc);
                    break;
                case ARMOR:
                    box = armor(graphics, placer, mc, player, editing);
                    break;
                case EVENTS:
                    box = text(graphics, widget, placer, HudText.events(System.currentTimeMillis(), editing));
                    break;
                case BOW_STATS:
                    box = text(graphics, widget, placer, HudText.orName(widget, HudText.bowStats(editing), editing));
                    break;
                case RESOURCES:
                    box = resources(graphics, placer, mc, player, editing);
                    break;
                default:
                    box = effects(graphics, placer, mc, player, editing);
                    break;
            }
            if (box != null) {
                boxes.add(box);
            }
        }
        return boxes;
    }

    private static int ping(Minecraft mc, boolean editing) {
        PlayerInfo info = mc.player == null || mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info != null ? info.getLatency() : editing ? 23 : -1;
    }

    /** From here on the widget draws from (0, 0) in its own pixels; its pose is popped when it is done. */
    static void begin(GuiGraphics graphics, HudDrag.Box box) {
        float scale = HudLayout.scale(box.widget);
        graphics.pose().pushPose();
        graphics.pose().translate(box.x, box.y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
    }

    private static HudDrag.Box text(GuiGraphics graphics, HudWidget widget, HudLayout.Placer placer, List<HudText.Line> lines) {
        if (lines.isEmpty()) {
            return null;
        }
        Font font = Minecraft.getInstance().font;
        int width = 0;
        for (HudText.Line line : lines) {
            width = Math.max(width, font.width(line.prefix) + font.width(line.value) + font.width(line.suffix));
        }
        int padding = HudText.padding(widget);
        width += 2 * padding;
        // The font's last pixel row is empty, so the text sits in the middle of its background.
        int height = lines.size() * HudText.LINE_HEIGHT - 1 + (padding > 0 ? 2 * padding - 1 : 0);
        HudDrag.Box box = placer.box(widget, width, height);
        begin(graphics, box);
        if (padding > 0) {
            graphics.fill(0, 0, width, height, HudText.BACKGROUND_FILL);
        }
        int y = padding;
        for (HudText.Line line : lines) {
            int x = padding;
            graphics.drawString(font, line.prefix, x, y, HudText.LABEL_COLOR, true);
            x += font.width(line.prefix);
            graphics.drawString(font, line.value, x, y, HudText.VALUE_COLOR, true);
            x += font.width(line.value);
            graphics.drawString(font, line.suffix, x, y, HudText.LABEL_COLOR, true);
            y += HudText.LINE_HEIGHT;
        }
        graphics.pose().popPose();
        return box;
    }

    private static HudDrag.Box keystrokes(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc) {
        Font font = mc.font;
        List<Keystrokes.Box> parts = Keystrokes.boxes();
        int height = Keystrokes.height(parts);
        long now = System.currentTimeMillis();
        int leftClicks = LEFT_CLICKS.count(now);
        int rightClicks = RIGHT_CLICKS.count(now);
        HudDrag.Box box = placer.box(HudWidget.KEYSTROKES, Keystrokes.WIDTH, height);
        begin(graphics, box);
        for (Keystrokes.Box part : parts) {
            KeyMapping key = binding(mc.options, part.key);
            boolean down = key.isDown();
            int x = part.x;
            int y = part.y;
            graphics.fill(x, y, x + part.width, y + part.height, down ? Keystrokes.DOWN_FILL : Keystrokes.UP_FILL);
            int color = down ? Keystrokes.DOWN_TEXT : Keystrokes.UP_TEXT;
            String label = Keystrokes.label(part.key, key.getTranslatedKeyMessage().getString(), leftClicks, rightClicks);
            if (label == null) {
                int left = x + (part.width - Keystrokes.JUMP_LINE_WIDTH) / 2;
                int top = y + part.height / 2 - 1;
                graphics.fill(left, top, left + Keystrokes.JUMP_LINE_WIDTH, top + 1, color);
            } else {
                graphics.drawString(font, label, x + (part.width - font.width(label) + 1) / 2, y + (part.height - 7) / 2, color, false);
            }
        }
        graphics.pose().popPose();
        return box;
    }

    private static KeyMapping binding(Options keys, Keystrokes.Key key) {
        switch (key) {
            case FORWARD:
                return keys.keyUp;
            case LEFT:
                return keys.keyLeft;
            case BACK:
                return keys.keyDown;
            case RIGHT:
                return keys.keyRight;
            case ATTACK:
                return keys.keyAttack;
            case USE:
                return keys.keyUse;
            default:
                return keys.keyJump;
        }
    }

    /** One item of the armor widget. */
    private static final class Worn {
        final ItemStack stack;
        final int count;
        /** Durability left and when new, both 0 for an item that does not wear. */
        final int left;
        final int max;
        final String note;

        Worn(ItemStack stack, int count) {
            this.stack = stack;
            this.count = count;
            max = stack.isDamageableItem() ? stack.getMaxDamage() : 0;
            left = max == 0 ? 0 : max - stack.getDamageValue();
            note = ArmorLayout.note(left, max, count);
        }
    }

    /** Helmet to boots, then the held item and the arrows, arranged and annotated as {@link ArmorLayout} says. */
    private static HudDrag.Box armor(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc, Player player, boolean editing) {
        List<Worn> items = new ArrayList<>();
        if (player != null) {
            for (int slot = 3; slot >= 0; slot--) {
                add(items, player.getInventory().armor.get(slot));
            }
            ItemStack held = player.getMainHandItem();
            if (ArmorLayout.showsHeld()) {
                add(items, held);
            }
            int arrows = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(ItemTags.ARROWS)) {
                    arrows += stack.getCount();
                }
            }
            ItemStack offhand = player.getOffhandItem();
            if (offhand.is(ItemTags.ARROWS)) {
                arrows += offhand.getCount();
            }
            if (ArmorLayout.showsArrows(held.getItem() instanceof ProjectileWeaponItem, arrows)) {
                items.add(new Worn(new ItemStack(Items.ARROW), arrows));
            }
        }
        if (items.isEmpty()) {
            if (!editing) {
                return null;
            }
            add(items, worn(Items.IRON_HELMET, 40));
            add(items, worn(Items.IRON_CHESTPLATE, 140));
            add(items, new ItemStack(Items.IRON_LEGGINGS));
            add(items, new ItemStack(Items.IRON_BOOTS));
            if (ArmorLayout.showsHeld()) {
                add(items, new ItemStack(Items.IRON_SWORD));
            }
            if (ArmorLayout.showsArrows(false, 32)) {
                items.add(new Worn(new ItemStack(Items.ARROW), 32));
            }
        }
        Font font = mc.font;
        int[] noteWidths = new int[items.size()];
        for (int i = 0; i < noteWidths.length; i++) {
            noteWidths[i] = font.width(items.get(i).note);
        }
        ArmorLayout layout = new ArmorLayout(HudWidget.ARMOR, noteWidths);
        HudDrag.Box box = placer.box(HudWidget.ARMOR, layout.width, layout.height);
        begin(graphics, box);
        for (int i = 0; i < items.size(); i++) {
            Worn item = items.get(i);
            int x = layout.itemX(i);
            int y = layout.itemY(i);
            graphics.renderItem(item.stack, x, y);
            if (ArmorLayout.slotStyle()) {
                // Without the bar a new item of the same kind is annotated: it has none to draw.
                graphics.renderItemDecorations(font, ArmorLayout.bar() ? item.stack : new ItemStack(item.stack.getItem()), x, y,
                        item.count > 1 || item.stack.is(Items.ARROW) ? String.valueOf(item.count) : null);
            }
            graphics.drawString(font, item.note, layout.noteX(i, noteWidths[i]), layout.noteY(i),
                    ArmorLayout.noteColor(item.left, item.max), true);
        }
        graphics.pose().popPose();
        return box;
    }

    /** How much the player carries of each item the round is played for. */
    private static HudDrag.Box resources(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc, Player player, boolean editing) {
        List<ItemStack> stacks = new ArrayList<>();
        List<String> counts = new ArrayList<>();
        List<String> names = ResourceCounter.items(editing);
        for (int i = 0; i < names.size(); i++) {
            ResourceLocation name = ResourceLocation.tryParse(names.get(i));
            Item item = name == null ? Items.AIR : BuiltInRegistries.ITEM.get(name);
            if (item == Items.AIR) {
                continue;
            }
            stacks.add(new ItemStack(item));
            counts.add(String.valueOf(ResourceCounter.count(i, player == null ? 0 : player.getInventory().countItem(item))));
        }
        if (stacks.isEmpty()) {
            return null;
        }
        Font font = mc.font;
        int[] widths = new int[stacks.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = font.width(counts.get(i));
        }
        ArmorLayout layout = new ArmorLayout(HudWidget.RESOURCES, widths);
        HudDrag.Box box = placer.box(HudWidget.RESOURCES, layout.width, layout.height);
        begin(graphics, box);
        for (int i = 0; i < stacks.size(); i++) {
            graphics.renderItem(stacks.get(i), layout.itemX(i), layout.itemY(i));
            graphics.drawString(font, counts.get(i), layout.noteX(i, widths[i]), layout.noteY(i), HudText.VALUE_COLOR, true);
        }
        graphics.pose().popPose();
        return box;
    }

    private static void add(List<Worn> items, ItemStack stack) {
        if (!stack.isEmpty()) {
            items.add(new Worn(stack, stack.getCount()));
        }
    }

    private static ItemStack worn(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    /** Each active effect as the inventory lists it: the icon, the name with its level, the time left. Compact: no name. */
    private static HudDrag.Box effects(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc, Player player, boolean editing) {
        Collection<MobEffectInstance> active = player == null ? Collections.<MobEffectInstance>emptyList() : player.getActiveEffects();
        if (active.isEmpty()) {
            if (!editing) {
                return null;
            }
            active = Collections.singletonList(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 1));
        }
        Font font = mc.font;
        boolean compact = "compact".equals(HudLayout.option(HudWidget.POTIONS, HudOption.EFFECT_STYLE));
        float tickRate = mc.level == null ? 20.0F : mc.level.tickRateManager().tickrate();
        List<MobEffectInstance> effects = new ArrayList<>(active);
        List<Component> names = new ArrayList<>();
        List<Component> times = new ArrayList<>();
        int width = 0;
        for (MobEffectInstance effect : effects) {
            MutableComponent name = compact ? Component.empty() : effect.getEffect().value().getDisplayName().copy();
            if (!compact && effect.getAmplifier() >= 1 && effect.getAmplifier() <= 9) {
                name.append(" ").append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
            }
            Component time = MobEffectUtil.formatDuration(effect, 1.0F, tickRate);
            names.add(name);
            times.add(time);
            width = Math.max(width, Math.max(font.width(name), font.width(time)));
        }
        width += EFFECT + 3;
        int height = effects.size() * EFFECT_ROW - (EFFECT_ROW - EFFECT);
        HudDrag.Box box = placer.box(HudWidget.POTIONS, width, height);
        begin(graphics, box);
        for (int i = 0; i < effects.size(); i++) {
            int y = i * EFFECT_ROW;
            graphics.blit(0, y, 0, EFFECT, EFFECT, mc.getMobEffectTextures().get(effects.get(i).getEffect()));
            graphics.drawString(font, names.get(i), EFFECT + 3, y, HudText.VALUE_COLOR, true);
            graphics.drawString(font, times.get(i), EFFECT + 3, y + (compact ? 5 : 9),
                    compact ? HudText.VALUE_COLOR : MUTED_COLOR, true);
        }
        graphics.pose().popPose();
        return box;
    }
}
