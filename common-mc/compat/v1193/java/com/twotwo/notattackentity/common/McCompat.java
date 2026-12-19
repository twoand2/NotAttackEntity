package com.twotwo.notattackentity.common;

import com.twotwo.notattackentity.core.Keys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;

/** 1.19.3 ~ 1.21.1용. (BuiltInRegistries, createVariableRangeEvent는 1.19.3부터) */
final class McCompat {
    private McCompat() {}

    /** 클라이언트 전용이라 레지스트리 등록 없이 sounds.json 이름만으로 재생된다. */
    static SoundEvent modSound(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.tryBuild(Keys.MOD_ID, name));
    }

    static String typeId(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    static Component translatable(String key, Object... args) {
        return Component.translatable(key, args);
    }
}
