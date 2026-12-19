package com.twotwo.notattackentity;

import com.twotwo.notattackentity.common.GuardLogic;
import com.twotwo.notattackentity.core.ProtectList;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

// ===== 버전별 코드 (1.18.2 Forge): 이벤트 연결만 =====
public class NotAttackEntityClient {
    /**
     * Forge 1.18.2의 KeyMapping.click은 lookupActive로 '활성 키 하나'에만 신호를 준다(원본 확인).
     * 보호 키를 항상 비활성으로 두어 같은 키를 쓰는 다른 모드에 자리를 양보한다.
     * 키보드는 KeyboardHandlerMixin, 마우스 버튼은 MouseInputEvent로 직접 받는다.
     */
    private static final IKeyConflictContext YIELD_ALWAYS = new IKeyConflictContext() {
        @Override public boolean isActive() { return false; }
        @Override public boolean conflicts(IKeyConflictContext other) { return false; }
    };

    static void init(IEventBus modBus) {
        ProtectList.load(FMLPaths.CONFIGDIR.get());
        GuardLogic.TOGGLE_KEY.setKeyConflictContext(YIELD_ALWAYS);
        modBus.addListener((FMLClientSetupEvent e) ->
                e.enqueueWork(() -> ClientRegistry.registerKeyBinding(GuardLogic.TOGGLE_KEY)));
        MinecraftForge.EVENT_BUS.addListener((InputEvent.MouseInputEvent e) ->
                GuardLogic.onMouseButton(Minecraft.getInstance(), e.getButton(), e.getAction()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) GuardLogic.onTick(Minecraft.getInstance());
        });
        MinecraftForge.EVENT_BUS.addListener((InputEvent.ClickInputEvent e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (e.isAttack() && GuardLogic.blockAttack(mc, GuardLogic.target(mc))) {
                e.setCanceled(true);
                e.setSwingHand(false);
            }
        });
        // 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·스킬 등)를 무효
        MinecraftForge.EVENT_BUS.addListener((LivingAttackEvent e) -> {
            if (GuardLogic.shouldCancelDamage(e.getSource().getEntity(), e.getEntity())) e.setCanceled(true);
        });
    }
}
