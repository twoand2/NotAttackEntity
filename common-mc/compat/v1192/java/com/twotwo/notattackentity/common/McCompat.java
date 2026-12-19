package com.twotwo.notattackentity.common;

import com.twotwo.notattackentity.core.Keys;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;

/** 1.19 ~ 1.19.2용. (1.19.3 전에는 Registry.ENTITY_TYPE, SoundEvent 생성자를 씀) */
final class McCompat {
    private McCompat() {}

    /** 클라이언트 전용이라 레지스트리 등록 없이 sounds.json 이름만으로 재생된다. */
    static SoundEvent modSound(String name) {
        return new SoundEvent(new ResourceLocation(Keys.MOD_ID, name));
    }

    static String typeId(Entity entity) {
        return Registry.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    static Component translatable(String key, Object... args) {
        return Component.translatable(key, args);
    }
}
