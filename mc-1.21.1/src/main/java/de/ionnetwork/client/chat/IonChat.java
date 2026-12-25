package de.ionnetwork.client.chat;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.mixin.ChatComponentAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/**
 * The chat additions on 1.21.1 (see {@link IonChatRules}): timestamps, repeated messages shown
 * once with a count, the player's name in yellow, and copying the message under the mouse with a
 * right click.
 */
public final class IonChat {

    private static final IonChatRules.Repeats REPEATS = new IonChatRules.Repeats();
    private static final IonChatRules.Echo ECHO = new IonChatRules.Echo();
    /** The last message as it went into the chat: the one a repeat takes the place of. */
    private static Component lastShown;

    private IonChat() {
    }

    /** What the player sends, so its echo is not taken for a mention. */
    public static void sent(String message) {
        ECHO.sent(message, System.currentTimeMillis());
    }

    /**
     * A message on its way into {@code chat}: answered as the chat should show it. A repeat of the
     * message before it takes that one out first, so it is shown once, with a count.
     */
    public static Component incoming(ChatComponent chat, Component message) {
        boolean timestamps = IonSettings.chatTimestamps();
        boolean stacking = IonSettings.chatStacking();
        String mention = IonSettings.chatMention();
        boolean mentions = !IonSettings.MENTION_OFF.equals(mention);
        if (message == null || (!timestamps && !stacking && !mentions)) {
            REPEATS.reset();
            lastShown = null;
            return message;
        }
        long now = System.currentTimeMillis();
        Component shown = mentions ? mentioned(message, IonSettings.MENTION_SOUND.equals(mention), now) : message;
        int count = 1;
        if (stacking) {
            count = REPEATS.next(message.toString());
            if (count > 1 && !removeNewest(chat)) {
                count = 1;
            }
        } else {
            REPEATS.reset();
        }
        if (timestamps || count > 1) {
            MutableComponent line = Component.empty();
            if (timestamps) {
                line.append(Component.literal(IonChatRules.timestamp(now)).withStyle(ChatFormatting.GRAY));
            }
            line.append(shown);
            if (count > 1) {
                line.append(Component.literal(IonChatRules.repeats(count)).withStyle(ChatFormatting.GRAY));
            }
            shown = line;
        }
        lastShown = shown;
        return shown;
    }

    /** Takes the newest message out of the chat again, if it is still the one this class put there. */
    private static boolean removeNewest(ChatComponent chat) {
        ChatComponentAccessor access = (ChatComponentAccessor) chat;
        List<GuiMessage> messages = access.ionclient$allMessages();
        if (messages.isEmpty() || messages.get(0).content() != lastShown) {
            return false;
        }
        messages.remove(0);
        // Its wrapped lines are the first ones, the last of them (marked endOfEntry) in front.
        List<GuiMessage.Line> lines = access.ionclient$trimmedMessages();
        if (!lines.isEmpty()) {
            lines.remove(0);
            while (!lines.isEmpty() && !lines.get(0).endOfEntry()) {
                lines.remove(0);
            }
        }
        return true;
    }

    private static Component mentioned(Component message, boolean sound, long now) {
        Minecraft mc = Minecraft.getInstance();
        String name = mc.getUser().getName();
        String plain = message.getString();
        if (name == null || IonChatRules.mentions(plain, name).isEmpty() || ECHO.own(plain, now)) {
            return message;
        }
        if (sound) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F));
        }
        return highlight(message, name);
    }

    /** A copy of {@code component} with the name coloured in every text part. */
    private static MutableComponent highlight(Component component, String name) {
        MutableComponent out = null;
        if (component.getContents() instanceof PlainTextContents plain) {
            String text = plain.text();
            List<int[]> found = IonChatRules.mentions(text, name);
            if (!found.isEmpty()) {
                out = Component.empty().setStyle(component.getStyle());
                int copied = 0;
                for (int[] range : found) {
                    if (range[0] > copied) {
                        out.append(Component.literal(text.substring(copied, range[0])));
                    }
                    out.append(Component.literal(text.substring(range[0], range[1])).withStyle(ChatFormatting.YELLOW));
                    copied = range[1];
                }
                if (copied < text.length()) {
                    out.append(Component.literal(text.substring(copied)));
                }
            }
        }
        if (out == null) {
            out = MutableComponent.create(component.getContents()).setStyle(component.getStyle());
        }
        for (Component sibling : component.getSiblings()) {
            out.append(highlight(sibling, name));
        }
        return out;
    }

    /**
     * Copies the whole chat message under the mouse, without the timestamp or count this mod
     * added, and says so in the action bar. Answers whether there was a message there.
     */
    public static boolean copyUnderMouse(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = mc.gui.getChat();
        if (!chat.isChatFocused()) {
            return false;
        }
        // From the raw pointer: the chat is drawn higher while Steam's keyboard is docked (ChatScreenMixin).
        double x = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
        double y = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight()
                + IonSteamKeyboard.chatLift(screen.height);
        ChatComponentAccessor access = (ChatComponentAccessor) chat;
        int index = access.ionclient$lineIndexAt(access.ionclient$screenToChatX(x), access.ionclient$screenToChatY(y));
        List<GuiMessage.Line> lines = access.ionclient$trimmedMessages();
        if (index < 0 || index >= lines.size()) {
            return false;
        }
        // The lines are newest first and each message's last line is marked: count marks to find the message.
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
            return false;
        }
        String text = IonChatRules.undecorate(ChatFormatting.stripFormatting(messages.get(message).content().getString()));
        if (text.isEmpty()) {
            return false;
        }
        mc.keyboardHandler.setClipboard(text);
        mc.gui.setOverlayMessage(Component.literal(IonChatRules.COPIED), false);
        return true;
    }
}
