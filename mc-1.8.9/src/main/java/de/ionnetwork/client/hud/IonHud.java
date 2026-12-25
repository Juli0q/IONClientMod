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
 * wording and the keystrokes' boxes are shared too ({@link HudText}, {@link Keystrokes}).
 */
public final class IonHud {

    public static final CpsCounter LEFT_CLICKS = new CpsCounter();
    public static final CpsCounter RIGHT_CLICKS = new CpsCounter();

    private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");
    private static final int ITEM = 16;
    private static final int EFFECT = 18;
    private static final int EFFECT_ROW = EFFECT + 2;
    private static final int LOW_COLOR = 0xFFFF5555;
    private static final int WORN_COLOR = 0xFFFFFF55;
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
                    box = text(widget, placer, player == null ? HudText.coords(0, 64, 0, 180)
                            : HudText.coords(player.posX, player.getEntityBoundingBox().minY, player.posZ, player.rotationYaw));
                    break;
                case SPRINT:
                    List<HudText.Line> toggled = HudText.toggled(IonGame.sprintToggled(), IonGame.sneakToggled());
                    box = text(widget, placer, toggled.isEmpty() && editing ? HudText.toggled(true, false) : toggled);
                    break;
                case KEYSTROKES:
                    box = keystrokes(placer, mc);
                    break;
                case ARMOR:
                    box = armor(placer, mc, player, editing);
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

    private static HudDrag.Box text(HudWidget widget, HudLayout.Placer placer, List<HudText.Line> lines) {
        if (lines.isEmpty()) {
            return null;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int width = 0;
        for (HudText.Line line : lines) {
            width = Math.max(width, font.getStringWidth(line.prefix()) + font.getStringWidth(line.value));
        }
        int height = lines.size() * HudText.LINE_HEIGHT - 1;
        int[] at = placer.place(widget, width, height);
        int y = at[1];
        for (HudText.Line line : lines) {
            font.drawStringWithShadow(line.prefix(), at[0], y, HudText.LABEL_COLOR);
            font.drawStringWithShadow(line.value, at[0] + font.getStringWidth(line.prefix()), y, HudText.VALUE_COLOR);
            y += HudText.LINE_HEIGHT;
        }
        return new HudDrag.Box(widget, at[0], at[1], width, height);
    }

    private static HudDrag.Box keystrokes(HudLayout.Placer placer, Minecraft mc) {
        FontRenderer font = mc.fontRendererObj;
        GameSettings keys = mc.gameSettings;
        int[] at = placer.place(HudWidget.KEYSTROKES, Keystrokes.WIDTH, Keystrokes.HEIGHT);
        for (Keystrokes.Box box : Keystrokes.BOXES) {
            KeyBinding key = binding(keys, box.key);
            boolean down = key.isKeyDown();
            int x = at[0] + box.x;
            int y = at[1] + box.y;
            Gui.drawRect(x, y, x + box.width, y + box.height, down ? Keystrokes.DOWN_FILL : Keystrokes.UP_FILL);
            int color = down ? Keystrokes.DOWN_TEXT : Keystrokes.UP_TEXT;
            String label = Keystrokes.label(box.key, GameSettings.getKeyDisplayString(key.getKeyCode()));
            if (label == null) {
                int left = x + (box.width - Keystrokes.JUMP_LINE_WIDTH) / 2;
                int top = y + box.height / 2 - 1;
                Gui.drawRect(left, top, left + Keystrokes.JUMP_LINE_WIDTH, top + 1, color);
            } else {
                font.drawString(label, x + (box.width - font.getStringWidth(label) + 1) / 2, y + (box.height - 7) / 2, color);
            }
        }
        return new HudDrag.Box(HudWidget.KEYSTROKES, at[0], at[1], Keystrokes.WIDTH, Keystrokes.HEIGHT);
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

    /** Helmet to boots, then the held item, each with what is left of it; arrows under a held bow. */
    private static HudDrag.Box armor(HudLayout.Placer placer, Minecraft mc, EntityPlayer player, boolean editing) {
        List<ItemStack> stacks = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        if (player != null) {
            for (int slot = 3; slot >= 0; slot--) {
                add(stacks, notes, player.inventory.armorInventory[slot]);
            }
            ItemStack held = player.inventory.getCurrentItem();
            add(stacks, notes, held);
            if (held != null && held.getItem() instanceof ItemBow) {
                int arrows = 0;
                for (ItemStack stack : player.inventory.mainInventory) {
                    if (stack != null && stack.getItem() == Items.arrow) {
                        arrows += stack.stackSize;
                    }
                }
                stacks.add(new ItemStack(Items.arrow));
                notes.add(String.valueOf(arrows));
            }
        }
        if (stacks.isEmpty()) {
            if (!editing) {
                return null;
            }
            add(stacks, notes, new ItemStack(Items.iron_helmet));
            add(stacks, notes, new ItemStack(Items.iron_chestplate));
            add(stacks, notes, new ItemStack(Items.iron_leggings));
            add(stacks, notes, new ItemStack(Items.iron_boots));
            add(stacks, notes, new ItemStack(Items.iron_sword));
        }
        FontRenderer font = mc.fontRendererObj;
        int width = 0;
        for (String note : notes) {
            width = Math.max(width, font.getStringWidth(note));
        }
        width = ITEM + (width > 0 ? 2 + width : 0);
        int height = stacks.size() * ITEM;
        int[] at = placer.place(HudWidget.ARMOR, width, height);

        GlStateManager.enableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RenderHelper.enableGUIStandardItemLighting();
        for (int i = 0; i < stacks.size(); i++) {
            mc.getRenderItem().renderItemAndEffectIntoGUI(stacks.get(i), at[0], at[1] + i * ITEM);
        }
        // Everything the HUD draws after this expects lighting off.
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableBlend();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            int color = HudText.VALUE_COLOR;
            if (stack.isItemStackDamageable() && stack.getItem() != Items.arrow) {
                float left = 1.0F - stack.getItemDamage() / (float) stack.getMaxDamage();
                color = left <= 0.2F ? LOW_COLOR : left <= 0.5F ? WORN_COLOR : HudText.VALUE_COLOR;
            }
            font.drawStringWithShadow(notes.get(i), at[0] + ITEM + 2, at[1] + i * ITEM + 4, color);
        }
        return new HudDrag.Box(HudWidget.ARMOR, at[0], at[1], width, height);
    }

    private static void add(List<ItemStack> stacks, List<String> notes, ItemStack stack) {
        if (stack == null) {
            return;
        }
        stacks.add(stack);
        notes.add(stack.isItemStackDamageable() ? String.valueOf(stack.getMaxDamage() - stack.getItemDamage())
                : stack.stackSize > 1 ? String.valueOf(stack.stackSize) : "");
    }

    /** Each active effect as the inventory lists it: the icon, the name with its level, the time left. */
    private static HudDrag.Box effects(HudLayout.Placer placer, Minecraft mc, EntityPlayer player, boolean editing) {
        Collection<PotionEffect> active = player == null ? Collections.<PotionEffect>emptyList() : player.getActivePotionEffects();
        if (active.isEmpty()) {
            if (!editing) {
                return null;
            }
            active = Collections.singletonList(new PotionEffect(Potion.moveSpeed.id, 1800, 1));
        }
        FontRenderer font = mc.fontRendererObj;
        List<PotionEffect> effects = new ArrayList<>(active);
        List<String> names = new ArrayList<>();
        int width = 0;
        for (PotionEffect effect : effects) {
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            String name = I18n.format(potion.getName());
            if (effect.getAmplifier() > 0 && effect.getAmplifier() < 10) {
                name += " " + I18n.format("enchantment.level." + (effect.getAmplifier() + 1));
            }
            names.add(name);
            width = Math.max(width, Math.max(font.getStringWidth(name), font.getStringWidth(Potion.getDurationString(effect))));
        }
        width += EFFECT + 3;
        int height = effects.size() * EFFECT_ROW - (EFFECT_ROW - EFFECT);
        int[] at = placer.place(HudWidget.POTIONS, width, height);
        for (int i = 0; i < effects.size(); i++) {
            PotionEffect effect = effects.get(i);
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            int y = at[1] + i * EFFECT_ROW;
            if (potion.hasStatusIcon()) {
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.enableBlend();
                mc.getTextureManager().bindTexture(INVENTORY);
                int icon = potion.getStatusIconIndex();
                mc.ingameGUI.drawTexturedModalRect(at[0], y, icon % 8 * EFFECT, 198 + icon / 8 * EFFECT, EFFECT, EFFECT);
            }
            font.drawStringWithShadow(names.get(i), at[0] + EFFECT + 3, y, HudText.VALUE_COLOR);
            font.drawStringWithShadow(Potion.getDurationString(effect), at[0] + EFFECT + 3, y + 9, MUTED_COLOR);
        }
        return new HudDrag.Box(HudWidget.POTIONS, at[0], at[1], width, height);
    }
}
