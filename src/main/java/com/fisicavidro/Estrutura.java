package com.fisicavidro;

import java.util.*;

/** Cálculo estrutural, sem nada do Minecraft, para poder ser testado sozinho. */
public final class Estrutura {
    public static final int SEM_APOIO = Integer.MAX_VALUE;

    public record Pos(int x, int y, int z) {
        public Pos somar(int dx, int dy, int dz) { return new Pos(x + dx, y + dy, z + dz); }
    }

    /**
     * vao: distância máxima até um apoio. carga: peso máximo suportado.
     * apoio: custo do apoio direto (0 embaixo, 1 do lado, 2 em cima, SEM_APOIO se nenhum).
     * pesoExtra: blocos soltos apoiados em cima deste vidro.
     */
    public record Celula(int vao, int carga, int apoio, boolean apoioLateral, int pesoExtra, boolean painel) {}

    /** custo: quanto maior, mais perto do limite. esmagado: peso demais em cima. */
    public record Resultado(Map<Pos, Integer> custo, Set<Pos> semApoio, Set<Pos> esmagado) {}

    private record No(Pos pos, int custo) {}

    private static final int[][] DIRECOES = {
        {0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}
    };

    public static Resultado resolver(Map<Pos, Celula> celulas) {
        Map<Pos, Integer> custo = new HashMap<>();
        PriorityQueue<No> fila = new PriorityQueue<>(Comparator.comparingInt(No::custo));
        celulas.forEach((p, c) -> {
            if (c.apoio() <= c.vao()) {
                custo.put(p, c.apoio());
                fila.add(new No(p, c.apoio()));
            }
        });

        while (!fila.isEmpty()) {
            No no = fila.poll();
            if (no.custo() > custo.get(no.pos())) continue;
            for (int[] d : DIRECOES) {
                Pos viz = no.pos().somar(d[0], d[1], d[2]);
                Celula c = celulas.get(viz);
                if (c == null) continue;
                // de lado (balanço): 1; pendurado: 2; empilhado: de graça só entre blocos,
                // porque uma lâmina fina de painel flamba e tomba
                boolean fino = c.painel() || celulas.get(no.pos()).painel();
                int novo = no.custo() + (d[1] == 1 ? (fino ? 1 : 0) : d[1] == -1 ? 2 : 1);
                if (novo <= c.vao() && novo < custo.getOrDefault(viz, SEM_APOIO)) {
                    custo.put(viz, novo);
                    fila.add(new No(viz, novo));
                }
            }
        }

        Set<Pos> semApoio = new HashSet<>();
        Set<Pos> esmagado = new HashSet<>();
        celulas.forEach((p, c) -> {
            if (!custo.containsKey(p)) {
                semApoio.add(p);
                return;
            }
            int peso = c.pesoExtra();
            Pos acima = p.somar(0, 1, 0);
            Celula a;
            // um vidro preso a uma parede descarrega o peso nela e interrompe a coluna
            while ((a = celulas.get(acima)) != null && !a.apoioLateral()) {
                peso += 1 + a.pesoExtra();
                acima = acima.somar(0, 1, 0);
            }
            if (peso > c.carga()) esmagado.add(p);
        });
        return new Resultado(custo, semApoio, esmagado);
    }
}
