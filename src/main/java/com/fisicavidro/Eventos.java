package com.fisicavidro;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.AxeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

public final class Eventos {
    /** Estado de cada dimensão. */
    private static final class Mundo {
        final Set<BlockPos> sujos = new LinkedHashSet<>();
        final Map<BlockPos, Long> quebrando = new LinkedHashMap<>();
        final Map<BlockPos, int[]> tensao = new HashMap<>(); // {nível, último tick}
        final List<Caco> caindo = new ArrayList<>();
        final Map<BlockPos, Long> estilhacos = new LinkedHashMap<>();
    }

    private record Caco(FallingBlockEntity entidade, BlockState estado) {}

    private final Map<ServerLevel, Mundo> mundos = new HashMap<>();

    private Mundo mundo(ServerLevel level) {
        return mundos.computeIfAbsent(level, l -> new Mundo());
    }

    @SubscribeEvent
    public void descarregar(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel level) mundos.remove(level);
    }

    /** Qualquer mudança de bloco perto de vidro agenda um recálculo. */
    @SubscribeEvent
    public void vizinhoMudou(BlockEvent.NeighborNotifyEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !Config.ATIVO.get()) return;
        BlockPos p = e.getPos();
        marcar(level, p);
        for (BlockPos v : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) marcar(level, v);
        // uma parede removida pode mudar o peso de uma coluna logo abaixo
        BlockPos.MutableBlockPos abaixo = p.below().mutable();
        for (int i = 0; i < 16 && level.isLoaded(abaixo); i++, abaixo.move(Direction.DOWN)) {
            if (level.getBlockState(abaixo).isAir()) break;
            marcar(level, abaixo);
        }
    }

    private void marcar(ServerLevel level, BlockPos p) {
        if (level.isLoaded(p) && Vidro.ehVidro(level.getBlockState(p))) mundo(level).sujos.add(p.immutable());
    }

    @SubscribeEvent
    public void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level)) return;
        Mundo m = mundos.get(level);
        if (m == null) return;
        long agora = level.getGameTime();
        estilhacar(level, m, agora);
        calcular(level, m, agora);
        quebrarAgendados(level, m, agora);
        acompanharQuedas(level, m);
        m.tensao.entrySet().removeIf(t -> {
            if (agora - t.getValue()[1] <= 20) return false;
            level.destroyBlockProgress(idRachadura(t.getKey()), t.getKey(), -1);
            return true;
        });
    }

    private void calcular(ServerLevel level, Mundo m, long agora) {
        if (m.sujos.isEmpty()) return;
        Set<BlockPos> vistos = new HashSet<>();
        Iterator<BlockPos> it = m.sujos.iterator();
        int estruturas = 0;
        while (it.hasNext() && estruturas < 8) { // o resto fica para o próximo tick
            BlockPos p = it.next();
            it.remove();
            if (vistos.contains(p) || !level.isLoaded(p) || !Vidro.ehVidro(level.getBlockState(p))) continue;
            estruturas++;
            Estrutura.Resultado r = Estrutura.resolver(Vidro.estrutura(level, p, vistos));
            for (Estrutura.Pos s : r.semApoio()) agendar(level, m, Vidro.blockPos(s), agora + 6 + level.random.nextInt(8));
            for (Estrutura.Pos s : r.esmagado()) agendar(level, m, Vidro.blockPos(s), agora + 20 + level.random.nextInt(20));
        }
    }

    private void agendar(ServerLevel level, Mundo m, BlockPos p, long quando) {
        if (m.quebrando.putIfAbsent(p, quando) == null) {
            level.destroyBlockProgress(idRachadura(p), p, 5);
            level.playSound(null, p, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }

    private void quebrarAgendados(ServerLevel level, Mundo m, long agora) {
        List<BlockPos> vencidos = new ArrayList<>();
        m.quebrando.forEach((p, t) -> { if (t <= agora) vencidos.add(p); });
        Set<BlockPos> vistos = new HashSet<>();
        Map<Estrutura.Pos, Boolean> falha = new HashMap<>();
        for (BlockPos p : vencidos) {
            m.quebrando.remove(p);
            level.destroyBlockProgress(idRachadura(p), p, -1);
            if (!level.isLoaded(p) || !Vidro.ehVidro(level.getBlockState(p))) continue;
            // confere de novo: o jogador pode ter escorado a tempo
            Estrutura.Pos chave = Vidro.pos(p);
            if (!falha.containsKey(chave)) {
                var celulas = Vidro.estrutura(level, p, vistos);
                var r = Estrutura.resolver(celulas);
                for (var c : celulas.keySet()) falha.put(c, r.semApoio().contains(c) || r.esmagado().contains(c));
            }
            if (!falha.get(chave)) continue;
            BlockState estado = level.getBlockState(p);
            BlockState abaixo = level.getBlockState(p.below());
            if (abaixo.isAir() || !abaixo.getFluidState().isEmpty()) derrubar(level, m, p, estado);
            else quebrar(level, p);
        }
    }

    private void derrubar(ServerLevel level, Mundo m, BlockPos p, BlockState estado) {
        soltarFlechas(level, p);
        FallingBlockEntity f = FallingBlockEntity.fall(level, p, estado);
        f.disableDrop(); // vidro que cai nunca volta a ser bloco: estilhaça
        m.caindo.add(new Caco(f, estado));
    }

    private void acompanharQuedas(ServerLevel level, Mundo m) {
        m.caindo.removeIf(c -> {
            FallingBlockEntity f = c.entidade();
            if (!f.isRemoved() && !f.onGround()) return false;
            BlockPos p = f.blockPosition();
            level.levelEvent(2001, p, Block.getId(c.estado())); // som e partículas de quebra
            float queda = (float) Math.max(0, f.getStartPos().getY() - p.getY());
            if (queda > 1) {
                for (LivingEntity alvo : level.getEntitiesOfClass(LivingEntity.class, new AABB(p).inflate(0.25))) {
                    alvo.hurt(level.damageSources().fallingBlock(f), Math.min(queda, 8.0F));
                }
            }
            f.discard();
            return true;
        });
    }

    private static int idRachadura(BlockPos p) {
        return -1 - (p.hashCode() & 0x3FFFFFFF); // negativo para não colidir com entidades
    }

    /** Cair de alto em cima do vidro estoura o vidro. */
    @SubscribeEvent
    public void queda(LivingFallEvent e) {
        LivingEntity ent = e.getEntity();
        if (!(ent.level() instanceof ServerLevel level) || !Config.ATIVO.get()) return;
        if (e.getDistance() < Config.QUEDA_QUEBRA.get()) return;
        BlockPos p = BlockPos.containing(ent.getX(), ent.getY() - 0.2, ent.getZ());
        if (Vidro.ehVidro(level.getBlockState(p))) {
            impacto(level, p, e.getDistance() * 0.6 + ent.getBbWidth());
            quebrar(level, p);
            e.setDamageMultiplier(e.getDamageMultiplier() * 0.5F); // o vidro amorteceu um pouco
        }
    }

    /** Ficar em cima de vidro no limite do vão vai rachando até quebrar. */
    @SubscribeEvent
    public void peso(LivingEvent.LivingTickEvent e) {
        LivingEntity ent = e.getEntity();
        if (!(ent.level() instanceof ServerLevel level) || ent.tickCount % 10 != 0) return;
        if (!Config.ATIVO.get() || !Config.PESO_DE_ENTIDADES.get()) return;
        if (!ent.onGround() || ent.isShiftKeyDown() || ent.getBbHeight() < 1.0F) return;
        if (ent instanceof Player pl && (pl.isCreative() || pl.isSpectator())) return;
        BlockPos p = BlockPos.containing(ent.getX(), ent.getY() - 0.2, ent.getZ());
        BlockState estado = level.getBlockState(p);
        if (!Vidro.ehVidro(estado)) return;

        var celulas = Vidro.estrutura(level, p, new HashSet<>());
        var r = Estrutura.resolver(celulas);
        Integer custo = r.custo().get(Vidro.pos(p));
        if (custo == null || custo < celulas.get(Vidro.pos(p)).vao()) return;

        Mundo m = mundo(level);
        int[] t = m.tensao.computeIfAbsent(p, k -> new int[2]);
        t[0] += ent.getBbWidth() > 1.0F ? 3 : 1; // golem e outros grandes pesam mais
        t[1] = (int) level.getGameTime();
        level.playSound(null, p, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.8F, 0.5F + t[0] * 0.15F);
        if (t[0] >= 5) {
            m.tensao.remove(p);
            level.destroyBlockProgress(idRachadura(p), p, -1);
            impacto(level, p, 2.0);
            quebrar(level, p);
        } else {
            level.destroyBlockProgress(idRachadura(p), p, t[0] * 2);
        }
    }

    @SubscribeEvent
    public void projetil(ProjectileImpactEvent e) {
        Level level = e.getProjectile().level(); // roda no servidor e no cliente
        if (!Config.ATIVO.get() || !Config.PROJETEIS.get()) return;
        if (!(e.getRayTraceResult() instanceof BlockHitResult hit)) return;
        BlockPos p = hit.getBlockPos();
        BlockState s = level.getBlockState(p);
        if (!Vidro.ehVidro(s)) return;
        Vec3 v = e.getProjectile().getDeltaMovement();
        if (v.lengthSqr() <= 0.8) return; // bola de neve fraca não quebra
        // o projétil bate primeiro; o vidro quebra no tick seguinte (e a flecha presa é solta)
        if (level instanceof ServerLevel servidor) {
            impacto(servidor, p, v.length() * 0.8);
            mundo(servidor).estilhacos.put(p.immutable(), servidor.getGameTime() + 2);
        }
    }

    /** Onda de choque: estoura vidro além do raio de destruição, com chance menor ao longe. */
    @SubscribeEvent
    public void explosao(ExplosionEvent.Detonate e) {
        Level l = e.getLevel();
        if (!(l instanceof ServerLevel level) || !Config.ATIVO.get() || !Config.EXPLOSOES.get()) return;
        Vec3 centro = e.getExplosion().getPosition();
        // o alcance vem do tamanho da cratera, limitado a 16 blocos
        double cratera = e.getAffectedBlocks().stream()
                .mapToDouble(p -> Math.sqrt(p.distToCenterSqr(centro))).max().orElse(3);
        int raio = Mth.clamp((int) Math.ceil(cratera * 2), 6, 16);
        BlockPos c = BlockPos.containing(centro);
        List<BlockPos> estourar = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-raio, -raio, -raio), c.offset(raio, raio, raio))) {
            if (!level.isLoaded(p) || !Vidro.ehVidro(level.getBlockState(p))) continue;
            double dist = Math.sqrt(p.distToCenterSqr(centro));
            if (dist <= raio && level.random.nextDouble() < 1.0 - dist / (raio + 1)) estourar.add(p.immutable());
        }
        estourar.forEach(p -> quebrar(level, p));
    }

    /** Golpe do jogador. Agachado ou com Toque Suave tira só um bloco. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void golpe(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !Config.ATIVO.get()) return;
        if (!Vidro.ehVidro(e.getState())) return;
        Player jogador = e.getPlayer();
        ItemStack item = jogador.getMainHandItem();
        if (jogador.isShiftKeyDown() || item.getEnchantmentLevel(Enchantments.SILK_TOUCH) > 0) return;

        double forca = 1.5; // mão vazia ou item leve
        if (item.getItem() instanceof PickaxeItem || item.getItem() instanceof AxeItem) forca = 3.5;
        else if (item.getItem() instanceof TieredItem) forca = 2.5;
        if (jogador.isSprinting()) forca += 1.5;
        if (jogador.fallDistance > 0) forca += 1.0; // golpe vindo de um pulo
        impacto(level, e.getPos(), forca);
    }

    /**
     * Espalha rachaduras pelo vidro ligado ao ponto atingido. Perto do ponto tudo quebra,
     * longe a chance diminui (borda irregular). A moldura não deixa passar.
     */
    private void impacto(ServerLevel level, BlockPos origem, double forca) {
        if (!Config.ESTILHACAR.get()) return;
        BlockState atingido = level.getBlockState(origem);
        if (!Vidro.ehVidro(atingido)) return;
        double alcance = Math.min(12.0, forca * Vidro.fragilidade(atingido) * Config.FORCA_IMPACTO.get());
        if (alcance < 1) return;

        Mundo m = mundo(level);
        long agora = level.getGameTime();
        ArrayDeque<BlockPos> fila = new ArrayDeque<>();
        Set<BlockPos> vistos = new HashSet<>();
        fila.add(origem.immutable());
        vistos.add(origem.immutable());
        while (!fila.isEmpty()) {
            BlockPos atual = fila.poll();
            for (BlockPos vizinho : BlockPos.betweenClosed(atual.offset(-1, -1, -1), atual.offset(1, 1, 1))) {
                // faces e quinas (diagonais), sem os 8 vértices do cubo
                if (vizinho.distManhattan(atual) > 2) continue;
                BlockPos v = vizinho.immutable();
                if (!vistos.add(v) || !level.isLoaded(v) || !Vidro.ehVidro(level.getBlockState(v))) continue;
                double dist = Math.sqrt(v.distSqr(origem));
                // miolo sempre quebra (em cima, embaixo e dos lados); em volta, só alguns cacos
                double chance = (1.0 - dist / alcance) * 0.6;
                if (dist <= Math.max(1.5, alcance * 0.3) || (dist <= alcance && level.random.nextDouble() < chance)) {
                    // a rachadura corre para fora, um instante depois a cada bloco
                    m.estilhacos.putIfAbsent(v, agora + 1 + (long) dist);
                    fila.add(v); // só continua a partir do que quebrou
                } else {
                    level.destroyBlockProgress(idRachadura(v), v, 4); // trincou mas ficou
                    m.tensao.put(v, new int[] {1, (int) agora + 80});
                }
            }
        }
    }

    private void estilhacar(ServerLevel level, Mundo m, long agora) {
        if (m.estilhacos.isEmpty()) return;
        List<BlockPos> vencidos = new ArrayList<>();
        m.estilhacos.forEach((p, t) -> { if (t <= agora) vencidos.add(p); });
        for (BlockPos p : vencidos) {
            m.estilhacos.remove(p);
            level.destroyBlockProgress(idRachadura(p), p, -1);
            if (level.isLoaded(p) && Vidro.ehVidro(level.getBlockState(p))) quebrar(level, p);
        }
    }

    private static void quebrar(ServerLevel level, BlockPos p) {
        soltarFlechas(level, p);
        level.destroyBlock(p, false);
    }

    /** Flecha parada no vidro que vai sumir fica bugada no ar: troca por um item que cai. */
    private static void soltarFlechas(ServerLevel level, BlockPos p) {
        for (AbstractArrow flecha : level.getEntitiesOfClass(AbstractArrow.class, new AABB(p).inflate(0.3))) {
            if (flecha instanceof ThrownTrident
                    || !flecha.saveWithoutId(new CompoundTag()).getBoolean("inGround")) continue;
            if (flecha.pickup == AbstractArrow.Pickup.ALLOWED) {
                level.addFreshEntity(new ItemEntity(level, flecha.getX(), flecha.getY(), flecha.getZ(),
                        new ItemStack(Items.ARROW)));
            }
            flecha.discard();
        }
    }
}
