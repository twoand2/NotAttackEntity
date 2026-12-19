package com.twotwo.notattackentity;

import com.twotwo.notattackentity.common.GuardLogic;
import com.twotwo.notattackentity.core.ProtectList;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLPaths;

// ===== 버전별 코드 (1.20.1 Forge): 이벤트 연결만 =====
public class NotAttackEntityClient {
    static void init(IEventBus modBus) {
        ProtectList.load(FMLPaths.CONFIGDIR.get());
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(GuardLogic.TOGGLE_KEY));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) GuardLogic.onTick(Minecraft.getInstance());
        });
        MinecraftForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> {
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
