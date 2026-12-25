package de.ionnetwork.client.chat;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.mixin.GuiNewChatAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;

import java.util.List;

/**
 * The chat additions on 1.8.9 (see {@link IonChatRules}): timestamps, repeated messages shown once
 * with a count, the player's name in yellow, and the text of the message under the mouse for a
 * right click to copy.
 */
public final class IonChat {

    /**
     * Repeated messages replace each other through vanilla's own "chat line id": a message printed
     * with the id of an earlier one takes its place. The ids come from this range, far from zero
     * (no id) and from the small numbers other mods use.
     */
    private static final int FIRST_LINE_ID = 0x494F0000;
    private static final int LINE_IDS = 0x10000;

    private static final IonChatRules.Repeats REPEATS = new IonChatRules.Repeats();
    private static final IonChatRules.Echo ECHO = new IonChatRules.Echo();
    private static int lineIds;
    private static int lineId;

    private IonChat() {
    }

    /** A message as the chat should show it, and the chat line id to print it with. */
    public static final class Line {
        public final IChatComponent message;
        public final int id;

        Line(IChatComponent message, int id) {
            this.message = message;
            this.id = id;
        }
    }

    /** What the player sends, so its echo is not taken for a mention. */
    public static void sent(String message) {
        ECHO.sent(message, System.currentTimeMillis());
    }

    /** A message on its way into the chat; null when no chat addition is on and it goes in as it is. */
    public static Line incoming(IChatComponent message) {
        boolean timestamps = IonSettings.chatTimestamps();
        boolean stacking = IonSettings.chatStacking();
        String mention = IonSettings.chatMention();
        boolean mentions = !IonSettings.MENTION_OFF.equals(mention);
        if (message == null || (!timestamps && !stacking && !mentions)) {
            return null;
        }
        long now = System.currentTimeMillis();
        IChatComponent shown = mentions ? mentioned(message, IonSettings.MENTION_SOUND.equals(mention), now) : message;
        int id = 0;
        int count = 1;
        if (stacking) {
            count = REPEATS.next(message.getFormattedText());
            if (count == 1) {
                lineId = FIRST_LINE_ID + lineIds;
                lineIds = (lineIds + 1) % LINE_IDS;
            }
            id = lineId;
        } else {
            REPEATS.reset();
        }
        if (timestamps || count > 1) {
            IChatComponent line = new ChatComponentText("");
            if (timestamps) {
                line.appendSibling(quiet(IonChatRules.timestamp(now)));
            }
            line.appendSibling(shown);
            if (count > 1) {
                line.appendSibling(quiet(IonChatRules.repeats(count)));
            }
            shown = line;
        }
        return new Line(shown, id);
    }

    private static IChatComponent quiet(String text) {
        return new ChatComponentText("\u00a7" + IonChatRules.QUIET_COLOR + text);
    }

    private static IChatComponent mentioned(IChatComponent message, boolean sound, long now) {
        Minecraft mc = Minecraft.getMinecraft();
        String name = mc.getSession() == null ? null : mc.getSession().getUsername();
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(message.getUnformattedText());
        if (name == null || plain == null || IonChatRules.mentions(plain, name).isEmpty() || ECHO.own(plain, now)) {
            return message;
        }
        if (sound) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("random.orb"), 1.0F));
        }
        return highlight(message.createCopy(), name);
    }

    /** Colours the name in every text part of {@code component} (a copy the caller owns). */
    private static IChatComponent highlight(IChatComponent component, String name) {
        IChatComponent out = component;
        if (component instanceof ChatComponentText) {
            String text = ((ChatComponentText) component).getChatComponentText_TextValue();
            String marked = IonChatRules.markLegacy(text, name, component.getChatStyle().getFormattingCode());
            if (!marked.equals(text)) {
                ChatComponentText copy = new ChatComponentText(marked);
                copy.setChatStyle(component.getChatStyle());
                for (IChatComponent sibling : component.getSiblings()) {
                    copy.appendSibling(sibling);
                }
                out = copy;
            }
        }
        List<IChatComponent> siblings = out.getSiblings();
        for (int i = 0; i < siblings.size(); i++) {
            siblings.set(i, highlight(siblings.get(i), name));
        }
        return out;
    }

    /**
     * The text of the whole chat message under the mouse, without colours and without the timestamp
     * or count this mod added; null when the mouse is on none. The chat keeps its messages and the
     * lines it wrapped them into in the same order, so the message is found by wrapping each one
     * again and counting lines.
     *
     * @param screenHeight the chat screen's height, for where Steam's keyboard has moved the chat
     */
    public static String messageUnderMouse(int screenHeight) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiNewChat chat = mc.ingameGUI.getChatGUI();
        if (!chat.getChatOpen()) {
            return null;
        }
        int scale = new ScaledResolution(mc).getScaleFactor();
        float chatScale = chat.getChatScale();
        int x = MathHelper.floor_float((Mouse.getX() / scale - 3) / chatScale);
        int y = MathHelper.floor_float(((Mouse.getY() - IonSteamKeyboard.chatLift(screenHeight) * scale) / scale - 27) / chatScale);
        if (x < 0 || y < 0) {
            return null;
        }
        GuiNewChatAccessor access = (GuiNewChatAccessor) chat;
        List<ChatLine> drawn = access.ionclient$drawnLines();
        int shown = Math.min(chat.getLineCount(), drawn.size());
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT;
        int width = MathHelper.floor_float(chat.getChatWidth() / chatScale);
        if (x > width || y >= lineHeight * shown + shown) {
            return null;
        }
        int index = y / lineHeight + access.ionclient$scrollPos();
        if (index < 0 || index >= drawn.size()) {
            return null;
        }
        int line = 0;
        for (ChatLine message : access.ionclient$messages()) {
            line += GuiUtilRenderComponents.splitText(message.getChatComponent(), width, mc.fontRendererObj, false, false).size();
            if (index < line) {
                String plain = EnumChatFormatting.getTextWithoutFormattingCodes(message.getChatComponent().getUnformattedText());
                return plain == null ? null : IonChatRules.undecorate(plain);
            }
        }
        return null;
    }
}
