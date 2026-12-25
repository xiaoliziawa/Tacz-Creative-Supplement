package com.lirxowo.taczcreativesupplement.client.data;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.modifier.IAttachmentModifier;
import com.tacz.guns.api.modifier.IAttachmentModifier.DiagramsData;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AttachmentPreview {
    private final IGun gun;
    private final ItemStack current;
    private final GunData data;
    private final HolderLookup.Provider registryAccess;
    private Properties baseline;

    private record Properties(int capacity, Map<String, DiagramsData> diagrams) {
    }

    public AttachmentPreview(IGun gun, ItemStack gunItem, HolderLookup.Provider registryAccess) {
        this.gun = gun;
        this.current = gunItem.copy();
        this.registryAccess = registryAccess;
        this.data = TimelessAPI.getCommonGunIndex(gun.getGunId(current)).map(CommonGunIndex::getGunData).orElse(null);
    }

    public List<Component> compare(ItemStack attachment) {
        if (data == null) {
            return List.of();
        }
        if (baseline == null) {
            baseline = properties(current);
        }
        ItemStack preview = current.copy();
        gun.installAttachment(registryAccess, preview, attachment);
        Properties fitted = properties(preview);
        List<Component> changes = new ArrayList<>();
        if (baseline.capacity() != fitted.capacity()) {
            changes.add(change("gui.tacz.gun_refit.property_diagrams.ammo_capacity",
                    baseline.capacity(), fitted.capacity(), fitted.capacity() > baseline.capacity()));
        }
        for (DiagramsData after : fitted.diagrams().values()) {
            DiagramsData before = baseline.diagrams().get(after.titleKey());
            if (before == null || before.defaultString().equals(after.defaultString())) {
                continue;
            }
            double delta = after.modifier().doubleValue() - before.modifier().doubleValue();
            if (delta == 0 || !Double.isFinite(delta)) {
                continue;
            }
            boolean improved = (delta > 0) == after.positivelyBetter();
            changes.add(change(after.titleKey(), before.defaultString(), after.defaultString(), improved));
        }
        return changes;
    }

    private static Component change(String titleKey, Object before, Object after, boolean improved) {
        return Component.translatable("gui.taczcreativesupplement.attachment_change",
                Component.translatable(titleKey), before, after)
                .withStyle(improved ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private Properties properties(ItemStack stack) {
        AttachmentCacheProperty cache = new AttachmentCacheProperty();
        cache.eval(stack, data);
        Map<String, DiagramsData> diagrams = new LinkedHashMap<>();
        for (IAttachmentModifier<?, ?> modifier : AttachmentPropertyManager.getModifiers().values()) {
            for (DiagramsData property : modifier.getPropertyDiagramsData(stack, data, cache)) {
                diagrams.put(property.titleKey(), property);
            }
        }
        return new Properties(ammoCapacity(stack), diagrams);
    }

    private int ammoCapacity(ItemStack stack) {
        if (gun.useInventoryAmmo(stack)) {
            return 0;
        }
        int chambered = gun.hasBulletInBarrel(stack) && data.getBolt() != Bolt.OPEN_BOLT ? 1 : 0;
        return AttachmentDataUtils.getAmmoCountWithAttachment(stack, data) + chambered;
    }
}
