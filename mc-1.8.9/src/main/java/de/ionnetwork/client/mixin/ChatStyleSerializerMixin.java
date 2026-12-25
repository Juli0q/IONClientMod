package de.ionnetwork.client.mixin;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonSerializationContext;
import de.ionnetwork.client.IonRgbText;
import de.ionnetwork.client.text.IonRgbStyle;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Type;

/**
 * Reads {@code "color":"#rrggbb"} in a chat component. 1.8.9 looks the colour up among the sixteen
 * names, finds nothing and leaves the text uncoloured; here the style gets the RGB colour, and the
 * nearest of the sixteen for everything that only knows those.
 */
@Mixin(ChatStyle.Serializer.class)
public abstract class ChatStyleSerializerMixin {

    @Inject(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/util/ChatStyle;",
            at = @At("RETURN"), remap = false)
    private void ionclient$readRgb(JsonElement json, Type type, JsonDeserializationContext context, CallbackInfoReturnable<ChatStyle> cir) {
        ChatStyle style = cir.getReturnValue();
        if (style == null || !json.isJsonObject() || !(style instanceof IonRgbStyle)) {
            return;
        }
        JsonElement color = json.getAsJsonObject().get("color");
        if (color == null || !color.isJsonPrimitive()) {
            return;
        }
        int rgb = IonRgbText.parseHex(color.getAsString());
        if (rgb < 0) {
            return;
        }
        style.setColor(EnumChatFormatting.func_175744_a(IonRgbText.nearestLegacy(rgb)));
        ((IonRgbStyle) style).ionclient$rgb(rgb);
    }

    @Inject(method = "serialize(Lnet/minecraft/util/ChatStyle;Ljava/lang/reflect/Type;Lcom/google/gson/JsonSerializationContext;)Lcom/google/gson/JsonElement;",
            at = @At("RETURN"), remap = false)
    private void ionclient$writeRgb(ChatStyle style, Type type, JsonSerializationContext context, CallbackInfoReturnable<JsonElement> cir) {
        JsonElement json = cir.getReturnValue();
        if (json == null || !json.isJsonObject() || !(style instanceof IonRgbStyle)) {
            return;
        }
        Integer rgb = ((IonRgbStyle) style).ionclient$ownRgb();
        if (rgb != null) {
            json.getAsJsonObject().addProperty("color", IonRgbText.toHex(rgb));
        }
    }
}
