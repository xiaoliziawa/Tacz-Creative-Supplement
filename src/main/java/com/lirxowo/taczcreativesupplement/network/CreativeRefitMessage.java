package com.lirxowo.taczcreativesupplement.network;

import com.lirxowo.taczcreativesupplement.Taczcreativesupplement;
import com.lirxowo.taczcreativesupplement.config.TaczSupplementConfig;
import com.tacz.guns.advancement.GunRefitTrigger;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ServerMessageRefreshRefitScreen;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.util.VirtualOemAttachment;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CreativeRefitMessage(ResourceLocation attachmentId, int gunSlotIndex,
                                   AttachmentType attachmentType) implements CustomPacketPayload {

    public static final Type<CreativeRefitMessage> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Taczcreativesupplement.MODID, "creative_refit"));

    public static final StreamCodec<ByteBuf, CreativeRefitMessage> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CreativeRefitMessage::attachmentId,
            ByteBufCodecs.INT, CreativeRefitMessage::gunSlotIndex,
            ByteBufCodecs.idMapper(AttachmentType::fromId, Enum::ordinal), CreativeRefitMessage::attachmentType,
            CreativeRefitMessage::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CreativeRefitMessage message, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!TaczSupplementConfig.isPlayerAllowed(player.isCreative())) {
                return;
            }
            Inventory inventory = player.getInventory();
            if (message.gunSlotIndex != inventory.selected) {
                return;
            }
            ItemStack gunItem = inventory.getItem(message.gunSlotIndex);
            IGun gun = IGun.getIGunOrNull(gunItem);
            if (gun == null || gun.hasAttachmentLock(gunItem)) {
                return;
            }
            ItemStack attachmentItem = AttachmentItemBuilder.create().setId(message.attachmentId).build();
            IAttachment attachment = IAttachment.getIAttachmentOrNull(attachmentItem);
            if (attachment == null) {
                return;
            }
            AttachmentType attachmentType = attachment.getType(attachmentItem);
            if (attachmentType == AttachmentType.NONE || attachmentType != message.attachmentType
                    || !gun.allowAttachmentType(gunItem, attachmentType)
                    || !gun.allowAttachment(gunItem, attachmentItem)) {
                return;
            }
            var registryAccess = player.registryAccess();
            ItemStack oldAttachment = gun.getAttachment(registryAccess, gunItem, attachmentType);
            boolean returnOldAttachment = !oldAttachment.isEmpty() && !VirtualOemAttachment.isMarked(oldAttachment);
            if (returnOldAttachment && inventory.getFreeSlot() == -1) {
                return;
            }
            VirtualOemAttachment.mark(attachmentItem);
            ItemStack beforeRefit = gunItem.copy();
            gun.installAttachment(registryAccess, gunItem, attachmentItem);
            GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
            if (returnOldAttachment) {
                inventory.add(oldAttachment);
            }
            AttachmentPropertyManager.postChangeEvent(player, gunItem);
            if (attachmentType == AttachmentType.EXTENDED_MAG) {
                gun.dropAllAmmo(player, gunItem);
            }
            player.inventoryMenu.broadcastChanges();
            NetworkHandler.sendToClientPlayer(ServerMessageRefreshRefitScreen.INSTANCE, player);
        });
    }
}
