package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.ProtectList;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

// ===== 버전별 코드 (1.16.5 Forge): 이벤트 연결만 =====
public class NotAttackEntityClient {
    static void init(IEventBus modBus) {
        ProtectList.load(FMLPaths.CONFIGDIR.get());
        modBus.addListener((FMLClientSetupEvent e) ->
                e.enqueueWork(() -> ClientRegistry.registerKeyBinding(GuardLogic116.TOGGLE_KEY)));
        MinecraftForge.EVENT_BUS.addListener((InputEvent.MouseInputEvent e) ->
                GuardLogic116.onMouseButton(Minecraft.getInstance(), e.getButton(), e.getAction()));
        MinecraftForge.EVENT_BUS.addListener((InputEvent.ClickInputEvent e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (e.isAttack() && GuardLogic116.blockAttack(mc, GuardLogic116.target(mc))) {
                e.setCanceled(true);
                e.setSwingHand(false);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) GuardLogic116.onTick(Minecraft.getInstance());
        });
        // 싱글·내가 연 LAN의 내장 서버: 내가 주체인 피해(휩쓸기·화살·스킬 등)를 무효
        MinecraftForge.EVENT_BUS.addListener((LivingAttackEvent e) -> {
            if (GuardLogic116.shouldCancelDamage(e.getSource().getEntity(), e.getEntity())) e.setCanceled(true);
        });
    }
}
