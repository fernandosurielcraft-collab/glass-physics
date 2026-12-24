package com.fisicavidro;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Lê o mundo e monta a estrutura de vidro conectada para o cálculo. */
public final class Vidro {
    private static final TagKey<Block> VIDRO = tag("vidro");
    private static final TagKey<Block> PAINEIS = tag("paineis");
    private static final TagKey<Block> REFORCADO = tag("reforcado");
    private static final TagKey<Block> APOIOS = tag("apoios");

    private static TagKey<Block> tag(String nome) {
        return TagKey.create(Registries.BLOCK, new ResourceLocation(FisicaVidro.ID, nome));
    }

    public static boolean ehVidro(BlockState s) {
        return s.is(VIDRO) || s.is(PAINEIS) || s.is(REFORCADO);
    }

    /** Painel fino trinca mais longe; vidro reforçado segura o impacto. */
    static double fragilidade(BlockState s) {
        if (s.is(REFORCADO)) return 0.5;
        return s.is(PAINEIS) ? 1.4 : 1.0;
    }

    private static final int[][] DIAGONAIS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    static Estrutura.Pos pos(BlockPos p) { return new Estrutura.Pos(p.getX(), p.getY(), p.getZ()); }

    static BlockPos blockPos(Estrutura.Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }

    /** Busca todo o vidro ligado a "inicio". Os visitados entram em "vistos". */
    public static Map<Estrutura.Pos, Estrutura.Celula> estrutura(ServerLevel level, BlockPos inicio, Set<BlockPos> vistos) {
        Map<Estrutura.Pos, Estrutura.Celula> celulas = new HashMap<>();
        ArrayDeque<BlockPos> fila = new ArrayDeque<>();
        Set<BlockPos> naFila = new HashSet<>();
        fila.add(inicio.immutable());
        naFila.add(inicio.immutable());
        int max = Config.MAX_ESTRUTURA.get();

        while (!fila.isEmpty()) {
            BlockPos p = fila.poll();
            BlockState estado = level.getBlockState(p);
            vistos.add(p);
            int apoio = Estrutura.SEM_APOIO;
            boolean lateral = false;
            int faces = 0; // lados presos direto na moldura

            for (Direction d : Direction.values()) {
                BlockPos v = p.relative(d);
                int custo = d == Direction.DOWN ? 0 : d == Direction.UP ? 2 : 1;
                // chunk não carregado ou estrutura grande demais: considera apoiado
                if (!level.isOutsideBuildHeight(v) && !level.isLoaded(v)) {
                    apoio = Math.min(apoio, custo);
                    faces |= 1 << indice(d);
                    continue;
                }
                BlockState vs = level.getBlockState(v);
                if (ehVidro(vs)) {
                    if (naFila.contains(v)) continue;
                    if (naFila.size() < max) {
                        naFila.add(v);
                        fila.add(v);
                    } else {
                        apoio = Math.min(apoio, custo);
                        faces |= 1 << indice(d);
                    }
                } else if (apoia(level, v, vs, d.getOpposite())) {
                    apoio = Math.min(apoio, custo);
                    faces |= 1 << indice(d);
                    if (d.getAxis().isHorizontal()) lateral = true;
                }
            }

            for (int[] c : DIAGONAIS) {
                BlockPos v = p.offset(c[0], 0, c[1]);
                if (level.isLoaded(v) && !naFila.contains(v) && naFila.size() < max && ehVidro(level.getBlockState(v))) {
                    naFila.add(v);
                    fila.add(v);
                }
            }

            int vao, carga;
            if (estado.is(REFORCADO)) {
                vao = Config.VAO_REFORCADO.get();
                carga = Config.CARGA_REFORCADO.get();
            } else if (estado.is(PAINEIS)) {
                vao = Config.VAO_PAINEL.get();
                carga = Config.CARGA_PAINEL.get();
            } else {
                vao = Config.VAO_BLOCO.get();
                carga = Config.CARGA_BLOCO.get();
            }
            celulas.put(pos(p), new Estrutura.Celula(vao, carga, apoio, lateral, pesoEmCima(level, p), estado.is(PAINEIS), faces));
        }
        return celulas;
    }

    /** Mesma ordem de direções usada em Estrutura. */
    private static int indice(Direction d) {
        return switch (d) {
            case UP -> 0;
            case DOWN -> 1;
            case EAST -> 2;
            case WEST -> 3;
            case SOUTH -> 4;
            case NORTH -> 5;
        };
    }

    private static boolean apoia(ServerLevel level, BlockPos p, BlockState s, Direction face) {
        return !s.isAir() && (s.is(APOIOS) || s.isFaceSturdy(level, p, face));
    }

    /** Blocos soltos (pilar sem ligação lateral) pesam; uma parede sobre a janela não. */
    private static int pesoEmCima(ServerLevel level, BlockPos vidro) {
        int peso = 0;
        BlockPos.MutableBlockPos p = vidro.above().mutable();
        while (peso <= 256 && !level.isOutsideBuildHeight(p)) {
            BlockState s = level.getBlockState(p);
            if (ehVidro(s) || !s.isFaceSturdy(level, p, Direction.DOWN)) break;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos v = p.relative(d);
                BlockState vs = level.getBlockState(v);
                if (!ehVidro(vs) && vs.isFaceSturdy(level, v, d.getOpposite())) return peso;
            }
            peso += 3;
            p.move(Direction.UP);
        }
        return peso;
    }
}
