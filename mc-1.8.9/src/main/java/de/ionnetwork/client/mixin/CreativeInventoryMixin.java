package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.CreativeLever;
import de.ionnetwork.client.blocks.ModernItems;
import de.ionnetwork.client.gui.IonTooltip;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The modern blocks among the items, and the lever that takes them off the list. */
@Mixin(GuiContainerCreative.class)
public abstract class CreativeInventoryMixin extends InventoryEffectRenderer implements CreativeLever.Screen {

    @Shadow
    private static int selectedTabIndex;

    @Shadow
    private float currentScroll;

    protected CreativeInventoryMixin(Container container) {
        super(container);
    }

    @Shadow
    private void setCurrentCreativeTab(CreativeTabs tab) {
    }

    @Shadow
    private void updateCreativeSearch() {
    }

    @Inject(method = "setCurrentCreativeTab", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/creativetab/CreativeTabs;displayAllReleventItems(Ljava/util/List;)V"))
    private void ionclient$listModernBlocks(CreativeTabs tab, CallbackInfo ci) {
        if (tab != CreativeTabs.tabAllSearch) {
            CreativeLever.items(inventorySlots).addAll(ModernItems.of(tab));
        }
    }

    /** Forge filters the search tab here, once everything is on the list. */
    @Inject(method = "updateFilteredItems", at = @At("HEAD"), remap = false)
    private void ionclient$searchModernBlocks(CallbackInfo ci) {
        if (selectedTabIndex == CreativeTabs.tabAllSearch.getTabIndex()) {
            CreativeLever.items(inventorySlots).addAll(ModernItems.of(CreativeTabs.tabAllSearch));
        }
    }

    @Override
    public void ionclient$refreshItems() {
        CreativeTabs tab = CreativeTabs.creativeTabArray[selectedTabIndex];
        if (tab == CreativeTabs.tabAllSearch) {
            updateCreativeSearch();
        } else if (tab != CreativeTabs.tabInventory) {
            float scroll = currentScroll;
            setCurrentCreativeTab(tab);
            ionclient$show(null, scroll);
        }
    }

    @Override
    public void ionclient$show(CreativeTabs tab, float scroll) {
        if (tab != null) {
            setCurrentCreativeTab(tab);
        }
        currentScroll = scroll;
        CreativeLever.scrollTo(inventorySlots, scroll);
    }

    /** With the tabs, so that item tooltips and a held item are drawn over it. RETURN: vanilla leaves early on most tabs. */
    @Inject(method = "drawGuiContainerBackgroundLayer", at = @At("RETURN"))
    private void ionclient$drawLever(float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        CreativeLever.draw(guiLeft, guiTop, xSize);
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void ionclient$drawLeverTooltip(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (CreativeLever.contains(guiLeft, guiTop, xSize, mouseX, mouseY)) {
            IonTooltip.draw(CreativeLever.tooltip(), mouseX, mouseY, width, height, 0, fontRendererObj);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ionclient$pullLever(int mouseX, int mouseY, int button, CallbackInfo ci) {
        if (CreativeLever.contains(guiLeft, guiTop, xSize, mouseX, mouseY)) {
            if (button == 0) {
                CreativeLever.pull();
            }
            ci.cancel();
        }
    }
}
