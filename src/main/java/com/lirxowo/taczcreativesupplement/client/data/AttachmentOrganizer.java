package com.lirxowo.taczcreativesupplement.client.data;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.pojo.PackInfo;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.resource.index.CommonSlotAdapterIndex;
import com.tacz.guns.util.AllowAttachmentTagMatcher;
import com.tacz.guns.util.SlotAdapterHelper;
import com.tacz.guns.util.VirtualOemAttachment;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AttachmentOrganizer {

    public record PackGroup(String namespace, Component displayName, List<ResourceLocation> attachmentIds) {
    }

    public static List<PackGroup> organize(IGun gun, ItemStack gunItem, AttachmentType type) {
        if (!gun.allowAttachmentType(gunItem, type)) {
            return List.of();
        }
        ResourceLocation gunId = gun.getGunId(gunItem);
        ResourceLocation installed = gun.getAttachmentId(gunItem, type);
        ResourceLocation adapterId = SlotAdapterHelper.getSelectedAvailableSlotAdapter(gunItem, type);
        CommonSlotAdapterIndex adapter = adapterId == null ? null : TimelessAPI.getCommonSlotAdapterIndex(adapterId).orElse(null);

        Map<String, List<Map.Entry<ResourceLocation, CommonAttachmentIndex>>> grouped = new LinkedHashMap<>();
        for (var entry : TimelessAPI.getAllCommonAttachmentIndex()) {
            CommonAttachmentIndex index = entry.getValue();
            ResourceLocation attachmentId = entry.getKey();
            if (index.getType() != type || installed.equals(attachmentId)) continue;
            boolean allowed = adapter == null ? AllowAttachmentTagMatcher.match(gunId, attachmentId) : adapter.allowsAttachment(attachmentId);
            if (!allowed) continue;
            if ((index.getPojo().isHidden() || index.getPojo().isBuiltinAttachment())
                    && !VirtualOemAttachment.shouldShowIcon(gunId, attachmentId, type)) continue;

            String ns = attachmentId.getNamespace();
            grouped.computeIfAbsent(ns, k -> new ArrayList<>()).add(entry);
        }

        List<PackGroup> groups = new ArrayList<>();
        for (var nsEntry : grouped.entrySet()) {
            String ns = nsEntry.getKey();
            List<Map.Entry<ResourceLocation, CommonAttachmentIndex>> entries = nsEntry.getValue();

            entries.sort(Comparator.<Map.Entry<ResourceLocation, CommonAttachmentIndex>, Boolean>comparing(e -> !e.getValue().getPojo().isBuiltinAttachment())
                    .thenComparingInt(e -> e.getValue().getSort()).thenComparing(Map.Entry::getKey));

            List<ResourceLocation> sortedIds = entries.stream().map(Map.Entry::getKey).toList();

            Component displayName = resolveDisplayName(ns);
            groups.add(new PackGroup(ns, displayName, sortedIds));
        }

        groups.sort((a, b) -> {
            if ("tacz".equals(a.namespace())) return -1;
            if ("tacz".equals(b.namespace())) return 1;
            return a.displayName().getString().compareToIgnoreCase(b.displayName().getString());
        });

        return groups;
    }

    private static Component resolveDisplayName(String namespace) {
        PackInfo info = ClientAssetsManager.INSTANCE.getPackInfo(namespace);
        if (info != null) {
            String name = info.getName();
            if (name != null && !name.isEmpty()) {
                return Component.translatable(name);
            }
        }
        return Component.literal(namespace);
    }
}
