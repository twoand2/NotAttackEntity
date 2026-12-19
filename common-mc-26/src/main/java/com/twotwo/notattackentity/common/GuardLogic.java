package com.twotwo.notattackentity.common;

import com.mojang.blaze3d.platform.InputConstants;
import com.twotwo.notattackentity.core.Keys;
import com.twotwo.notattackentity.core.ProtectList;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 26.x용 공통 로직. common-mc/GuardLogic와 같은 동작을 26.x 이름으로 옮긴 것 (26.3·26.4, Fabric·NeoForge 공유).
 * 동작을 바꿀 땐 common-mc/GuardLogic와 같이 고칠 것.
 *
 * 1.21.1 → 26.3 차이 (원본 확인, 2026-12-19):
 * - 키 입력이 GLFW → SDL. org.lwjgl.glfw 없음 → InputConstants.KEY_H / PRESS / RELEASE / REPEAT, Type.KEYBOARD
 * - KeyMapping 분류가 문자열 → KeyMapping.Category(Identifier). 번역 키 "key.category.notattackentity.main"
 * - KeyMapping.matches(KeyEvent), KeyboardHandler.keyPress(long handle, int action, KeyEvent)
 * - ResourceLocation → Identifier, mc.screen → mc.gui.screen(), displayClientMessage → sendSystemMessage,
 *   level.random(protected) → getRandom(), SoundEvents.SHIELD_BLOCK이 Holder → value()
 * - 바닐라 KeyMapping.MAP이 키 하나에 목록(List) → 같은 키의 기능 모두가 신호를 받음. Fabric도 자리 양보 Mixin 불필요.
 */
public final class GuardLogic {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Keys.MOD_ID, "main"));
    public static final KeyMapping TOGGLE_KEY = new KeyMapping(
            Keys.KEY_TOGGLE, InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY);

    /** 종류 전체를 바꿀 때 파티클을 보여 줄 범위(블록) */
    private static final double AREA = 32.0;

    // 직접 만든 소리. 클라이언트 전용이라 레지스트리 등록 없이 sounds.json 이름만으로 재생된다.
    private static final SoundEvent GUARD_ONE = modSound("guard_one");
    private static final SoundEvent GUARD_ALL = modSound("guard_all");
    private static final SoundEvent GUARD_OFF = modSound("guard_off");

    private static final long BLOCK_SOUND_GAP_MS = 1000;
    private static long lastBlockSound;
    private static final long BLOCK_MESSAGE_GAP_MS = 3000;
    private static long lastBlockMessage;

    /** 엔티티를 보고 누른 키를 가져갔으면, 손을 뗄 때까지 같은 키의 반복 입력도 가져간다 */
    private static boolean holdingTakenKey;

    private GuardLogic() {}

    /**
     * 키보드 Mixin이 다른 모드보다 먼저 부른다. true면 이 키 입력을 없앤다(다른 모드에 안 감).
     * 엔티티를 보고 있을 때만 가져가고, 아니면 손대지 않아서 같은 키를 쓰는 다른 모드(무기 스킬 등)가 그대로 작동한다.
     */
    public static boolean onKeyPress(Minecraft mc, KeyEvent event, int action) {
        if (!TOGGLE_KEY.matches(event)) return false;
        if (action == InputConstants.RELEASE) {
            holdingTakenKey = false;
            return false;
        }
        if (action == InputConstants.REPEAT) return holdingTakenKey;
        if (mc.gui.screen() != null || mc.player == null) return false;
        Entity target = target(mc);
        if (target == null) return false;
        holdingTakenKey = true;
        toggle(mc, target);
        return true;
    }

    /** 매 클라이언트 틱. 키보드 키는 Mixin이 처리하므로, 여기선 마우스 버튼에 묶었을 때만 처리한다. */
    public static void onTick(Minecraft mc) {
        // 내장 서버(싱글·내가 연 LAN)가 "공격한 사람이 나인지" 알 수 있게 알려 줌
        if (mc.player != null) ProtectList.setOwner(mc.player.getStringUUID());
        boolean mouse = TOGGLE_KEY.saveString().startsWith("key.mouse.");
        while (TOGGLE_KEY.consumeClick()) {
            if (!mouse || mc.player == null) continue;
            Entity target = target(mc);
            if (target != null) toggle(mc, target);
        }
    }

    private static void toggle(Minecraft mc, Entity target) {
        ProtectList.State state = ProtectList.cycle(target.getStringUUID(), typeId(target));
        Component name = state == ProtectList.State.ENTITY ? target.getName() : target.getType().getDescription();
        show(mc, text(mc, Keys.messageFor(state), name));
        playToggleEffect(mc, target, state);
    }

    /**
     * 내장 서버의 "피해 받기 직전" 이벤트에서 부른다. 피해 주체가 이 컴퓨터의 플레이어이고 대상이 보호 중이면 true(피해 무효).
     * 휩쓸기·화살·모드 무기 스킬처럼 직접 때리기가 아닌 피해까지 막는다. 남의 멀티 서버에선 서버에 모드가 없어 안 불린다.
     */
    public static boolean shouldCancelDamage(Entity attacker, Entity target) {
        return attacker instanceof Player && target != null
                && ProtectList.blocksDamage(attacker.getStringUUID(), target.getStringUUID(), typeId(target));
    }

    /** 공격하려는 대상이 보호 중이면 효과·문구를 내고 true (호출한 쪽이 공격을 취소). */
    public static boolean blockAttack(Minecraft mc, Entity target) {
        if (mc.player == null || target == null) return false;
        if (!ProtectList.isProtected(target.getStringUUID(), typeId(target))) return false;
        // 연타해도 채팅이 도배되지 않게 막힘 문구는 최소 3초 간격, 소리는 1초 간격 (파티클은 매번)
        long now = System.currentTimeMillis();
        if (now - lastBlockMessage >= BLOCK_MESSAGE_GAP_MS) {
            lastBlockMessage = now;
            show(mc, text(mc, Keys.MSG_BLOCKED, TOGGLE_KEY.getTranslatedKeyMessage()));
        }
        if (now - lastBlockSound >= BLOCK_SOUND_GAP_MS) {
            lastBlockSound = now;
            sound(mc, SoundEvents.SHIELD_BLOCK.value(), 0.6f, 1.2f);
        }
        burst(mc, target, ParticleTypes.ENCHANTED_HIT, 6);
        return true;
    }

    public static Entity target(Minecraft mc) {
        return mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null;
    }

    private static void playToggleEffect(Minecraft mc, Entity target, ProtectList.State state) {
        switch (state) {
            case ENTITY -> {
                sound(mc, GUARD_ONE, 1.0f, 1.0f);
                burst(mc, target, ParticleTypes.HAPPY_VILLAGER, 10);
            }
            case TYPE -> {
                // 같은 종류 전체가 바뀌었다는 게 보이도록 주변의 같은 종류 모두에 표시
                sound(mc, GUARD_ALL, 1.0f, 1.0f);
                burst(mc, target, ParticleTypes.HAPPY_VILLAGER, 14);
                for (Entity other : sameTypeNearby(mc, target)) {
                    if (other != target) burst(mc, other, ParticleTypes.HAPPY_VILLAGER, 6);
                }
            }
            case NONE -> {
                // 해제는 항상 "종류 전체" 다음 단계라서 주변 같은 종류 모두에 표시
                sound(mc, GUARD_OFF, 1.0f, 1.0f);
                for (Entity other : sameTypeNearby(mc, target)) {
                    burst(mc, other, ParticleTypes.SMOKE, 6);
                }
            }
        }
    }

    private static Iterable<Entity> sameTypeNearby(Minecraft mc, Entity target) {
        return mc.level.getEntitiesOfClass(Entity.class, target.getBoundingBox().inflate(AREA),
                e -> e.getType() == target.getType());
    }

    private static void burst(Minecraft mc, Entity entity, ParticleOptions particle, int count) {
        var random = mc.level.getRandom();
        double w = entity.getBbWidth();
        double h = entity.getBbHeight();
        for (int i = 0; i < count; i++) {
            double x = entity.getX() + (random.nextDouble() - 0.5) * w * 1.4;
            double y = entity.getY() + random.nextDouble() * h * 1.1;
            double z = entity.getZ() + (random.nextDouble() - 0.5) * w * 1.4;
            mc.level.addParticle(particle, x, y, z, 0.0, 0.02, 0.0);
        }
    }

    private static SoundEvent modSound(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Keys.MOD_ID, name));
    }

    private static void sound(Minecraft mc, SoundEvent sound, float volume, float pitch) {
        mc.player.playSound(sound, volume, pitch);
    }

    private static String typeId(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    /** 현재 언어에 번역이 없으면 쉬운 영어 문구로 바꿔서 만든다. */
    private static Component text(Minecraft mc, String key, Object... args) {
        return Component.translatable(Keys.forLanguage(key, mc.options.languageCode), args);
    }

    private static void show(Minecraft mc, Component message) {
        // 액션바는 다른 표시에 묻힐 수 있어서 채팅창에 띄움
        mc.player.sendSystemMessage(message);
    }
}
