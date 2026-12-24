package com.velocidadevoo;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

public final class Cliente {
    private static final float NORMAL = 0.05F; // velocidade de voo do jogo (100%)

    static final KeyMapping TECLA = new KeyMapping("key.velocidadevoo.menu", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.velocidadevoo");

    static final ForgeConfigSpec CONFIG;
    static final ForgeConfigSpec.IntValue PORCENTAGEM;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        PORCENTAGEM = b.defineInRange("porcentagem", 100, 0, 300);
        CONFIG = b.build();
    }

    private static boolean alterado = false;

    static void iniciar() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CONFIG);
        FMLJavaModLoadingContext.get().getModEventBus()
                .addListener((RegisterKeyMappingsEvent e) -> e.register(TECLA));
        MinecraftForge.EVENT_BUS.addListener(Cliente::tick);
    }

    private static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer jogador = mc.player;
        if (jogador == null) {
            alterado = false;
            return;
        }
        while (TECLA.consumeClick()) {
            if (mc.screen == null && jogador.isCreative()) mc.setScreen(new TelaVelocidade());
        }
        // reaplica sempre: o servidor redefine o valor ao trocar de modo ou dimensão
        if (jogador.isCreative()) {
            jogador.getAbilities().setFlyingSpeed(NORMAL * PORCENTAGEM.get() / 100.0F);
            alterado = true;
        } else if (alterado) {
            // o modo espectador tem o próprio controle (roda do mouse)
            jogador.getAbilities().setFlyingSpeed(NORMAL);
            alterado = false;
        }
    }
}
