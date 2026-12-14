package net.ringsofash.world;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.ringsofash.entity.FoeEntity;
import net.ringsofash.entity.ModEntities;

/**
 * Les tanieres a trolls : une poche creusee sous la montagne ou sous le sol des
 * forets, juste assez grande pour que deux ou trois trolls s'y tiennent debout,
 * et un boyau qui remonte en biais vers le jour.
 *
 * Le boyau monte en pente plutot que tout droit : une fois dedans, le troll n'a
 * plus le ciel au-dessus de la tete, donc il ne durcit pas chez lui. C'est toute
 * la raison d'etre de ces trous.
 */
public class TrollDenFeature extends Feature<NoneFeatureConfiguration> {
    /** ce qui a ete creuse pendant la session : lu par l'autotest pour y pointer une camera */
    public static final java.util.List<String> PLACED =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    /** le centre de chaque salle creusee : l'autotest y plante une camera */
    public static final java.util.List<BlockPos> POSES =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    public TrollDenFeature() { super(NoneFeatureConfiguration.CODEC); }

    private static int hash(int x, int z, int s) {
        int h = x * 374761393 + z * 668265263 + s * 144665;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    /** montagnes et forets, les deux endroits ou le joueur peut tomber sur une taniere */
    private static boolean denBiome(int b) {
        return b == 3 || b == 4 || b == 5 || b == 10 || b == 11 || b == 15 || b == 17;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        if (((hash(x0 >> 4, z0 >> 4, 911) >>> 8) & 0x3FF) >= 26) return false;   // un chunk sur quarante
        int h2 = hash(x0 >> 4, z0 >> 4, 913);
        int x = x0 + 6 + ((h2 >>> 3) & 3), z = z0 + 6 + ((h2 >>> 9) & 3);
        int biome = Zones.biomeFor(MapData.biome(x, z), x, z);
        if (!denBiome(biome)) return false;
        for (int[] pl : MapData.places().values())                               // jamais aux portes d'une ville
            if (Math.abs(pl[0] - x) < 200 && Math.abs(pl[1] - z) < 200) return false;
        if (ShireDecorFeature.inStamp(x, z)) return false;

        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int gy = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        if (gy <= MapData.SEA + 6) return false;                                  // ni sous l'eau ni au ras des flots
        for (int dx = -4; dx <= 4; dx += 4) for (int dz = -4; dz <= 4; dz += 4)
            if (!level.getFluidState(p.set(x + dx, gy + 1, z + dz)).isEmpty()) return false;

        // la salle est assez bas pour avoir du rocher au plafond
        int cy = gy - 8;
        if (cy < level.getMinBuildHeight() + 12) return false;

        RandomSource r = ctx.random();
        int dir = (h2 >>> 17) & 3;
        int sx = dir == 0 ? 1 : dir == 1 ? -1 : 0;
        int sz = dir == 2 ? 1 : dir == 3 ? -1 : 0;

        chamber(level, x, cy, z, r);
        tunnel(level, x, cy, z, sx, sz, gy);
        furnish(level, x, cy, z, r, (h2 >>> 23) & 3);
        trolls(level, x, cy, z, r);

        if (POSES.size() < 60) POSES.add(new BlockPos(x, cy + 1, z));
        if (PLACED.size() < 60) PLACED.add("taniere " + x + "," + (cy + 1) + "," + z + " biome " + biome
                    + " caractere " + ((h2 >>> 23) & 3));
        return true;
    }

    /**
     * Creuse une taniere a un endroit donne, sans passer par le tirage au sort.
     * Sert a l'autotest : chercher une taniere naturelle pres du spawn ne
     * marche pas, il n'y en a pas toujours une.
     */
    public static BlockPos creuserPourTest(net.minecraft.server.level.ServerLevel sl,
                                           int x, int z, int caractere) {
        sl.getChunk(x >> 4, z >> 4);                       // on force la generation du coin
        int gy = sl.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        int cy = gy - 8;
        TrollDenFeature f = new TrollDenFeature();
        RandomSource r = RandomSource.create(x * 31L + z);
        f.chamber(sl, x, cy, z, r);
        f.tunnel(sl, x, cy, z, 1, 0, gy);
        f.furnish(sl, x, cy, z, r, caractere);
        f.trolls(sl, x, cy, z, r);
        return new BlockPos(x, cy + 1, z);
    }

    /** pose un bloc en restant dans les chunks que la feature a le droit d'ecrire */
    private static void put(WorldGenLevel l, int x0, int z0, BlockPos p, BlockState s) {
        if (p.getX() < x0 - 16 || p.getX() > x0 + 31 || p.getZ() < z0 - 16 || p.getZ() > z0 + 31) return;
        if (p.getY() < l.getMinBuildHeight() + 1 || p.getY() > l.getMaxBuildHeight() - 1) return;
        l.setBlock(p, s, 2);
    }

    /**
     * La poche : un ovale de neuf blocs de large sur cinq de haut. Un troll mesure
     * trois blocs, donc il tient debout, et trois tiennent ensemble sans plus.
     */
    private void chamber(WorldGenLevel l, int cx, int cy, int cz, RandomSource r) {
        int x0 = cx & ~15, z0 = cz & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -1; dy <= 6; dy++) {
            double d = (dx * dx) / 22.0 + (dz * dz) / 22.0 + ((dy - 2.2) * (dy - 2.2)) / 7.5;
            p.set(cx + dx, cy + dy, cz + dz);
            if (d <= 1.0) {
                put(l, x0, z0, p, Blocks.CAVE_AIR.defaultBlockState());
            } else if (d <= 1.45 && l.getBlockState(p).isAir()) {
                // on rebouche les trous que la grotte naturelle aurait ouverts a cote
                put(l, x0, z0, p, Blocks.STONE.defaultBlockState());
            }
        }
        // un sol de gravier et de pierre, pas la dalle plate d'une salle batie
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            if ((dx * dx + dz * dz) > 26) continue;
            p.set(cx + dx, cy - 1, cz + dz);
            put(l, x0, z0, p, r.nextInt(3) == 0 ? Blocks.GRAVEL.defaultBlockState()
                    : Blocks.STONE.defaultBlockState());
        }
    }

    /**
     * Le boyau d'entree : il monte d'un bloc tous les deux pas, et il s'arrete
     * des qu'il atteint le sol a l'aplomb de l'endroit ou il passe, pas celui
     * du centre de la salle. Sur une pente, se fier au centre faisait deboucher
     * le boyau en plein ciel ou l'enterrait sans jamais sortir.
     */
    private void tunnel(WorldGenLevel l, int cx, int cy, int cz, int sx, int sz, int gy) {
        int x0 = cx & ~15, z0 = cz & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y = cy;
        int tx = cx, tz = cz;
        boolean sorti = false;
        for (int step = 4; step <= 24; step++) {
            tx = cx + sx * step;
            tz = cz + sz * step;
            if (step % 2 == 0) y++;
            int sy = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, tx, tz);
            for (int w = -1; w <= 1; w++) {
                int wx = tx + (sx == 0 ? w : 0), wz = tz + (sz == 0 ? w : 0);
                int haut = Math.min(3, sy - y);           // on ne creuse pas au-dessus du sol
                for (int dy = 0; dy <= Math.max(0, haut); dy++)
                    put(l, x0, z0, p.set(wx, y + dy, wz), Blocks.CAVE_AIR.defaultBlockState());
                put(l, x0, z0, p.set(wx, y - 1, wz), Blocks.STONE.defaultBlockState());
            }
            if (y + 2 >= sy) { sorti = true; break; }     // la bouche est faite
        }
        if (sorti) return;
        // la pente montait plus vite que nous : on finit par un puits vertical
        int sy = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, tx, tz);
        for (int yy = y; yy <= sy; yy++) {
            put(l, x0, z0, p.set(tx, yy, tz), Blocks.CAVE_AIR.defaultBlockState());
            put(l, x0, z0, p.set(tx - sz, yy, tz - sx), Blocks.CAVE_AIR.defaultBlockState());
            put(l, x0, z0, p.set(tx + sz + (sx == 0 ? 1 : 0), yy, tz + sx + (sz == 0 ? 1 : 0)),
                    Blocks.STONE.defaultBlockState());
        }
    }

    /**
     * L'ameublement. Chaque taniere tire un caractere : toutes ne doivent pas
     * se ressembler. Le charnier croule sous les corps, le garde-manger garde
     * de la viande fraiche, le trou humide est tapisse de toiles, et le campement
     * tourne autour de son feu.
     */
    private void furnish(WorldGenLevel l, int cx, int cy, int cz, RandomSource r, int caractere) {
        int x0 = cx & ~15, z0 = cz & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

        // un petit feu, toujours allume : c'est ce qui fait qu'une taniere est habitee
        int fx = cx + r.nextInt(5) - 2, fz = cz + r.nextInt(5) - 2;
        put(l, x0, z0, p.set(fx, cy, fz), Blocks.CAMPFIRE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CampfireBlock.LIT, true)
                .setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, false));
        for (int k = 0; k < 6; k++) {          // le cercle de pierres autour du foyer
            double a = k * Math.PI / 3;
            p.set(fx + (int) Math.round(Math.cos(a) * 2), cy, fz + (int) Math.round(Math.sin(a) * 2));
            if (l.getBlockState(p).isAir()) put(l, x0, z0, p, Blocks.COBBLESTONE.defaultBlockState());
        }

        // ce qui distingue les quatre caracteres
        switch (caractere) {
            case 1 -> {                                       // le garde-manger
                for (int i = 0; i < 3; i++) semer(l, cx, cy, cz, r, Blocks.HAY_BLOCK.defaultBlockState());
                semer(l, cx, cy, cz, r, marmite());
                for (int i = 0; i < 3; i++) semer(l, cx, cy, cz, r, viande());
                semer(l, cx, cy, cz, r, sac());
            }
            case 2 -> {                                       // le trou humide
                for (int i = 0; i < 9; i++) semer(l, cx, cy, cz, r, Blocks.COBWEB.defaultBlockState());
                for (int i = 0; i < 5; i++) semer(l, cx, cy, cz, r, Blocks.BROWN_MUSHROOM.defaultBlockState());
                for (int i = 0; i < 4; i++) semer(l, cx, cy, cz, r, aretes());
                for (int i = 0; i < 6; i++) {                 // des stalactites au plafond
                    int dx = r.nextInt(9) - 4, dz = r.nextInt(9) - 4;
                    if (dx * dx + dz * dz > 18) continue;
                    for (int dy = 4; dy >= 2; dy--) {
                        p.set(cx + dx, cy + dy, cz + dz);
                        if (!l.getBlockState(p).isAir()) break;
                        if (!l.getBlockState(p.above()).isAir()) {
                            put(l, x0, z0, p, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION,
                                            net.minecraft.core.Direction.DOWN));
                            break;
                        }
                    }
                }
            }
            case 3 -> {                                       // le campement : du bois tire dehors
                for (int i = 0; i < 4; i++) semer(l, cx, cy, cz, r, Blocks.OAK_LOG.defaultBlockState());
                for (int i = 0; i < 3; i++) semer(l, cx, cy, cz, r, Blocks.COBBLESTONE_SLAB.defaultBlockState());
                semer(l, cx, cy, cz, r, marmite());
                semer(l, cx, cy, cz, r, cordage());
                for (int i = 0; i < 2; i++) semer(l, cx, cy, cz, r, sac());
            }
            default -> {                                      // le charnier : des restes ronges et de la mousse
                for (int i = 0; i < 7; i++) semer(l, cx, cy, cz, r, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                for (int i = 0; i < 3; i++) semer(l, cx, cy, cz, r, Blocks.BONE_BLOCK.defaultBlockState());
                // ce que le troll n'a pas fini : betail et chevaux pris sur la route
                for (int i = 0; i < 5; i++) semer(l, cx, cy, cz, r, crane(r));
                for (int i = 0; i < 2; i++) semer(l, cx, cy, cz, r, aretes());
                // et le magot, au fond : trois trolls en avaient un, dans le livre
                if (r.nextInt(3) == 0)
                    for (int i = 0; i < 2 + r.nextInt(3); i++) semer(l, cx, cy, cz, r, pieces(r));
            }
        }
    }

    // ------------------------------------------------ les restes, chez Dusty Decorations
    // Le mod doit marcher sans lui : chaque bloc a son repli de Minecraft. Voir Tiers.
    private static final String DD = "dustydecorations:";

    /** un crane sur le sol : du betail, un chien de ferme, un cheval de poste */
    private static BlockState crane(RandomSource r) {
        String[] bete = {"bovine_skull", "canine_skull", "equine_skull"};
        return Tiers.ou(DD + bete[r.nextInt(bete.length)], "face", "floor", Blocks.BONE_BLOCK);
    }

    private static BlockState aretes()  { return Tiers.ou(DD + "fish_bones", Blocks.BONE_BLOCK); }
    private static BlockState viande()  { return Tiers.ou(DD + "wrapped_meat", Blocks.HAY_BLOCK); }
    private static BlockState marmite() { return Tiers.ou(DD + "big_cooking_pot", Blocks.CAULDRON); }
    private static BlockState sac()     { return Tiers.ou(DD + "burlap_sack", Blocks.HAY_BLOCK); }
    private static BlockState cordage() { return Tiers.ou(DD + "coiled_rope", Blocks.AIR); }

    /** un petit tas de pieces, plus ou moins haut */
    private static BlockState pieces(RandomSource r) {
        return Tiers.ou(DD + "gold_coins", "layers", String.valueOf(1 + r.nextInt(4)),
                Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
    }

    /** pose un bloc a une place libre du sol de la salle */
    private void semer(WorldGenLevel l, int cx, int cy, int cz, RandomSource r, BlockState st) {
        int x0 = cx & ~15, z0 = cz & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int essai = 0; essai < 8; essai++) {
            int dx = r.nextInt(11) - 5, dz = r.nextInt(11) - 5;
            if (dx * dx + dz * dz > 24) continue;
            p.set(cx + dx, cy, cz + dz);
            if (!l.getBlockState(p).isAir()) continue;
            if (l.getBlockState(p.below()).isAir()) continue;
            put(l, x0, z0, p, st);
            return;
        }
    }

    /** deux ou trois trolls, parfois un troll de pierre, rarement un chef */
    private void trolls(WorldGenLevel l, int cx, int cy, int cz, RandomSource r) {
        int n = 2 + r.nextInt(2);
        for (int i = 0; i < n; i++) {
            net.minecraft.world.entity.EntityType<FoeEntity> type =
                    i == 0 && r.nextInt(12) == 0 ? ModEntities.TROLL_CHIEF.get()
                            : r.nextInt(4) == 0 ? ModEntities.STONE_TROLL.get()
                            : ModEntities.CAVE_TROLL.get();
            FoeEntity t = type.create(l.getLevel());
            if (t == null) continue;
            double ax = cx + (r.nextDouble() - 0.5) * 6, az = cz + (r.nextDouble() - 0.5) * 6;
            t.moveTo(ax + 0.5, cy, az + 0.5, r.nextFloat() * 360F, 0F);
            BlockPos at = BlockPos.containing(ax, cy, az);
            t.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
            t.setPersistenceRequired();           // il vit ici, il ne se volatilise pas
            t.restrictTo(new BlockPos(cx, cy, cz), 24);   // et il ne s'en eloigne pas
            l.addFreshEntityWithPassengers(t);
        }
    }
}
