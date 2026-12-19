package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.Keys;
import com.twotwo.notattackentity.core.ProtectList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * 1.12.2 전용 로직. 1.13 이후와 마인크래프트 내부 이름이 완전히 달라 common-mc를 못 쓰고 여기에 다 있다.
 * 1.12.2엔 기본 Mixin이 없어서(MixinBooter가 필요) 필수 모드를 늘리지 않도록 Forge 입력 이벤트만 쓴다.
 *
 * 키 공유: 보호 키는 Forge 키 분배에서 항상 '비활성'이라 같은 키를 쓰는 다른 모드에 신호를 양보하고,
 * 우리는 키보드/마우스 입력을 직접 읽는다. 엔티티를 보고 눌렀을 때만 같은 키의 다른 기능으로 간 입력을 없앤다.
 * 공격 막기: 입력 이벤트는 바닐라가 공격 키를 처리하기 직전에 오므로, 보호 대상이면 그때 공격 입력을 없앤다.
 * (공격 패킷은 AttackEntityEvent보다 먼저 서버로 가서, 1.12.2에선 그 이벤트로는 못 막는다.)
 */
public class GuardLogic112 {
    /** Forge 키 분배에서 절대 활성화되지 않는 키 → 같은 키를 쓰는 다른 모드가 항상 신호를 받음 */
    private static final IKeyConflictContext YIELD_ALWAYS = new IKeyConflictContext() {
        @Override public boolean isActive() { return false; }
        @Override public boolean conflicts(IKeyConflictContext other) { return false; }
    };

    static final KeyBinding TOGGLE_KEY = new KeyBinding(Keys.KEY_TOGGLE, YIELD_ALWAYS, Keyboard.KEY_H, Keys.KEY_CATEGORY);

    private static final double AREA = 32.0;
    private static final SoundEvent GUARD_ONE = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_one"));
    private static final SoundEvent GUARD_ALL = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_all"));
    private static final SoundEvent GUARD_OFF = new SoundEvent(new ResourceLocation(Keys.MOD_ID, "guard_off"));

    private static final long BLOCK_SOUND_GAP_MS = 1000;
    private static final long BLOCK_MESSAGE_GAP_MS = 3000;
    private long lastBlockSound;
    private long lastBlockMessage;

    private static final int NOT_HIDDEN = Integer.MIN_VALUE;
    /** onMouseEarly에서 잠깐 비운 공격 키 코드 (onMouseLate에서 되돌림) */
    private int hiddenAttackKey = NOT_HIDDEN;

    private final Minecraft mc = Minecraft.getMinecraft();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) {
            int code = Keyboard.getEventKey() == 0 ? Keyboard.getEventCharacter() + 256 : Keyboard.getEventKey();
            onPress(code);
        }
        blockAttack();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        int button = Mouse.getEventButton();
        if (button >= 0 && Mouse.getEventButtonState()) onPress(button - 100);
        blockAttack();
    }

    /**
     * 매 클라이언트 틱(START·END 둘 다, 다른 모드보다 먼저).
     * ① 내장 서버(싱글·내가 연 LAN)가 "공격한 사람이 나인지" 알 수 있게 알려 줌.
     * ② 공격 키를 '누르고 있는 동안' 매 틱 공격하는 무기(Better Survival 쌍절곤 등 — keyBindAttack.isKeyDown()을 매 틱 확인)가
     *    다른 곳에서 회전을 시작한 뒤 보호 대상 쪽으로 와도 공격하지 못하게, 보호 대상을 보면 공격 키 '누름 상태'를 푼다.
     *    다시 공격하려면 새로 클릭해야 함.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (mc.player == null) return;
        if (event.phase == TickEvent.Phase.END) ProtectList.setOwner(uuid(mc.player));
        KeyBinding attack = mc.gameSettings.keyBindAttack;
        if (!attack.isKeyDown()) return;
        Entity target = protectedTarget();
        if (target == null) return;
        KeyBinding.setKeyBindState(attack.getKeyCode(), false);
        blockedFeedback(target);
    }

    /** 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·RLCombat 왼손 공격 등)를 무효 */
    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        Entity attacker = event.getSource().getTrueSource();
        Entity target = event.getEntityLiving();
        if (attacker instanceof EntityPlayer && ProtectList.blocksDamage(uuid(attacker), uuid(target), typeId(target))) {
            event.setCanceled(true);
        }
    }

    /** 보호 키를 엔티티를 보고 눌렀으면 단계를 넘기고, 같은 키의 다른 기능으로 간 입력을 없앤다. */
    private void onPress(int code) {
        if (code == 0 || code != TOGGLE_KEY.getKeyCode()) return;
        if (mc.currentScreen != null || mc.player == null) return;
        Entity target = target();
        if (target == null) return;
        for (KeyBinding other : mc.gameSettings.keyBindings) {
            if (other != TOGGLE_KEY && other.getKeyCode() == code) {
                while (other.isPressed()) { /* 입력 없앰 */ }
            }
        }
        KeyBinding.setKeyBindState(code, false);
        toggle(target);
    }

    /**
     * 마우스 클릭은 MouseEvent가 바닐라 처리보다 먼저 온다. RLCombat(Better Combat 계열)은 여기서 직접 공격 패킷을 보내고,
     * 취소된 이벤트도 받으며(receiveCanceled) 취소 여부를 보지 않는다(RLCombat 2.0.8 확인).
     * 그래서 보호 대상이면 ① 이벤트를 취소하고(바닐라·취소를 지키는 모드) ② 같은 이벤트 동안만 공격 키를 비워
     * "공격 키 클릭인가" 검사를 통과하지 못하게 한 뒤, LOWEST에서 바로 되돌린다. 다른 모드 코드는 건드리지 않는다.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouseEarly(MouseEvent event) {
        if (!event.isButtonstate()) return;
        KeyBinding attack = mc.gameSettings.keyBindAttack;
        if (attack.getKeyCode() >= 0 || event.getButton() != attack.getKeyCode() + 100) return;
        Entity target = protectedTarget();
        if (target == null) return;
        event.setCanceled(true);
        hiddenAttackKey = attack.getKeyCode();
        attack.setKeyCode(0);
        blockedFeedback(target);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onMouseLate(MouseEvent event) {
        if (hiddenAttackKey == NOT_HIDDEN) return;
        mc.gameSettings.keyBindAttack.setKeyCode(hiddenAttackKey);
        hiddenAttackKey = NOT_HIDDEN;
    }

    /** 공격 키를 키보드에 묶은 경우: 바닐라가 공격 키를 처리하기 직전에 이번 공격 입력을 없앤다. */
    private void blockAttack() {
        Entity target = protectedTarget();
        if (target == null) return;
        boolean blocked = false;
        while (mc.gameSettings.keyBindAttack.isPressed()) blocked = true;
        if (blocked) blockedFeedback(target);
    }

    /** 바라보는 대상이 보호 중이면 그 대상, 아니면 null */
    private Entity protectedTarget() {
        if (mc.currentScreen != null || mc.player == null) return null;
        Entity target = target();
        if (target == null || !ProtectList.isProtected(uuid(target), typeId(target))) return null;
        return target;
    }

    private void blockedFeedback(Entity target) {
        long now = System.currentTimeMillis();
        if (now - lastBlockMessage >= BLOCK_MESSAGE_GAP_MS) {
            lastBlockMessage = now;
            show(text(Keys.MSG_BLOCKED, new TextComponentString(TOGGLE_KEY.getDisplayName())));
        }
        if (now - lastBlockSound >= BLOCK_SOUND_GAP_MS) {
            lastBlockSound = now;
            mc.player.playSound(SoundEvents.ITEM_SHIELD_BLOCK, 0.6f, 1.2f);
        }
        burst(target, EnumParticleTypes.CRIT_MAGIC, 6);
    }

    private void toggle(Entity target) {
        ProtectList.State state = ProtectList.cycle(uuid(target), typeId(target));
        ITextComponent name = state == ProtectList.State.ENTITY ? target.getDisplayName() : typeName(target);
        show(text(Keys.messageFor(state), name));
        if (state == ProtectList.State.ENTITY) {
            mc.player.playSound(GUARD_ONE, 1.0f, 1.0f);
            burst(target, EnumParticleTypes.VILLAGER_HAPPY, 10);
        } else if (state == ProtectList.State.TYPE) {
            // 같은 종류 전체가 바뀌었다는 게 보이도록 주변의 같은 종류 모두에 표시
            mc.player.playSound(GUARD_ALL, 1.0f, 1.0f);
            burst(target, EnumParticleTypes.VILLAGER_HAPPY, 14);
            for (Entity other : sameTypeNearby(target)) {
                if (other != target) burst(other, EnumParticleTypes.VILLAGER_HAPPY, 6);
            }
        } else {
            mc.player.playSound(GUARD_OFF, 1.0f, 1.0f);
            for (Entity other : sameTypeNearby(target)) burst(other, EnumParticleTypes.SMOKE_NORMAL, 6);
        }
    }

    private Entity target() {
        RayTraceResult hit = mc.objectMouseOver;
        return hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY ? hit.entityHit : null;
    }

    private List<Entity> sameTypeNearby(Entity target) {
        List<Entity> list = mc.world.getEntitiesWithinAABB(Entity.class, target.getEntityBoundingBox().grow(AREA));
        list.removeIf(e -> e.getClass() != target.getClass());
        return list;
    }

    private void burst(Entity entity, EnumParticleTypes particle, int count) {
        Random random = mc.world.rand;
        for (int i = 0; i < count; i++) {
            double x = entity.posX + (random.nextDouble() - 0.5) * entity.width * 1.4;
            double y = entity.posY + random.nextDouble() * entity.height * 1.1;
            double z = entity.posZ + (random.nextDouble() - 0.5) * entity.width * 1.4;
            mc.world.spawnParticle(particle, x, y, z, 0.0, 0.02, 0.0);
        }
    }

    private static String uuid(Entity entity) {
        return entity.getUniqueID().toString();
    }

    private static String typeId(Entity entity) {
        if (entity instanceof EntityPlayer) return "minecraft:player";
        ResourceLocation id = EntityList.getKey(entity);
        return id != null ? id.toString() : entity.getClass().getName();
    }

    private static ITextComponent typeName(Entity entity) {
        String name = EntityList.getEntityString(entity);
        return name != null ? new TextComponentTranslation("entity." + name + ".name") : new TextComponentString(entity.getName());
    }

    /** 현재 언어에 번역이 없으면 쉬운 영어 문구로 바꿔서 만든다. */
    private ITextComponent text(String key, Object... args) {
        return new TextComponentTranslation(Keys.forLanguage(key, mc.gameSettings.language), args);
    }

    private void show(ITextComponent message) {
        // 액션바는 다른 표시에 묻힐 수 있어서 채팅창에 띄움
        mc.ingameGUI.getChatGUI().printChatMessage(message);
    }
}
