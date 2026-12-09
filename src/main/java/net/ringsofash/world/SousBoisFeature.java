package net.ringsofash.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.ringsofash.gen.Reg;

/**
 * Le sous-bois : tout ce qui pousse entre les arbres et qui manque a une foret vide.
 *
 * Une seule feature sert tous les biomes ; elle relit le biome de chaque colonne et change de palette.
 * Sous le couvert : coussins de mousse, fougeres, champignons au pied des troncs, lianes sur les vieux
 * arbres, buissons de baies. Dans les clairieres et les prairies : des nappes de fleurs d'une meme espece,
 * car une prairie vivante n'est pas un melange uniforme mais des taches de couleur. En montagne : mousse
 * dans les creux, lichen sur la roche, touffes d'herbe rase. Et de loin en loin un nid d'abeilles avec
 * son essaim, qui donne a la foret un bruit de fond.
 */
public class SousBoisFeature extends Feature<NoneFeatureConfiguration> {
    private static final int FORET = 0, PRAIRIE = 1, ROCHE = 2;

    public SousBoisFeature() { super(NoneFeatureConfiguration.CODEC); }

    // ------------------------------------------------------------------ bruit
    private static int hash(int x, int z, int s) {
        int h = x * 374761393 + z * 668265263 + s * 144665;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static int h100(int x, int z, int s) { return ((hash(x, z, s) >>> 8) & 0xFFFF) % 1000; }

    private static double rnd(int x, int z, int s) { return ((hash(x, z, s) >>> 8) & 0xFFFF) / 65536.0; }

    /** bruit lisse, une valeur entre 0 et 1 */
    private static double vn(double x, double z, int seed) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double a = rnd(x0, z0, seed), b = rnd(x0 + 1, z0, seed), c = rnd(x0, z0 + 1, seed), d = rnd(x0 + 1, z0 + 1, seed);
        return (a * (1 - fx) + b * fx) * (1 - fz) + (c * (1 - fx) + d * fx) * fz;
    }

    // ------------------------------------------------------------------ palettes
    /** fleurs de prairie : une nappe ne contient qu'une seule espece, c'est ce qui fait les taches de couleur */
    private static final Block[] NAPPES = {
            Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET,
            Blocks.ALLIUM, Blocks.WHITE_TULIP, Blocks.ORANGE_TULIP, Blocks.PINK_TULIP, Blocks.RED_TULIP};
    /** fleurs d'ombre : discretes, elles poussent par petits groupes sous les arbres */
    private static final Block[] OMBRE = {Blocks.LILY_OF_THE_VALLEY, Blocks.AZURE_BLUET, Blocks.POPPY};

    private static int genre(int b) {
        if (b == MapData.B_FORET || b == MapData.B_CLAIR || b == MapData.B_BOSQ
                || b == Zones.B_ELVEN || b == Zones.B_FANGORN || b == Zones.B_CYPRESS) return FORET;
        if (b == 0 || b == 1 || b == Zones.B_SHIRE) return PRAIRIE;
        if (b == MapData.B_MONTS || b == MapData.B_CIMES) return ROCHE;
        return -1;
    }

    private static boolean terre(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT)
                || s.is(Blocks.PODZOL) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.MOSS_BLOCK);
    }

    private static boolean roche(BlockState s) {
        return s.is(Blocks.STONE) || s.is(Blocks.ANDESITE) || s.is(Blocks.GRANITE) || s.is(Blocks.DIORITE)
                || s.is(Blocks.TUFF) || s.is(Blocks.GRAVEL) || s.is(Blocks.COBBLESTONE);
    }

    // ------------------------------------------------------------------ pose
    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;

        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            int x = x0 + dx, z = z0 + dz;
            int b = Zones.biomeFor(MapData.biome(x, z), x, z);
            int g = genre(b);
            if (g < 0) continue;

            // on descend jusqu'au sol, a travers les feuillages : c'est sous les arbres qu'il faut garnir
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            int gy = -1;
            boolean tronc = false;
            for (int y = top; y > top - 26 && y > level.getMinBuildHeight() + 1; y--) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (s.is(BlockTags.LOGS)) {                    // on est dans un arbre debout
                    if (g == FORET && lianes(level, p, x, y, z, b)) any = true;
                    tronc = true;
                    break;
                }
                if (terre(s) || roche(s)) {
                    if (level.getBlockState(p.set(x, y + 1, z)).isAir()) gy = y;
                    break;
                }
            }
            if (tronc || gy < 0) continue;

            BlockState sol = level.getBlockState(p.set(x, gy, z));
            boolean sousBois = couvert(level, p, x, gy, z);
            if (garnir(level, p, r, x, gy, z, b, g, sol, sousBois)) any = true;
        }

        if (nid(level, r, x0, z0, p)) any = true;
        return any;
    }

    /** y a-t-il un feuillage au-dessus ? ce qui pousse a l'ombre n'est pas ce qui pousse au soleil */
    private static boolean couvert(WorldGenLevel l, BlockPos.MutableBlockPos p, int x, int gy, int z) {
        for (int y = gy + 2; y <= gy + 14; y++) if (l.getBlockState(p.set(x, y, z)).is(BlockTags.LEAVES)) return true;
        return false;
    }

    /** un tronc touche-t-il cette colonne ? les champignons poussent au pied des arbres */
    private static boolean auPied(WorldGenLevel l, BlockPos.MutableBlockPos p, int x, int gy, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (l.getBlockState(p.set(x + d.getStepX(), gy + 1, z + d.getStepZ())).is(BlockTags.LOGS)) return true;
        }
        return false;
    }

    private static boolean pose(WorldGenLevel l, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s) {
        l.setBlock(p.set(x, y, z), s, 2);
        return true;
    }

    /** une plante haute occupe deux blocs */
    private static boolean poseHaute(WorldGenLevel l, BlockPos.MutableBlockPos p, int x, int y, int z, Block b) {
        if (!l.getBlockState(p.set(x, y + 1, z)).isAir()) return false;
        l.setBlock(p.set(x, y, z), b.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
        l.setBlock(p.set(x, y + 1, z), b.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
        return true;
    }

    // ------------------------------------------------------------------ ce qu'on pose sur une colonne
    private boolean garnir(WorldGenLevel l, BlockPos.MutableBlockPos p, RandomSource r,
                           int x, int gy, int z, int b, int g, BlockState sol, boolean sousBois) {
        int y = gy + 1;
        int d = h100(x, z, 4007);

        // --- la mousse : des coussins, pas un tapis uniforme
        double m = vn(x / 7.0, z / 7.0, 911);
        double seuilMousse = b == Zones.B_FANGORN || b == Zones.B_CYPRESS ? 0.70 : sousBois ? 0.80 : 0.92;
        if (g != PRAIRIE && terre(sol) && m > seuilMousse) {
            pose(l, p, x, gy, z, Blocks.MOSS_BLOCK.defaultBlockState());
            if (d < 450) return pose(l, p, x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
            if (d < 520) return pose(l, p, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
            return true;
        }
        if (g == ROCHE && roche(sol) && m > 0.86) {
            // en montagne la mousse se tient dans les creux, et le lichen gagne la roche voisine
            pose(l, p, x, gy, z, Blocks.MOSS_BLOCK.defaultBlockState());
            if (d < 300) pose(l, p, x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
            return true;
        }

        if (!terre(sol)) {
            // roche nue : un peu d'herbe rase dans les anfractuosites, et c'est tout
            if (g == ROCHE && d < 25 && sol.isFaceSturdy(l, p.set(x, gy, z), Direction.UP))
                return pose(l, p, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
            return false;
        }

        // --- champignons au pied des troncs
        if (sousBois && auPied(l, p, x, gy, z) && d < 300) {
            if (d < 110) return pose(l, p, x, y, z, Blocks.RED_MUSHROOM.defaultBlockState());
            if (d < 230) return pose(l, p, x, y, z, Blocks.BROWN_MUSHROOM.defaultBlockState());
            return pose(l, p, x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
        }

        // --- les nappes de fleurs : une seule espece par tache, choisie par le bruit lui-meme
        double n = vn(x / 19.0, z / 19.0, 523);
        if (n > (g == PRAIRIE ? 0.66 : 0.80)) {
            int cell = (int) Math.floor(x / 19.0) * 31 + (int) Math.floor(z / 19.0) * 17;
            double dense = (n - 0.66) / 0.34;                 // le coeur de la nappe est plus fourni que ses bords
            if (d < 120 + dense * 520) {
                Block f;
                if (b == Zones.B_ELVEN) f = h100(cell, 0, 71) < 450 ? Reg.MOONBELL.get() : Blocks.ALLIUM;
                else if (sousBois || g != PRAIRIE) f = OMBRE[Math.abs(hash(cell, 7, 88)) % OMBRE.length];
                else f = NAPPES[Math.abs(hash(cell, 3, 55)) % NAPPES.length];
                if (d % 11 == 0 && g == PRAIRIE) return poseHaute(l, p, x, y, z, Blocks.TALL_GRASS);
                return pose(l, p, x, y, z, f.defaultBlockState());
            }
        }

        // --- fougeres et herbes hautes sous le couvert
        if (sousBois) {
            if (d < 70) return poseHaute(l, p, x, y, z, Blocks.LARGE_FERN);
            if (d < 230) return pose(l, p, x, y, z, Blocks.FERN.defaultBlockState());
            if (d < 330) return pose(l, p, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
            if (d < 345 && b != Zones.B_ELVEN) return pose(l, p, x, y, z, baie());
            return false;
        }

        // --- a decouvert : herbes, et des buissons de baies en lisiere
        if (g == PRAIRIE) {
            if (d < 60) return poseHaute(l, p, x, y, z, Blocks.TALL_GRASS);
            if (d < 300) return pose(l, p, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
            return false;
        }
        if (d < 40) return poseHaute(l, p, x, y, z, Blocks.LARGE_FERN);
        if (d < 200) return pose(l, p, x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
        if (d < 212) return pose(l, p, x, y, z, baie());
        return false;
    }

    private static BlockState baie() {
        return Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3);
    }

    // ------------------------------------------------------------------ lianes
    /** des lianes qui pendent du tronc : elles ne descendent jamais jusqu'au sol, sinon la foret devient une jungle */
    private static boolean lianes(WorldGenLevel l, BlockPos.MutableBlockPos p, int x, int yTop, int z, int b) {
        int chance = b == Zones.B_FANGORN || b == Zones.B_CYPRESS ? 170 : 55;
        if (h100(x, z, 1301) >= chance) return false;
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(RandomSource.create(hash(x, z, 77)));
        int nx = x + d.getStepX(), nz = z + d.getStepZ();
        boolean any = false;
        int len = 2 + h100(x, z, 1302) % 4;
        for (int i = 0; i < len; i++) {
            int y = yTop - 1 - i;
            if (!l.getBlockState(p.set(nx, y, nz)).isAir()) break;
            if (!l.getBlockState(p.set(x, y, z)).is(BlockTags.LOGS)) break;
            l.setBlock(p.set(nx, y, nz), Blocks.VINE.defaultBlockState()
                    .setValue(VineBlock.PROPERTY_BY_DIRECTION.get(d.getOpposite()), true), 2);
            any = true;
        }
        return any;
    }

    // ------------------------------------------------------------------ nid d'abeilles
    /**
     * Un nid toutes les sept ou huit forets. Il remplace un bloc de tronc sous le feuillage et regarde
     * vers le vide ; trois abeilles sortent avec lui, et elles adoptent le nid d'elles-memes.
     */
    private boolean nid(WorldGenLevel l, RandomSource r, int x0, int z0, BlockPos.MutableBlockPos p) {
        int b = Zones.biomeFor(MapData.biome(x0 + 8, z0 + 8), x0 + 8, z0 + 8);
        int g = genre(b);
        if (g == ROCHE || g < 0 || b == Zones.B_FANGORN) return false;
        if (h100(x0 >> 4, z0 >> 4, 2203) >= 130) return false;

        for (int essai = 0; essai < 24; essai++) {
            int x = x0 + r.nextInt(16), z = z0 + r.nextInt(16);
            int top = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            for (int y = top; y > top - 20; y--) {
                if (!l.getBlockState(p.set(x, y, z)).is(BlockTags.LOGS)) continue;
                // il faut encore du tronc dessous et des feuilles dessus : on ne coupe pas l'arbre en deux
                if (!l.getBlockState(p.set(x, y - 1, z)).is(BlockTags.LOGS)) break;
                if (!l.getBlockState(p.set(x, y + 1, z)).is(BlockTags.LOGS)) break;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (!l.getBlockState(p.set(x + d.getStepX(), y, z + d.getStepZ())).isAir()) continue;
                    l.setBlock(p.set(x, y, z), Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, d), 2);
                    for (int i = 0; i < 3; i++) {
                        var bee = EntityType.BEE.create(l.getLevel());
                        if (bee == null) continue;
                        bee.moveTo(x + 0.5 + d.getStepX(), y + 0.5, z + 0.5 + d.getStepZ(), r.nextFloat() * 360F, 0F);
                        bee.finalizeSpawn(l, l.getCurrentDifficultyAt(new BlockPos(x, y, z)), MobSpawnType.STRUCTURE, null);
                        l.addFreshEntity(bee);
                    }
                    return true;
                }
                break;
            }
        }
        return false;
    }
}
