package de.ionnetwork.client.mixin;

import de.ionnetwork.client.commands.IonCommands;
import net.minecraft.network.play.client.C01PacketChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Cuts outgoing chat to what the current server accepts instead of vanilla's fixed 100 characters.
 * {@link IonCommands#maxChatLength()} is 100 until the server says it takes more and drops back to
 * 100 on every server switch, so a message that is too long for a server is never sent to it: a
 * 1.8 server disconnects whoever sends more than it reads. This holds for every chat packet,
 * whatever made it, not only for what is typed into the chat box.
 */
@Mixin(C01PacketChatMessage.class)
public abstract class C01PacketChatMessageMixin {

    @ModifyConstant(method = "<init>(Ljava/lang/String;)V", constant = @Constant(intValue = 100))
    private int ionclient$serverChatLength(int vanilla) {
        return IonCommands.maxChatLength();
    }
}
