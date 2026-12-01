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
 * La mine a gobelins : une grande salle creusee sous la montagne, bardee de
 * bois comme une mine abandonnee.
 *
 * Un puits descend depuis la surface, une passerelle traverse le vide d'un
 * bord a l'autre, des cabanes s'accrochent au sol et aux corniches, des
 * echafaudages montent le long des parois, et des echelles relient le tout.
 *
 * C'est le seul endroit ou un gobelin peut apparaitre : la salle s'inscrit
 * dans le registre GoblinMines, que la regle d'apparition consulte.
 */
public class GoblinMineFeature extends Feature<NoneFeatureConfiguration> {
    public static final java.util.List<String> PLACED =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    public static final java.util.List<BlockPos> POSES =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    private static final int RAYON = 19;      // la salle tient dans les trois chunks qu'on a le droit d'ecrire
    private static final int HAUT = 15;

    public GoblinMineFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static int hash(int x, int z, int s) {
        int h = x * 374761393 + z * 668265263 + s * 144665;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    /** les gobelins creusent sous la roche : montagnes et cimes */
    private static boolean mineBiome(int b) { return b == 4 || b == 5 || b == 9; }

    /**
     * Creuse une mine a un endroit donne, hors tirage au sort : l'autotest ne
     * peut pas compter sur en trouver une pres du spawn.
     */
    public static BlockPos creuserPourTest(net.minecraft.server.level.ServerLevel sl, int cx, int cz) {
        sl.getChunk(cx >> 4, cz >> 4);
        GoblinMineFeature f = new GoblinMineFeature();
        f.l = sl;
        f.x0 = cx & ~15;
        f.z0 = cz & ~15;
        int sol = sl.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz) - 1;
        int bas = Math.max(sl.getMinBuildHeight() + 14, sol - 34);
        RandomSource r = RandomSource.create(cx * 31L + cz);
        f.salle(cx, bas, cz, r);
        f.puits(cx, bas, cz, sol, r);
        f.passerelle(cx, bas + 8, cz, r);
        f.corniches(cx, bas, cz, r);
        f.cabanes(cx, bas, cz, r);
        f.echafaudages(cx, bas, cz, r);
        f.lanternes(cx, bas, cz, r);
        f.gobelins(cx, bas, cz, r);
        GoblinMines.de(sl).ajouter(new BlockPos(cx, bas + 1, cz));
        if (POSES.size() < 40) POSES.add(new BlockPos(cx, bas + 1, cz));
        return new BlockPos(cx, bas + 1, cz);
    }

    // ------------------------------------------------------------- outils
    private int x0, z0;
    private WorldGenLevel l;
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

    private void put(int x, int y, int z, BlockState s) {
        if (x < x0 - 16 || x > x0 + 31 || z < z0 - 16 || z > z0 + 31) return;
        if (y < l.getMinBuildHeight() + 1 || y > l.getMaxBuildHeight() - 1) return;
        l.setBlock(p.set(x, y, z), s, 2);
    }

    private boolean vide(int x, int y, int z) {
        return l.getBlockState(p.set(x, y, z)).isAir();
    }

    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
    private static final BlockState PLANCHE = Blocks.OAK_PLANKS.defaultBlockState();
    private static final BlockState POUTRE = Blocks.OAK_LOG.defaultBlockState();
    private static final BlockState BARRIERE = Blocks.OAK_FENCE.defaultBlockState();
    private static final BlockState DALLE = Blocks.OAK_SLAB.defaultBlockState();
    private static final BlockState LANTERNE = Blocks.LANTERN.defaultBlockState();
    private static final BlockState CHAINE = Blocks.CHAIN.defaultBlockState();
    private static final BlockState ECHAFAUD = Blocks.SCAFFOLDING.defaultBlockState();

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

        int sol = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz) - 1;
        if (sol <= MapData.SEA + 20) return false;
        int bas = sol - 34;                                   // le plancher de la salle
        if (bas < l.getMinBuildHeight() + 14) return false;

        RandomSource r = ctx.random();
        salle(cx, bas, cz, r);
        puits(cx, bas, cz, sol, r);
        passerelle(cx, bas + 8, cz, r);
        corniches(cx, bas, cz, r);
        cabanes(cx, bas, cz, r);
        echafaudages(cx, bas, cz, r);
        lanternes(cx, bas, cz, r);
        gobelins(cx, bas, cz, r);

        if (l.getLevel() != null) GoblinMines.de(l.getLevel()).ajouter(new BlockPos(cx, bas + 1, cz));
        if (POSES.size() < 40) POSES.add(new BlockPos(cx, bas + 1, cz));
        if (PLACED.size() < 40) PLACED.add("mine " + cx + "," + (bas + 1) + "," + cz + " biome " + biome);
        return true;
    }

    /** la salle : un ovale irregulier, parce qu'une grotte taillee droit sonne faux */
    private void salle(int cx, int bas, int cz, RandomSource r) {
        for (int dx = -RAYON - 2; dx <= RAYON + 2; dx++) {
            for (int dz = -RAYON - 2; dz <= RAYON + 2; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                // le rayon ondule : deux bosses lentes plus un grain fin
                double rr = RAYON - 3.0 + 3.0 * Math.sin(Math.atan2(dz, dx) * 2.3)
                        + 1.6 * Math.sin(Math.atan2(dz, dx) * 7.1 + 1.3);
                if (d > rr) continue;
                double creux = 1.0 - (d / rr) * (d / rr);
                int h = (int) (6 + HAUT * creux);
                for (int dy = 0; dy < h; dy++) put(cx + dx, bas + dy, cz + dz, AIR);
                put(cx + dx, bas - 1, cz + dz,
                        r.nextInt(5) == 0 ? Blocks.GRAVEL.defaultBlockState()
                                : r.nextInt(7) == 0 ? Blocks.ANDESITE.defaultBlockState()
                                : Blocks.STONE.defaultBlockState());
            }
        }
    }

    /** le puits d'entree, avec son echelle : c'est par la qu'on tombe dessus */
    private void puits(int cx, int bas, int cz, int sol, RandomSource r) {
        int px = cx + RAYON - 6, pz = cz;
        for (int y = bas + 2; y <= sol + 1; y++) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) put(px + dx, y, pz + dz, AIR);
            put(px - 2, y, pz, PLANCHE);                      // la paroi ou s'accroche l'echelle
            put(px - 1, y, pz, Blocks.LADDER.defaultBlockState()
                    .setValue(LadderBlock.FACING, Direction.EAST));
            if (y % 6 == 0) {                                 // les cadres de poutres, tous les six blocs
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        if (dx != 0 || dz != 0) put(px + dx, y, pz + dz, POUTRE);
                put(px, y, pz, AIR);
            }
        }
        for (int dx = -2; dx <= 2; dx++)                      // la margelle, en surface
            for (int dz = -2; dz <= 2; dz++)
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) put(px + dx, sol + 1, pz + dz, DALLE);
    }

    /** la passerelle qui traverse la salle, sur ses piles */
    private void passerelle(int cx, int y, int cz, RandomSource r) {
        for (int dx = -RAYON + 2; dx <= RAYON - 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) put(cx + dx, y, cz + dz, PLANCHE);
            put(cx + dx, y + 1, cz - 2, BARRIERE);
            put(cx + dx, y + 1, cz + 2, BARRIERE);
            put(cx + dx, y, cz - 2, PLANCHE);
            put(cx + dx, y, cz + 2, PLANCHE);
            if (Math.floorMod(dx, 7) == 0) {                  // une pile tous les sept blocs
                for (int k = 1; k <= 9; k++) {
                    put(cx + dx, y - k, cz - 2, POUTRE);
                    put(cx + dx, y - k, cz + 2, POUTRE);
                }
                put(cx + dx, y + 2, cz - 2, POUTRE);
                put(cx + dx, y + 2, cz + 2, POUTRE);
                put(cx + dx, y + 3, cz - 2, POUTRE);
                put(cx + dx, y + 3, cz + 2, POUTRE);
                for (int dz = -1; dz <= 1; dz++) put(cx + dx, y + 3, cz + dz, POUTRE);
            }
        }
        // l'echelle qui descend de la passerelle au plancher
        int ex = cx + 3;
        put(ex, y, cz + 3, PLANCHE);
        for (int k = 0; k < 9; k++) {
            put(ex, y - k, cz + 4, PLANCHE);
            put(ex, y - k, cz + 3, Blocks.LADDER.defaultBlockState()
                    .setValue(LadderBlock.FACING, Direction.SOUTH));
        }
    }

    /** des plateformes accrochees aux parois, avec leur garde-corps */
    private void corniches(int cx, int bas, int cz, RandomSource r) {
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + 0.4;
            int px = cx + (int) (Math.cos(a) * (RAYON - 5));
            int pz = cz + (int) (Math.sin(a) * (RAYON - 5));
            int py = bas + 3 + r.nextInt(8);
            int lx = 3 + r.nextInt(2), lz = 2 + r.nextInt(2);
            for (int dx = -lx; dx <= lx; dx++)
                for (int dz = -lz; dz <= lz; dz++) put(px + dx, py, pz + dz, PLANCHE);
            for (int dx = -lx; dx <= lx; dx++) {
                put(px + dx, py + 1, pz - lz, BARRIERE);
                put(px + dx, py + 1, pz + lz, BARRIERE);
            }
            for (int dz = -lz; dz <= lz; dz++) {
                put(px - lx, py + 1, pz + dz, BARRIERE);
                put(px + lx, py + 1, pz + dz, BARRIERE);
            }
            for (int d = 1; d <= 3; d++) {                   // les jambes de force sous la plateforme
                put(px - lx, py - d, pz - lz, POUTRE);
                put(px + lx, py - d, pz + lz, POUTRE);
            }
            if (r.nextBoolean()) {                           // et parfois une echelle pour y monter
                for (int d = 0; d < py - bas; d++)
                    put(px, py - 1 - d, pz + lz + 1, Blocks.LADDER.defaultBlockState()
                            .setValue(LadderBlock.FACING, Direction.SOUTH));
            }
            if (r.nextInt(3) == 0) put(px, py + 1, pz, Blocks.BARREL.defaultBlockState());
        }
    }

    /** les cabanes : quatre murs, un toit en pente, une porte et pas de fenetre */
    private void cabanes(int cx, int bas, int cz, RandomSource r) {
        for (int k = 0; k < 3; k++) {
            double a = k * 2.1 + 0.9;
            int px = cx + (int) (Math.cos(a) * (RAYON - 9));
            int pz = cz + (int) (Math.sin(a) * (RAYON - 9));
            int lx = 2 + r.nextInt(2), lz = 2 + r.nextInt(2), h = 3;
            for (int dx = -lx; dx <= lx; dx++)
                for (int dz = -lz; dz <= lz; dz++)
                    for (int dy = 0; dy < h; dy++) {
                        boolean mur = Math.abs(dx) == lx || Math.abs(dz) == lz;
                        put(px + dx, bas + dy, pz + dz, mur ? PLANCHE : AIR);
                    }
            for (int dx = -lx; dx <= lx; dx++)                // les poutres d'angle
                for (int dz = -lz; dz <= lz; dz++)
                    if (Math.abs(dx) == lx && Math.abs(dz) == lz)
                        for (int dy = 0; dy < h; dy++) put(px + dx, bas + dy, pz + dz, POUTRE);
            for (int dx = -lx - 1; dx <= lx + 1; dx++)        // le toit, en dalles
                for (int dz = -lz - 1; dz <= lz + 1; dz++)
                    put(px + dx, bas + h, pz + dz, DALLE);
            put(px, bas, pz + lz, AIR);                       // la porte
            put(px, bas + 1, pz + lz, AIR);
            if (r.nextBoolean()) put(px - lx + 1, bas, pz - lz + 1, Blocks.CHEST.defaultBlockState());
            put(px + lx - 1, bas, pz - lz + 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        }
    }

    /** les echafaudages, qui montent le long des parois */
    private void echafaudages(int cx, int bas, int cz, RandomSource r) {
        for (int k = 0; k < 5; k++) {
            double a = k * 1.27 + 0.2;
            int px = cx + (int) (Math.cos(a) * (RAYON - 4));
            int pz = cz + (int) (Math.sin(a) * (RAYON - 4));
            int h = 5 + r.nextInt(7);
            for (int dy = 0; dy < h; dy++) {
                put(px, bas + dy, pz, ECHAFAUD);
                put(px + 1, bas + dy, pz, ECHAFAUD);
                if (dy % 4 == 3) {                            // une planche a chaque palier
                    for (int dx = -1; dx <= 2; dx++)
                        for (int dz = -1; dz <= 1; dz++) put(px + dx, bas + dy, pz + dz, PLANCHE);
                }
            }
            put(px, bas + h, pz, PLANCHE);
            put(px + 1, bas + h, pz, PLANCHE);
        }
    }

    /** de la lumiere, suspendue au plafond et plantee sur les rambardes */
    private void lanternes(int cx, int bas, int cz, RandomSource r) {
        for (int k = 0; k < 14; k++) {
            int dx = r.nextInt(RAYON * 2) - RAYON, dz = r.nextInt(RAYON * 2) - RAYON;
            if (dx * dx + dz * dz > (RAYON - 4) * (RAYON - 4)) continue;
            int x = cx + dx, z = cz + dz;
            for (int y = bas + HAUT + 4; y > bas + 4; y--) {  // on cherche le plafond
                if (!vide(x, y, z)) continue;
                if (vide(x, y + 1, z)) continue;
                put(x, y, z, CHAINE);
                put(x, y - 1, z, CHAINE);
                put(x, y - 2, z, LANTERNE.setValue(
                        net.minecraft.world.level.block.LanternBlock.HANGING, true));
                break;
            }
        }
    }

    /** la garnison : des gobelins, et parfois leur roi */
    private void gobelins(int cx, int bas, int cz, RandomSource r) {
        int n = 7 + r.nextInt(6);
        for (int i = 0; i < n; i++) {
            var type = i == 0 && r.nextInt(3) == 0 ? ModEntities.GOBLIN_KING.get() : ModEntities.GOBLIN.get();
            FoeEntity g = type.create(l.getLevel());
            if (g == null) continue;
            double ax = cx + (r.nextDouble() - 0.5) * (RAYON - 6) * 2;
            double az = cz + (r.nextDouble() - 0.5) * (RAYON - 6) * 2;
            g.moveTo(ax + 0.5, bas + 1, az + 0.5, r.nextFloat() * 360F, 0F);
            BlockPos at = BlockPos.containing(ax, bas + 1, az);
            g.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
            g.setPersistenceRequired();
            l.addFreshEntityWithPassengers(g);
        }
    }
}
