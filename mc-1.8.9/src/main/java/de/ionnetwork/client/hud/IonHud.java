package de.ionnetwork.client.hud;

import de.ionnetwork.client.game.IonGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Draws the HUD widgets on 1.8.9. Which are on and where they go is {@link HudLayout}'s; their
 * wording, the keystrokes' boxes and the armor's arrangement are shared too ({@link HudText},
 * {@link Keystrokes}, {@link ArmorLayout}).
 */
public final class IonHud {

    public static final CpsCounter LEFT_CLICKS = new CpsCounter();
    public static final CpsCounter RIGHT_CLICKS = new CpsCounter();

    private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");
    private static final int ITEM = 16;
    private static final int EFFECT = 18;
    private static final int EFFECT_ROW = EFFECT + 2;
    private static final int MUTED_COLOR = 0xFFAAAAAA;

    private IonHud() {
    }

    /** Over the game's own HUD, unless the debug screen has the corner or the editor is drawing them itself. */
    public static void drawInGame(int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!HudLayout.anyOn() || mc.thePlayer == null || mc.gameSettings.showDebugInfo || mc.currentScreen instanceof HudEditorScreen) {
            return;
        }
        draw(width, height, false);
    }

    /**
     * Draws every widget that is on and answers where each went.
     *
     * @param editing in the layout editor: a widget with nothing to show (no armor worn, no effect
     *                active, no world at all) is drawn with a sample, so it can be seen and dragged
     */
    public static List<HudDrag.Box> draw(int width, int height, boolean editing) {
        Minecraft mc = Minecraft.getMinecraft();
        List<HudDrag.Box> boxes = new ArrayList<>();
        HudLayout.Placer placer = new HudLayout.Placer(width, height);
        EntityPlayer player = mc.thePlayer;
        for (HudWidget widget : HudWidget.values()) {
            if (widget == HudWidget.SIDEBAR) {
                // The game's own; here only so the editor can take hold of it.
                if (editing) {
                    HudDrag.Box sidebar = IonSidebar.takeDrawn();
                    boxes.add(sidebar != null ? sidebar : IonSidebar.drawSample(width, height));
                }
                continue;
            }
            if (!HudLayout.on(widget)) {
                continue;
            }
            HudDrag.Box box;
            switch (widget) {
                case FPS:
                    box = text(widget, placer, Collections.singletonList(HudText.fps(Minecraft.getDebugFPS())));
                    break;
                case PING:
                    box = text(widget, placer, Collections.singletonList(HudText.ping(ping(mc, editing))));
                    break;
                case CPS:
                    long now = System.currentTimeMillis();
                    box = text(widget, placer, Collections.singletonList(HudText.cps(LEFT_CLICKS.count(now), RIGHT_CLICKS.count(now))));
                    break;
                case COORDS:
                    box = text(widget, placer, HudText.orName(widget, player == null ? HudText.coords(0, 64, 0, 180)
                            : HudText.coords(player.posX, player.getEntityBoundingBox().minY, player.posZ, player.rotationYaw), editing));
                    break;
                case SPRINT:
                    List<HudText.Line> toggled = HudText.toggled(IonGame.sprintToggled(), IonGame.sneakToggled());
                    box = text(widget, placer,
                            HudText.orName(widget, toggled.isEmpty() && editing ? HudText.toggled(true, true) : toggled, editing));
                    break;
                case KEYSTROKES:
                    box = keystrokes(placer, mc);
                    break;
                case ARMOR:
                    box = armor(placer, mc, player, editing);
                    break;
                case EVENTS:
                    box = text(widget, placer, HudText.events(System.currentTimeMillis(), editing));
                    break;
                case BOW_STATS:
                    box = text(widget, placer, HudText.orName(widget, HudText.bowStats(editing), editing));
                    break;
                case RESOURCES:
                    box = resources(placer, mc, player, editing);
                    break;
                default:
                    box = effects(placer, mc, player, editing);
                    break;
            }
            if (box != null) {
                boxes.add(box);
            }
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        return boxes;
    }

    private static int ping(Minecraft mc, boolean editing) {
        NetworkPlayerInfo info = mc.thePlayer == null || mc.getNetHandler() == null ? null
                : mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        return info != null ? info.getResponseTime() : editing ? 23 : -1;
    }

    /** From here on the widget draws from (0, 0) in its own pixels; its matrix is popped when it is done. */
    static void begin(HudDrag.Box box) {
        float scale = HudLayout.scale(box.widget);
        GlStateManager.pushMatrix();
        GlStateManager.translate(box.x, box.y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
    }

    private static HudDrag.Box text(HudWidget widget, HudLayout.Placer placer, List<HudText.Line> lines) {
        if (lines.isEmpty()) {
            return null;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int width = 0;
        for (HudText.Line line : lines) {
            width = Math.max(width, font.getStringWidth(line.prefix) + font.getStringWidth(line.value) + font.getStringWidth(line.suffix));
        }
        int padding = HudText.padding(widget);
        width += 2 * padding;
        // The font's last pixel row is empty, so the text sits in the middle of its background.
        int height = lines.size() * HudText.LINE_HEIGHT - 1 + (padding > 0 ? 2 * padding - 1 : 0);
        HudDrag.Box box = placer.box(widget, width, height);
        begin(box);
        if (padding > 0) {
            Gui.drawRect(0, 0, width, height, HudText.BACKGROUND_FILL);
        }
        int y = padding;
        for (HudText.Line line : lines) {
            int x = padding;
            font.drawStringWithShadow(line.prefix, x, y, HudText.LABEL_COLOR);
            x += font.getStringWidth(line.prefix);
            font.drawStringWithShadow(line.value, x, y, HudText.VALUE_COLOR);
            x += font.getStringWidth(line.value);
            font.drawStringWithShadow(line.suffix, x, y, HudText.LABEL_COLOR);
            y += HudText.LINE_HEIGHT;
        }
        GlStateManager.popMatrix();
        return box;
    }

    private static HudDrag.Box keystrokes(HudLayout.Placer placer, Minecraft mc) {
        FontRenderer font = mc.fontRendererObj;
        GameSettings keys = mc.gameSettings;
        List<Keystrokes.Box> parts = Keystrokes.boxes();
        int height = Keystrokes.height(parts);
        long now = System.currentTimeMillis();
        int leftClicks = LEFT_CLICKS.count(now);
        int rightClicks = RIGHT_CLICKS.count(now);
        HudDrag.Box box = placer.box(HudWidget.KEYSTROKES, Keystrokes.WIDTH, height);
        begin(box);
        for (Keystrokes.Box part : parts) {
            KeyBinding key = binding(keys, part.key);
            boolean down = key.isKeyDown();
            int x = part.x;
            int y = part.y;
            Gui.drawRect(x, y, x + part.width, y + part.height, down ? Keystrokes.DOWN_FILL : Keystrokes.UP_FILL);
            int color = down ? Keystrokes.DOWN_TEXT : Keystrokes.UP_TEXT;
            String label = Keystrokes.label(part.key, GameSettings.getKeyDisplayString(key.getKeyCode()), leftClicks, rightClicks);
            if (label == null) {
                int left = x + (part.width - Keystrokes.JUMP_LINE_WIDTH) / 2;
                int top = y + part.height / 2 - 1;
                Gui.drawRect(left, top, left + Keystrokes.JUMP_LINE_WIDTH, top + 1, color);
            } else {
                font.drawString(label, x + (part.width - font.getStringWidth(label) + 1) / 2, y + (part.height - 7) / 2, color);
            }
        }
        GlStateManager.popMatrix();
        return box;
    }

    private static KeyBinding binding(GameSettings keys, Keystrokes.Key key) {
        switch (key) {
            case FORWARD:
                return keys.keyBindForward;
            case LEFT:
                return keys.keyBindLeft;
            case BACK:
                return keys.keyBindBack;
            case RIGHT:
                return keys.keyBindRight;
            case ATTACK:
                return keys.keyBindAttack;
            case USE:
                return keys.keyBindUseItem;
            default:
                return keys.keyBindJump;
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
            max = stack.isItemStackDamageable() ? stack.getMaxDamage() : 0;
            left = max == 0 ? 0 : max - stack.getItemDamage();
            note = ArmorLayout.note(left, max, count);
        }
    }

    /** Helmet to boots, then the held item and the arrows, arranged and annotated as {@link ArmorLayout} says. */
    private static HudDrag.Box armor(HudLayout.Placer placer, Minecraft mc, EntityPlayer player, boolean editing) {
        List<Worn> items = new ArrayList<>();
        if (player != null) {
            for (int slot = 3; slot >= 0; slot--) {
                add(items, player.inventory.armorInventory[slot]);
            }
            ItemStack held = player.inventory.getCurrentItem();
            if (ArmorLayout.showsHeld()) {
                add(items, held);
            }
            int arrows = 0;
            for (ItemStack stack : player.inventory.mainInventory) {
                if (stack != null && stack.getItem() == Items.arrow) {
                    arrows += stack.stackSize;
                }
            }
            if (ArmorLayout.showsArrows(held != null && held.getItem() instanceof ItemBow, arrows)) {
                items.add(new Worn(new ItemStack(Items.arrow), arrows));
            }
        }
        if (items.isEmpty()) {
            if (!editing) {
                return null;
            }
            add(items, new ItemStack(Items.iron_helmet, 1, 40));
            add(items, new ItemStack(Items.iron_chestplate, 1, 140));
            add(items, new ItemStack(Items.iron_leggings));
            add(items, new ItemStack(Items.iron_boots));
            if (ArmorLayout.showsHeld()) {
                add(items, new ItemStack(Items.iron_sword));
            }
            if (ArmorLayout.showsArrows(false, 32)) {
                items.add(new Worn(new ItemStack(Items.arrow), 32));
            }
        }
        FontRenderer font = mc.fontRendererObj;
        int[] noteWidths = new int[items.size()];
        for (int i = 0; i < noteWidths.length; i++) {
            noteWidths[i] = font.getStringWidth(items.get(i).note);
        }
        ArmorLayout layout = new ArmorLayout(HudWidget.ARMOR, noteWidths);
        HudDrag.Box box = placer.box(HudWidget.ARMOR, layout.width, layout.height);
        begin(box);

        GlStateManager.enableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RenderHelper.enableGUIStandardItemLighting();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i).stack;
            int x = layout.itemX(i);
            int y = layout.itemY(i);
            mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
            if (ArmorLayout.slotStyle()) {
                // Without the bar a new item of the same kind is annotated: it has none to draw.
                int count = items.get(i).count;
                mc.getRenderItem().renderItemOverlayIntoGUI(font, ArmorLayout.bar() ? stack : new ItemStack(stack.getItem()), x, y,
                        count > 1 || stack.getItem() == Items.arrow ? String.valueOf(count) : null);
            }
        }
        // Everything the HUD draws after this expects lighting off.
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableBlend();
        for (int i = 0; i < items.size(); i++) {
            Worn item = items.get(i);
            font.drawStringWithShadow(item.note, layout.noteX(i, noteWidths[i]), layout.noteY(i),
                    ArmorLayout.noteColor(item.left, item.max));
        }
        GlStateManager.popMatrix();
        return box;
    }

    /** How much the player carries of each item the round is played for. */
    private static HudDrag.Box resources(HudLayout.Placer placer, Minecraft mc, EntityPlayer player, boolean editing) {
        List<ItemStack> stacks = new ArrayList<>();
        List<String> counts = new ArrayList<>();
        List<String> names = ResourceCounter.items(editing);
        for (int i = 0; i < names.size(); i++) {
            Item item = Item.getByNameOrId(names.get(i));
            if (item == null) {
                continue;
            }
            int carried = 0;
            if (player != null) {
                for (ItemStack stack : player.inventory.mainInventory) {
                    if (stack != null && stack.getItem() == item) {
                        carried += stack.stackSize;
                    }
                }
            }
            stacks.add(new ItemStack(item));
            counts.add(String.valueOf(ResourceCounter.count(i, carried)));
        }
        if (stacks.isEmpty()) {
            return null;
        }
        FontRenderer font = mc.fontRendererObj;
        int[] widths = new int[stacks.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = font.getStringWidth(counts.get(i));
        }
        ArmorLayout layout = new ArmorLayout(HudWidget.RESOURCES, widths);
        HudDrag.Box box = placer.box(HudWidget.RESOURCES, layout.width, layout.height);
        begin(box);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RenderHelper.enableGUIStandardItemLighting();
        for (int i = 0; i < stacks.size(); i++) {
            mc.getRenderItem().renderItemAndEffectIntoGUI(stacks.get(i), layout.itemX(i), layout.itemY(i));
        }
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableBlend();
        for (int i = 0; i < stacks.size(); i++) {
            font.drawStringWithShadow(counts.get(i), layout.noteX(i, widths[i]), layout.noteY(i), HudText.VALUE_COLOR);
        }
        GlStateManager.popMatrix();
        return box;
    }

    private static void add(List<Worn> items, ItemStack stack) {
        if (stack != null) {
            items.add(new Worn(stack, stack.stackSize));
        }
    }

    /** Each active effect as the inventory lists it: the icon, the name with its level, the time left. Compact: no name. */
    private static HudDrag.Box effects(HudLayout.Placer placer, Minecraft mc, EntityPlayer player, boolean editing) {
        Collection<PotionEffect> active = player == null ? Collections.<PotionEffect>emptyList() : player.getActivePotionEffects();
        if (active.isEmpty()) {
            if (!editing) {
                return null;
            }
            active = Collections.singletonList(new PotionEffect(Potion.moveSpeed.id, 1800, 1));
        }
        FontRenderer font = mc.fontRendererObj;
        boolean compact = "compact".equals(HudLayout.option(HudWidget.POTIONS, HudOption.EFFECT_STYLE));
        List<PotionEffect> effects = new ArrayList<>(active);
        List<String> names = new ArrayList<>();
        int width = 0;
        for (PotionEffect effect : effects) {
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            String name = compact ? "" : I18n.format(potion.getName());
            if (!compact && effect.getAmplifier() > 0 && effect.getAmplifier() < 10) {
                name += " " + I18n.format("enchantment.level." + (effect.getAmplifier() + 1));
            }
            names.add(name);
            width = Math.max(width, Math.max(font.getStringWidth(name), font.getStringWidth(Potion.getDurationString(effect))));
        }
        width += EFFECT + 3;
        int height = effects.size() * EFFECT_ROW - (EFFECT_ROW - EFFECT);
        HudDrag.Box box = placer.box(HudWidget.POTIONS, width, height);
        begin(box);
        for (int i = 0; i < effects.size(); i++) {
            PotionEffect effect = effects.get(i);
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            int y = i * EFFECT_ROW;
            if (potion.hasStatusIcon()) {
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.enableBlend();
                mc.getTextureManager().bindTexture(INVENTORY);
                int icon = potion.getStatusIconIndex();
                mc.ingameGUI.drawTexturedModalRect(0, y, icon % 8 * EFFECT, 198 + icon / 8 * EFFECT, EFFECT, EFFECT);
            }
            font.drawStringWithShadow(names.get(i), EFFECT + 3, y, HudText.VALUE_COLOR);
            font.drawStringWithShadow(Potion.getDurationString(effect), EFFECT + 3, y + (compact ? 5 : 9),
                    compact ? HudText.VALUE_COLOR : MUTED_COLOR);
        }
        GlStateManager.popMatrix();
        return box;
    }
}
