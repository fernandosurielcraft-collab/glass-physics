package com.velocidadevoo;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkConstants;

@Mod(VelocidadeVoo.ID)
public final class VelocidadeVoo {
    public static final String ID = "velocidadevoo";

    public VelocidadeVoo() {
        // mod só do cliente: o servidor não precisa ter
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (v, s) -> true));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> Cliente::iniciar);
    }
}
