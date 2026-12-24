package com.fisicavidro;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ATIVO, PROJETEIS, EXPLOSOES, PESO_DE_ENTIDADES, ESTILHACAR;
    public static final ForgeConfigSpec.DoubleValue FORCA_IMPACTO;
    public static final ForgeConfigSpec.IntValue VAO_BLOCO, VAO_PAINEL, VAO_REFORCADO,
            CARGA_BLOCO, CARGA_PAINEL, CARGA_REFORCADO, QUEDA_QUEBRA, MAX_ESTRUTURA;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ATIVO = b.comment("Liga/desliga toda a fisica").define("ativo", true);
        VAO_BLOCO = b.comment("Distancia maxima ate um apoio").defineInRange("vaoBloco", 4, 1, 32);
        VAO_PAINEL = b.defineInRange("vaoPainel", 3, 1, 32);
        VAO_REFORCADO = b.defineInRange("vaoReforcado", 6, 1, 32);
        CARGA_BLOCO = b.comment("Peso maximo suportado (1 = um vidro)").defineInRange("cargaBloco", 16, 1, 256);
        CARGA_PAINEL = b.defineInRange("cargaPainel", 8, 1, 256);
        CARGA_REFORCADO = b.defineInRange("cargaReforcado", 32, 1, 256);
        QUEDA_QUEBRA = b.comment("Altura de queda que quebra o vidro").defineInRange("quedaQueQuebra", 4, 2, 64);
        PROJETEIS = b.define("projeteisQuebram", true);
        EXPLOSOES = b.comment("Onda de choque estoura janelas").define("ondaDeChoque", true);
        PESO_DE_ENTIDADES = b.comment("Vidro no limite racha quando alguem fica em cima").define("pesoDeEntidades", true);
        MAX_ESTRUTURA = b.comment("Maximo de vidros calculados de uma vez").defineInRange("maxEstrutura", 4096, 64, 32768);
        ESTILHACAR = b.comment("O impacto se espalha pelo vidro conectado").define("estilhacar", true);
        FORCA_IMPACTO = b.comment("Multiplica o alcance das rachaduras").defineInRange("forcaDoImpacto", 1.0, 0.1, 3.0);
        SPEC = b.build();
    }
}
