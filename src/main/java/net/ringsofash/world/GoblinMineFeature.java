package net.ringsofash.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.ringsofash.entity.FoeEntity;
import net.ringsofash.entity.ModEntities;

/**
 * La ville des gobelins : un gouffre, pas une salle.
 *
 * Le jeu ne laisse une feature ecrire que dans les trois chunks autour
 * d'elle, soit quarante-huit blocs de cote. En largeur on est donc bloque ;
 * en hauteur, non. Le gouffre fait donc cinquante blocs de fond, avec deux
 * piliers de roche qui le traversent de part en part, quatre galeries de
 * planches accrochees aux parois, des passerelles qui sautent d'une galerie
 * a un pilier, des cabanes perchees et des lanternes a tous les etages.
 *
 * Le puits d'entree descend de la surface jusqu'a la galerie du haut, et il
 * s'arrete au sol a son propre aplomb : se fier a la hauteur du centre le
 * faisait depasser de la montagne comme une cheminee.
 */
public class GoblinMineFeature extends Feature<NoneFeatureConfiguration> {
    public static final java.util.List<String> PLACED =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    public static final java.util.List<BlockPos> POSES =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    private static final int RAYON = 19;      // le gouffre tient dans les chunks qu'on a le droit d'ecrire
    private static final int FOND = 52;       // sa profondeur
    private static final int[] ETAGES = {9, 20, 31, 42};
    private static final int[][] PILIERS = {{-8, -5}, {9, 6}};
    private static final int PILIER_R = 5;

    public GoblinMineFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static int hash(int x, int z, int s) {
        int h = x * 374761393 + z * 668265263 + s * 144665;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static boolean mineBiome(int b) { return b == 4 || b == 5 || b == 9; }

    // ------------------------------------------------------------- outils
    private int x0, z0;
    private WorldGenLevel l;
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

    private void put(int x, int y, int z, BlockState s) {
        if (x < x0 - 16 || x > x0 + 31 || z < z0 - 16 || z > z0 + 31) return;
        if (y < l.getMinBuildHeight() + 1 || y > l.getMaxBuildHeight() - 1) return;
        l.setBlock(p.set(x, y, z), s, 2);
    }

    private boolean dansPilier(int dx, int dz) {
        for (int[] q : PILIERS) {
            int ex = dx - q[0], ez = dz - q[1];
            if (ex * ex + ez * ez <= PILIER_R * PILIER_R) return true;
        }
        return false;
    }

    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
    private static final BlockState PLANCHE = Blocks.OAK_PLANKS.defaultBlockState();
    private static final BlockState POUTRE = Blocks.OAK_LOG.defaultBlockState();
    private static final BlockState BARRIERE = Blocks.OAK_FENCE.defaultBlockState();
    private static final BlockState DALLE = Blocks.OAK_SLAB.defaultBlockState();
    private static final BlockState CHAINE = Blocks.CHAIN.defaultBlockState();
    private static final BlockState ECHAFAUD = Blocks.SCAFFOLDING.defaultBlockState();
    private static final BlockState LANTERNE_HAUTE =
            Blocks.LANTERN.defaultBlockState().setValue(
                    net.minecraft.world.level.block.LanternBlock.HANGING, true);

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        l = ctx.level();
        x0 = ctx.origin().getX() & ~15;
        z0 = ctx.origin().getZ() & ~15;
        if (((hash(x0 >> 4, z0 >> 4, 5501) >>> 8) & 0xFFF) >= 14) return false;   // une sur trois cents
        int cx = x0 + 8, cz = z0 + 8;
        int biome = Zones.biomeFor(MapData.biome(cx, cz), cx, cz);
        if (!mineBiome(biome)) return false;
        for (int[] pl : MapData.places().values())
            if (Math.abs(pl[0] - cx) < 260 && Math.abs(pl[1] - cz) < 260) return false;
        BlockPos b = creuser(cx, cz, ctx.random());
        if (b == null) return false;
        if (l.getLevel() != null) GoblinMines.de(l.getLevel()).ajouter(b);
        if (POSES.size() < 40) POSES.add(b);
        if (PLACED.size() < 40) PLACED.add("mine " + b.getX() + "," + b.getY() + "," + b.getZ()
                + " biome " + biome);
        return true;
    }

    /**
     * On prend le point le plus bas du sol au-dessus du gouffre, pas celui du
     * centre : sur une pente, se fier au centre faisait sortir les galeries du
     * flanc de la montagne.
     */
    private int solLePlusBas(int cx, int cz) {
        int bas = Integer.MAX_VALUE;
        for (int dx = -RAYON; dx <= RAYON; dx += 4)
            for (int dz = -RAYON; dz <= RAYON; dz += 4) {
                if (dx * dx + dz * dz > RAYON * RAYON) continue;
                bas = Math.min(bas, l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx + dx, cz + dz));
            }
        return bas;
    }

    private BlockPos creuser(int cx, int cz, RandomSource r) { return creuser(cx, cz, r, false); }

    /** force : l'autotest creuse meme la ou le terrain est trop bas pour la regle */
    private BlockPos creuser(int cx, int cz, RandomSource r, boolean force) {
        int solBas = solLePlusBas(cx, cz);
        if (!force && solBas <= MapData.SEA + 26) return null;
        int fond = solBas - FOND - 8;                      // huit blocs de roche au-dessus du plafond
        if (fond < l.getMinBuildHeight() + 10) {
            if (!force) return null;
            fond = l.getMinBuildHeight() + 10;
        }

        gouffre(cx, fond, cz, r);
        piliers(cx, fond, cz, r);
        for (int i = 0; i < ETAGES.length; i++) galerie(cx, fond + ETAGES[i], cz, i);
        passerelles(cx, fond, cz);
        cabanes(cx, fond, cz, r);
        echelles(cx, fond, cz);
        lanternes(cx, fond, cz, r);
        puits(cx, fond + ETAGES[ETAGES.length - 1], cz);
        gobelins(cx, fond, cz, r);
        return new BlockPos(cx, fond + 1, cz);
    }

    /** le vide : resserre en bas, ouvert au milieu et en haut, parois ondulees */
    private void gouffre(int cx, int fond, int cz, RandomSource r) {
        for (int dy = 0; dy <= FOND; dy++) {
            double t = (double) dy / FOND;
            double k = 0.58 + 0.42 * Math.sin(Math.PI * Math.min(1.0, t * 1.15));
            for (int dx = -RAYON - 1; dx <= RAYON + 1; dx++) {
                for (int dz = -RAYON - 1; dz <= RAYON + 1; dz++) {
                    double a = Math.atan2(dz, dx);
                    double rr = (RAYON - 1) * k + 1.8 * Math.sin(a * 3.1 + dy * 0.09)
                            + 1.1 * Math.sin(a * 6.7 - dy * 0.05);
                    if (dx * dx + dz * dz > rr * rr) continue;
                    if (dansPilier(dx, dz)) continue;
                    put(cx + dx, fond + dy, cz + dz, AIR);
                }
            }
        }
        for (int dx = -RAYON; dx <= RAYON; dx++)
            for (int dz = -RAYON; dz <= RAYON; dz++) {
                if (dx * dx + dz * dz > RAYON * RAYON) continue;
                put(cx + dx, fond - 1, cz + dz,
                        r.nextInt(6) == 0 ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.STONE.defaultBlockState());
            }
    }

    /** les piliers : on les pique de roche brute pour qu'ils ne soient pas lisses */
    private void piliers(int cx, int fond, int cz, RandomSource r) {
        for (int[] q : PILIERS)
            for (int dy = 0; dy <= FOND; dy++)
                for (int dx = -PILIER_R - 1; dx <= PILIER_R + 1; dx++)
                    for (int dz = -PILIER_R - 1; dz <= PILIER_R + 1; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d < PILIER_R - 1 || d > PILIER_R + 0.6) continue;
                        if (r.nextInt(7) != 0) continue;
                        put(cx + q[0] + dx, fond + dy, cz + q[1] + dz,
                                Blocks.COBBLESTONE.defaultBlockState());
                    }
    }

    /** une galerie de planches collee a la paroi, avec garde-corps et jambes de force */
    private void galerie(int cx, int y, int cz, int etage) {
        double depart = etage * 1.6;
        for (double a = depart; a < depart + Math.PI * 1.35; a += 0.045) {
            for (int d = 0; d <= 3; d++) {
                int px = cx + (int) Math.round(Math.cos(a) * (RAYON - 3 - d));
                int pz = cz + (int) Math.round(Math.sin(a) * (RAYON - 3 - d));
                put(px, y, pz, PLANCHE);
                if (d == 0) put(px, y + 1, pz, BARRIERE);
                if (d == 3) for (int k = 1; k <= 3; k++) put(px, y - k, pz, POUTRE);
            }
        }
    }

    /** les passerelles : d'une galerie a un pilier, au-dessus du vide */
    private void passerelles(int cx, int fond, int cz) {
        for (int i = 0; i < ETAGES.length; i++) {
            int y = fond + ETAGES[i];
            int[] q = PILIERS[i % 2];
            double a = Math.atan2(q[1], q[0]);
            int arr = (int) Math.round(Math.sqrt(q[0] * q[0] + q[1] * q[1]));
            boolean selonX = Math.abs(Math.cos(a)) > 0.5;
            for (int d = arr; d <= RAYON - 5; d++) {
                int px = cx + (int) Math.round(Math.cos(a) * d);
                int pz = cz + (int) Math.round(Math.sin(a) * d);
                for (int w = -1; w <= 1; w++) {
                    int wx = px + (selonX ? 0 : w);
                    int wz = pz + (selonX ? w : 0);
                    put(wx, y, wz, PLANCHE);
                    if (w != 0) put(wx, y + 1, wz, BARRIERE);
                }
            }
        }
    }

    /** les cabanes, perchees sur les piliers et posees au fond contre la paroi */
    private void cabanes(int cx, int fond, int cz, RandomSource r) {
        for (int i = 0; i < ETAGES.length; i++) {
            int[] q = PILIERS[i % 2];
            cabane(cx + q[0], fond + ETAGES[i] + 1, cz + q[1], r);
        }
        for (int i = 0; i < 2; i++) {
            double a = i * 2.9 + 1.1;
            cabane(cx + (int) (Math.cos(a) * (RAYON - 9)), fond,
                    cz + (int) (Math.sin(a) * (RAYON - 9)), r);
        }
    }

    private void cabane(int px, int y, int pz, RandomSource r) {
        int lx = 3, lz = 3;
        for (int dx = -lx; dx <= lx; dx++)
            for (int dz = -lz; dz <= lz; dz++)
                for (int dy = 0; dy < 3; dy++) {
                    boolean mur = Math.abs(dx) == lx || Math.abs(dz) == lz;
                    boolean coin = Math.abs(dx) == lx && Math.abs(dz) == lz;
                    put(px + dx, y + dy, pz + dz, coin ? POUTRE : mur ? PLANCHE : AIR);
                }
        for (int dx = -lx - 1; dx <= lx + 1; dx++)
            for (int dz = -lz - 1; dz <= lz + 1; dz++) put(px + dx, y + 3, pz + dz, DALLE);
        put(px, y, pz + lz, AIR);
        put(px, y + 1, pz + lz, AIR);
        put(px, y - 1, pz + lz + 1, PLANCHE);
        put(px - lx + 1, y, pz - lz + 1,
                r.nextBoolean() ? Blocks.CHEST.defaultBlockState() : Blocks.BARREL.defaultBlockState());
        put(px + lx - 1, y, pz - lz + 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        put(px, y + 2, pz - lz, Blocks.LANTERN.defaultBlockState());
    }

    /** les echelles, qui relient un etage au suivant le long de la paroi */
    private void echelles(int cx, int fond, int cz) {
        int[] niv = {0, ETAGES[0], ETAGES[1], ETAGES[2], ETAGES[3]};
        for (int i = 0; i < niv.length - 1; i++) {
            double a = i * 1.9 + 0.5;
            int px = cx + (int) Math.round(Math.cos(a) * (RAYON - 4));
            int pz = cz + (int) Math.round(Math.sin(a) * (RAYON - 4));
            Direction face = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a))
                    ? (Math.cos(a) > 0 ? Direction.WEST : Direction.EAST)
                    : (Math.sin(a) > 0 ? Direction.NORTH : Direction.SOUTH);
            for (int y = fond + niv[i]; y <= fond + niv[i + 1]; y++) {
                put(px - face.getStepX(), y, pz - face.getStepZ(), PLANCHE);
                put(px, y, pz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, face));
                put(px + face.getStepZ(), y, pz + face.getStepX(), ECHAFAUD);
            }
        }
    }

    /** des lanternes pendues au plafond et posees sur les rambardes */
    private void lanternes(int cx, int fond, int cz, RandomSource r) {
        for (int k = 0; k < 26; k++) {
            int dx = r.nextInt(RAYON * 2) - RAYON, dz = r.nextInt(RAYON * 2) - RAYON;
            if (dx * dx + dz * dz > (RAYON - 5) * (RAYON - 5)) continue;
            if (dansPilier(dx, dz)) continue;
            int y = fond + FOND - 1 - r.nextInt(6);
            put(cx + dx, y, cz + dz, CHAINE);
            put(cx + dx, y - 1, cz + dz, CHAINE);
            put(cx + dx, y - 2, cz + dz, LANTERNE_HAUTE);
        }
        for (int i = 0; i < ETAGES.length; i++) {
            double depart = i * 1.6;
            for (double a = depart; a < depart + Math.PI * 1.35; a += 0.38) {
                int px = cx + (int) Math.round(Math.cos(a) * (RAYON - 3));
                int pz = cz + (int) Math.round(Math.sin(a) * (RAYON - 3));
                put(px, fond + ETAGES[i] + 2, pz, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    /** le puits d'entree, qui s'arrete au sol a son propre aplomb */
    private void puits(int cx, int yHaut, int cz) {
        int px = cx + RAYON - 6, pz = cz;
        int sol = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, px, pz) - 1;
        if (sol <= yHaut + 4) return;
        for (int y = yHaut; y <= sol; y++) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) put(px + dx, y, pz + dz, AIR);
            put(px - 2, y, pz, PLANCHE);
            if ((y - yHaut) % 6 == 0) {
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        if (dx != 0 || dz != 0) put(px + dx, y, pz + dz, POUTRE);
                put(px, y, pz, AIR);
            }
            put(px - 1, y, pz, Blocks.LADDER.defaultBlockState()
                    .setValue(LadderBlock.FACING, Direction.EAST));
        }
        for (int dx = -2; dx <= 2; dx++)                    // la margelle, au ras du sol
            for (int dz = -2; dz <= 2; dz++)
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) put(px + dx, sol, pz + dz, DALLE);
    }

    /** la garnison, repartie sur tous les etages */
    private void gobelins(int cx, int fond, int cz, RandomSource r) {
        int n = 14 + r.nextInt(8);
        for (int i = 0; i < n; i++) {
            var type = i == 0 ? ModEntities.GOBLIN_KING.get() : ModEntities.GOBLIN.get();
            FoeEntity g = type.create(l.getLevel());
            if (g == null) continue;
            int y = i % 5 == 0 ? fond + 1 : fond + ETAGES[r.nextInt(ETAGES.length)] + 1;
            double a = r.nextDouble() * Math.PI * 2, d = (RAYON - 6) * r.nextDouble();
            double ax = cx + Math.cos(a) * d, az = cz + Math.sin(a) * d;
            g.moveTo(ax + 0.5, y, az + 0.5, r.nextFloat() * 360F, 0F);
            BlockPos at = BlockPos.containing(ax, y, az);
            g.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
            g.setPersistenceRequired();
            l.addFreshEntityWithPassengers(g);
        }
    }

    /**
     * Creuse une mine a un endroit donne, hors tirage au sort : l'autotest ne
     * peut pas compter sur en trouver une pres du spawn.
     */
    public static BlockPos creuserPourTest(net.minecraft.server.level.ServerLevel sl, int cx, int cz) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) sl.getChunk((cx >> 4) + dx, (cz >> 4) + dz);
        GoblinMineFeature f = new GoblinMineFeature();
        f.l = sl;
        f.x0 = cx & ~15;
        f.z0 = cz & ~15;
        BlockPos b = f.creuser(cx, cz, RandomSource.create(cx * 31L + cz), true);
        if (b == null) return new BlockPos(cx, sl.getSeaLevel(), cz);
        GoblinMines.de(sl).ajouter(b);
        if (POSES.size() < 40) POSES.add(b);
        return b;
    }
}
