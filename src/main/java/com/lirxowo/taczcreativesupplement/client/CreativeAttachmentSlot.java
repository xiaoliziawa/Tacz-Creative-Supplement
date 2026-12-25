package com.lirxowo.taczcreativesupplement.client;

import com.lirxowo.taczcreativesupplement.Taczcreativesupplement;
import com.lirxowo.taczcreativesupplement.client.data.AttachmentPreview;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.InventoryAttachmentSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = Taczcreativesupplement.MODID, value = Dist.CLIENT)
public class CreativeAttachmentSlot extends InventoryAttachmentSlot {
    private final AttachmentPreview preview;
    private List<Component> changes;

    public CreativeAttachmentSlot(int x, int y, ItemStack item, Inventory inventory, AttachmentPreview preview, Button.OnPress onPress) {
        super(x, y, item, inventory, onPress);
        this.preview = preview;
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer) || !(Minecraft.getInstance().screen instanceof GunRefitScreen screen)) {
            return;
        }
        ItemStack item = event.getItemStack();
        var widgets = screen.children();
        for (int i = 0; i < widgets.size(); i++) {
            if (widgets.get(i) instanceof CreativeAttachmentSlot slot && slot.getItemStack() == item) {
                slot.appendChanges(event.getToolTip());
                return;
            }
        }
    }

    private void appendChanges(List<Component> tooltip) {
        if (changes == null) {
            changes = preview.compare(getItemStack());
        }
        for (int i = 0; i < changes.size(); i++) {
            tooltip.add(changes.get(i));
        }
    }
}
