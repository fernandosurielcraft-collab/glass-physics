package com.fisicavidro;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(FisicaVidro.ID)
public final class FisicaVidro {
    public static final String ID = "fisicavidro";

    public FisicaVidro() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        MinecraftForge.EVENT_BUS.register(new Eventos());
    }
}
