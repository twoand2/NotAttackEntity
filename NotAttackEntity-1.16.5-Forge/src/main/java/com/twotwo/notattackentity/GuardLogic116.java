package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.Keys;
import com.twotwo.notattackentity.core.ProtectList;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particles.IParticleData;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * 1.16.5용 공통 로직. common-mc/GuardLogic와 같은 동작이지만
 * Java 8 문법 + 1.16.5 이름(메서드는 Mojang 이름, 클래스·패키지는 옛 MCP 이름: KeyBinding, ITextComponent 등)으로 옮긴 것.
 * 동작을 바꿀 땐 common-mc/GuardLogic와 같이 고칠 것.
 *
 * Forge 1.16.5는 KeyBinding.click이 lookupActive로 '활성 키 하나'에만 신호를 준다(1.20.1은 전부에게 줌).
 * 그래서 보호 키는 항상 비활성 컨텍스트로 두어 같은 키의 다른 모드에 자리를 양보하고,
 * 키보드는 KeyboardHandlerMixin이, 마우스 버튼은 onMouseButton이 직접 받는다.
 */
public final class GuardLogic116 {
    /** Forge 키 분배에서 절대 활성화되지 않는 키 → 같은 키를 쓰는 다른 모드가 항상 신호를 받음 */
    private static final IKeyConflictContext YIELD_ALWAYS = new IKeyConflictContext() {
        @Override public boolean isActive() { return false; }
        @Override public boolean conflicts(IKeyConflictContext other) { return false; }
    };

    public static final KeyBinding TOGGLE_KEY = new KeyBinding(
            Keys.KEY_TOGGLE, YIELD_ALWAYS, InputMappings.Type.KEYSYM, GLFW.GLFW_KEY_H, Keys.KEY_CATEGORY);

    /** 종류 전체를 바꿀 때 파티클을 보여 줄 범위(블록) */
    private static final double AREA = 32.0;

    // 직접 만든 소리. 클라이언트 전용이라 레지스트리 등록 없이 sounds.json 이름만으로 재생된다.
    private static final SoundEvent GUARD_ONE = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_one"));
    private static final SoundEvent GUARD_ALL = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_all"));
    private static final SoundEvent GUARD_OFF = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_off"));

    private static final long BLOCK_SOUND_GAP_MS = 1000;
    private static long lastBlockSound;
    private static final long BLOCK_MESSAGE_GAP_MS = 3000;
    private static long lastBlockMessage;

    /** 엔티티를 보고 누른 키를 가져갔으면, 손을 뗄 때까지 같은 키의 반복 입력도 가져간다 */
    private static boolean holdingTakenKey;

    private GuardLogic116() {}

    /**
     * 키보드 Mixin이 다른 모드보다 먼저 부른다. true면 이 키 입력을 없앤다(다른 모드에 안 감).
     * 엔티티를 보고 있을 때만 가져가고, 아니면 손대지 않아서 같은 키를 쓰는 다른 모드가 그대로 작동한다.
     */
    public static boolean onKeyPress(Minecraft mc, int keyCode, int scanCode, int action) {
        if (!TOGGLE_KEY.matches(keyCode, scanCode)) return false;
        if (action == GLFW.GLFW_RELEASE) {
            holdingTakenKey = false;
            return false;
        }
        if (action == GLFW.GLFW_REPEAT) return holdingTakenKey;
        if (mc.screen != null || mc.player == null) return false;
        Entity target = target(mc);
        if (target == null) return false;
        holdingTakenKey = true;
        toggle(mc, target);
        return true;
    }

    /** 마우스 버튼에 묶었을 때만 쓰인다 (키보드 키는 Mixin이 처리). */
    public static void onMouseButton(Minecraft mc, int button, int action) {
        if (action != GLFW.GLFW_PRESS || !TOGGLE_KEY.matchesMouse(button)) return;
        if (mc.screen != null || mc.player == null) return;
        Entity target = target(mc);
        if (target != null) toggle(mc, target);
    }

    /** 매 클라이언트 틱: 내장 서버(싱글·내가 연 LAN)가 "공격한 사람이 나인지" 알 수 있게 알려 줌 */
    public static void onTick(Minecraft mc) {
        if (mc.player != null) ProtectList.setOwner(mc.player.getStringUUID());
    }

    /** 내장 서버의 피해 판정: 피해 주체가 이 컴퓨터의 플레이어이고 대상이 보호 중이면 true(피해 무효). */
    public static boolean shouldCancelDamage(Entity attacker, Entity target) {
        return attacker instanceof PlayerEntity && target != null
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
            mc.player.playSound(SoundEvents.SHIELD_BLOCK, 0.6f, 1.2f);
        }
        burst(mc, target, ParticleTypes.ENCHANTED_HIT, 6);
        return true;
    }

    public static Entity target(Minecraft mc) {
        return mc.hitResult instanceof EntityRayTraceResult ? ((EntityRayTraceResult) mc.hitResult).getEntity() : null;
    }

    private static void toggle(Minecraft mc, Entity target) {
        ProtectList.State state = ProtectList.cycle(target.getStringUUID(), typeId(target));
        ITextComponent name = state == ProtectList.State.ENTITY ? target.getName() : target.getType().getDescription();
        show(mc, text(mc, Keys.messageFor(state), name));
        if (state == ProtectList.State.ENTITY) {
            mc.player.playSound(GUARD_ONE, 1.0f, 1.0f);
            burst(mc, target, ParticleTypes.HAPPY_VILLAGER, 10);
        } else if (state == ProtectList.State.TYPE) {
            // 같은 종류 전체가 바뀌었다는 게 보이도록 주변의 같은 종류 모두에 표시
            mc.player.playSound(GUARD_ALL, 1.0f, 1.0f);
            burst(mc, target, ParticleTypes.HAPPY_VILLAGER, 14);
            for (Entity other : sameTypeNearby(mc, target)) {
                if (other != target) burst(mc, other, ParticleTypes.HAPPY_VILLAGER, 6);
            }
        } else {
            // 해제는 항상 "종류 전체" 다음 단계라서 주변 같은 종류 모두에 표시
            mc.player.playSound(GUARD_OFF, 1.0f, 1.0f);
            for (Entity other : sameTypeNearby(mc, target)) burst(mc, other, ParticleTypes.SMOKE, 6);
        }
    }

    private static Iterable<Entity> sameTypeNearby(Minecraft mc, Entity target) {
        return mc.level.getEntitiesOfClass(Entity.class, target.getBoundingBox().inflate(AREA),
                e -> e.getType() == target.getType());
    }

    private static void burst(Minecraft mc, Entity entity, IParticleData particle, int count) {
        Random random = mc.level.random;
        double w = entity.getBbWidth();
        double h = entity.getBbHeight();
        for (int i = 0; i < count; i++) {
            double x = entity.getX() + (random.nextDouble() - 0.5) * w * 1.4;
            double y = entity.getY() + random.nextDouble() * h * 1.1;
            double z = entity.getZ() + (random.nextDouble() - 0.5) * w * 1.4;
            mc.level.addParticle(particle, x, y, z, 0.0, 0.02, 0.0);
        }
    }

    private static String typeId(Entity entity) {
        return Registry.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    /** 현재 언어에 번역이 없으면 쉬운 영어 문구로 바꿔서 만든다. */
    private static ITextComponent text(Minecraft mc, String key, Object... args) {
        return new TranslationTextComponent(Keys.forLanguage(key, mc.options.languageCode), args);
    }

    private static void show(Minecraft mc, ITextComponent message) {
        // 액션바는 다른 표시에 묻힐 수 있어서 채팅창에 띄움
        mc.player.displayClientMessage(message, false);
    }
}
