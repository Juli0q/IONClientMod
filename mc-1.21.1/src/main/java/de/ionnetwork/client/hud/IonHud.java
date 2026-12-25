package de.ionnetwork.client.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Draws the HUD widgets on 1.21.1. Which are on and where they go is {@link HudLayout}'s; their
 * wording and the keystrokes' boxes are shared too ({@link HudText}, {@link Keystrokes}).
 */
public final class IonHud {

    public static final CpsCounter LEFT_CLICKS = new CpsCounter();
    public static final CpsCounter RIGHT_CLICKS = new CpsCounter();

    private static final int ITEM = 16;
    private static final int EFFECT = 18;
    private static final int EFFECT_ROW = EFFECT + 2;
    private static final int LOW_COLOR = 0xFFFF5555;
    private static final int WORN_COLOR = 0xFFFFFF55;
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
                    box = text(graphics, widget, placer, player == null ? HudText.coords(0, 64, 0, 180)
                            : HudText.coords(player.getX(), player.getY(), player.getZ(), player.getYRot()));
                    break;
                case KEYSTROKES:
                    box = keystrokes(graphics, placer, mc);
                    break;
                case ARMOR:
                    box = armor(graphics, placer, mc, player, editing);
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

    private static HudDrag.Box text(GuiGraphics graphics, HudWidget widget, HudLayout.Placer placer, List<HudText.Line> lines) {
        if (lines.isEmpty()) {
            return null;
        }
        Font font = Minecraft.getInstance().font;
        int width = 0;
        for (HudText.Line line : lines) {
            width = Math.max(width, font.width(line.prefix()) + font.width(line.value));
        }
        int height = lines.size() * HudText.LINE_HEIGHT - 1;
        int[] at = placer.place(widget, width, height);
        int y = at[1];
        for (HudText.Line line : lines) {
            graphics.drawString(font, line.prefix(), at[0], y, HudText.LABEL_COLOR, true);
            graphics.drawString(font, line.value, at[0] + font.width(line.prefix()), y, HudText.VALUE_COLOR, true);
            y += HudText.LINE_HEIGHT;
        }
        return new HudDrag.Box(widget, at[0], at[1], width, height);
    }

    private static HudDrag.Box keystrokes(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc) {
        Font font = mc.font;
        int[] at = placer.place(HudWidget.KEYSTROKES, Keystrokes.WIDTH, Keystrokes.HEIGHT);
        for (Keystrokes.Box box : Keystrokes.BOXES) {
            KeyMapping key = binding(mc.options, box.key);
            boolean down = key.isDown();
            int x = at[0] + box.x;
            int y = at[1] + box.y;
            graphics.fill(x, y, x + box.width, y + box.height, down ? Keystrokes.DOWN_FILL : Keystrokes.UP_FILL);
            int color = down ? Keystrokes.DOWN_TEXT : Keystrokes.UP_TEXT;
            String label = Keystrokes.label(box.key, key.getTranslatedKeyMessage().getString());
            if (label == null) {
                int left = x + (box.width - Keystrokes.JUMP_LINE_WIDTH) / 2;
                int top = y + box.height / 2 - 1;
                graphics.fill(left, top, left + Keystrokes.JUMP_LINE_WIDTH, top + 1, color);
            } else {
                graphics.drawString(font, label, x + (box.width - font.width(label) + 1) / 2, y + (box.height - 7) / 2, color, false);
            }
        }
        return new HudDrag.Box(HudWidget.KEYSTROKES, at[0], at[1], Keystrokes.WIDTH, Keystrokes.HEIGHT);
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

    /** Helmet to boots, then the held item, each with what is left of it; arrows under a held bow or crossbow. */
    private static HudDrag.Box armor(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc, Player player, boolean editing) {
        List<ItemStack> stacks = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        if (player != null) {
            for (int slot = 3; slot >= 0; slot--) {
                add(stacks, notes, player.getInventory().armor.get(slot));
            }
            ItemStack held = player.getMainHandItem();
            add(stacks, notes, held);
            if (held.getItem() instanceof ProjectileWeaponItem) {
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
                stacks.add(new ItemStack(Items.ARROW));
                notes.add(String.valueOf(arrows));
            }
        }
        if (stacks.isEmpty()) {
            if (!editing) {
                return null;
            }
            add(stacks, notes, new ItemStack(Items.IRON_HELMET));
            add(stacks, notes, new ItemStack(Items.IRON_CHESTPLATE));
            add(stacks, notes, new ItemStack(Items.IRON_LEGGINGS));
            add(stacks, notes, new ItemStack(Items.IRON_BOOTS));
            add(stacks, notes, new ItemStack(Items.IRON_SWORD));
        }
        Font font = mc.font;
        int width = 0;
        for (String note : notes) {
            width = Math.max(width, font.width(note));
        }
        width = ITEM + (width > 0 ? 2 + width : 0);
        int height = stacks.size() * ITEM;
        int[] at = placer.place(HudWidget.ARMOR, width, height);
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            graphics.renderItem(stack, at[0], at[1] + i * ITEM);
            int color = HudText.VALUE_COLOR;
            if (stack.isDamageableItem()) {
                float left = 1.0F - stack.getDamageValue() / (float) stack.getMaxDamage();
                color = left <= 0.2F ? LOW_COLOR : left <= 0.5F ? WORN_COLOR : HudText.VALUE_COLOR;
            }
            graphics.drawString(font, notes.get(i), at[0] + ITEM + 2, at[1] + i * ITEM + 4, color, true);
        }
        return new HudDrag.Box(HudWidget.ARMOR, at[0], at[1], width, height);
    }

    private static void add(List<ItemStack> stacks, List<String> notes, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        stacks.add(stack);
        notes.add(stack.isDamageableItem() ? String.valueOf(stack.getMaxDamage() - stack.getDamageValue())
                : stack.getCount() > 1 ? String.valueOf(stack.getCount()) : "");
    }

    /** Each active effect as the inventory lists it: the icon, the name with its level, the time left. */
    private static HudDrag.Box effects(GuiGraphics graphics, HudLayout.Placer placer, Minecraft mc, Player player, boolean editing) {
        Collection<MobEffectInstance> active = player == null ? Collections.<MobEffectInstance>emptyList() : player.getActiveEffects();
        if (active.isEmpty()) {
            if (!editing) {
                return null;
            }
            active = Collections.singletonList(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 1));
        }
        Font font = mc.font;
        float tickRate = mc.level == null ? 20.0F : mc.level.tickRateManager().tickrate();
        List<MobEffectInstance> effects = new ArrayList<>(active);
        List<Component> names = new ArrayList<>();
        List<Component> times = new ArrayList<>();
        int width = 0;
        for (MobEffectInstance effect : effects) {
            MutableComponent name = effect.getEffect().value().getDisplayName().copy();
            if (effect.getAmplifier() >= 1 && effect.getAmplifier() <= 9) {
                name.append(" ").append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
            }
            Component time = MobEffectUtil.formatDuration(effect, 1.0F, tickRate);
            names.add(name);
            times.add(time);
            width = Math.max(width, Math.max(font.width(name), font.width(time)));
        }
        width += EFFECT + 3;
        int height = effects.size() * EFFECT_ROW - (EFFECT_ROW - EFFECT);
        int[] at = placer.place(HudWidget.POTIONS, width, height);
        for (int i = 0; i < effects.size(); i++) {
            int y = at[1] + i * EFFECT_ROW;
            graphics.blit(at[0], y, 0, EFFECT, EFFECT, mc.getMobEffectTextures().get(effects.get(i).getEffect()));
            graphics.drawString(font, names.get(i), at[0] + EFFECT + 3, y, HudText.VALUE_COLOR, true);
            graphics.drawString(font, times.get(i), at[0] + EFFECT + 3, y + 9, MUTED_COLOR, true);
        }
        return new HudDrag.Box(HudWidget.POTIONS, at[0], at[1], width, height);
    }
}
