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
    // Une seule colonne, au centre. Les deux piliers d'avant se tenaient a dix blocs du centre
    // avec cinq de rayon : en haut, ou le gouffre se resserre a dix, ils occupaient toute la
    // couronne et mangeaient la galerie. Au centre, ils laissent le tour libre a toutes les
    // hauteurs, et les passerelles y menent les salles creusees dedans.
    private static final int[][] PILIERS = {{0, 0}};
    private static final int PILIER_R = 4;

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

    /**
     * Le rayon du vide a cette profondeur. Le gouffre est en sablier : large au milieu, resserre
     * en haut et en bas. Les galeries etaient posees a un rayon fixe, celui du milieu ; la galerie
     * du haut — justement celle ou debouche le puits d'entree — se retrouvait donc entierement
     * dans la roche, et avec elle son echelle et la moitie de ses lanternes. Tout ce qui s'accroche
     * a la paroi passe desormais par ici. On retranche deux blocs pour rester en deca des ondulations.
     */
    private static double rayonA(int dy) {
        double t = (double) dy / FOND;
        double k = 0.58 + 0.42 * Math.sin(Math.PI * Math.min(1.0, t * 1.15));
        return (RAYON - 1) * k - 2.0;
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
        for (int i = 0; i < ETAGES.length; i++) galerie(cx, fond, cz, i);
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
    private void galerie(int cx, int fond, int cz, int etage) {
        int y = fond + ETAGES[etage];
        double rext = rayonA(ETAGES[etage]);
        double depart = etage * 1.6;
        for (double a = depart; a < depart + Math.PI * 1.35; a += 0.045) {
            for (int d = 0; d <= 3; d++) {
                int px = cx + (int) Math.round(Math.cos(a) * (rext - d));
                int pz = cz + (int) Math.round(Math.sin(a) * (rext - d));
                if (dansPilier(px - cx, pz - cz)) continue;
                put(px, y, pz, PLANCHE);
                for (int dy = 1; dy <= 3; dy++) put(px, y + dy, pz, AIR);   // le passage doit etre degage
                if (d == 0) put(px, y + 1, pz, BARRIERE);
                if (d == 3) for (int k = 1; k <= 3; k++) put(px, y - k, pz, POUTRE);
            }
        }
    }

    /** l'angle de la passerelle de cet etage : elle doit tomber sur l'arc de sa galerie */
    private static double angle(int etage) { return etage * 1.7 + 0.9; }

    /** les passerelles : de la galerie a la colonne centrale, au-dessus du vide */
    private void passerelles(int cx, int fond, int cz) {
        for (int i = 0; i < ETAGES.length; i++) {
            int y = fond + ETAGES[i];
            double a = angle(i);
            int arr = PILIER_R - 1;
            boolean selonX = Math.abs(Math.cos(a)) > 0.5;
            for (int d = arr; d <= (int) Math.round(rayonA(ETAGES[i]) - 3); d++) {
                int px = cx + (int) Math.round(Math.cos(a) * d);
                int pz = cz + (int) Math.round(Math.sin(a) * d);
                for (int w = -1; w <= 1; w++) {
                    int wx = px + (selonX ? 0 : w);
                    int wz = pz + (selonX ? w : 0);
                    put(wx, y, wz, PLANCHE);
                    for (int dy = 1; dy <= 3; dy++) put(wx, y + dy, wz, AIR);
                    if (w != 0) put(wx, y + 1, wz, BARRIERE);
                }
            }
        }
    }

    /** les logis : une salle creusee dans la colonne a chaque etage, et deux cabanes au fond */
    private void cabanes(int cx, int fond, int cz, RandomSource r) {
        for (int i = 0; i < ETAGES.length; i++) salle(cx, cz, fond + ETAGES[i], angle(i), r);
        double rr = rayonA(0) - 1.5;
        for (int i = 0; i < 2; i++) {
            double a = i * 2.9 + 1.1;
            cabane(cx + (int) (Math.cos(a) * rr), fond, cz + (int) (Math.sin(a) * rr), r);
        }
    }

    /**
     * Une salle creusee dans la colonne centrale, ou la passerelle entre par une porte.
     * Les cabanes etaient posees au coeur des piliers, c'est-a-dire enfermees dans la roche :
     * on ne voyait d'elles que rien, et la passerelle s'enfoncait dans la pierre sans ouverture.
     * Ici on vide d'abord, on perce ensuite, et seulement apres on meuble.
     */
    private void salle(int cx, int cz, int y, double a, RandomSource r) {
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 13) continue;
                put(cx + dx, y, cz + dz, PLANCHE);
                for (int dy = 1; dy <= 4; dy++) put(cx + dx, y + dy, cz + dz, AIR);
                put(cx + dx, y + 5, cz + dz, DALLE);
            }
        boolean selonX = Math.abs(Math.cos(a)) > 0.5;
        for (int d = 2; d <= PILIER_R + 1; d++)
            for (int w = -1; w <= 1; w++) {
                int bx = cx + (int) Math.round(Math.cos(a) * d) + (selonX ? 0 : w);
                int bz = cz + (int) Math.round(Math.sin(a) * d) + (selonX ? w : 0);
                put(bx, y, bz, PLANCHE);
                for (int dy = 1; dy <= 3; dy++) put(bx, y + dy, bz, AIR);
            }
        for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
            for (int dy = 1; dy <= 4; dy++) put(cx + c[0], y + dy, cz + c[1], POUTRE);
        put(cx - 1, y + 1, cz - 2, r.nextBoolean() ? Blocks.CHEST.defaultBlockState() : Blocks.BARREL.defaultBlockState());
        put(cx + 1, y + 1, cz - 2, Blocks.CRAFTING_TABLE.defaultBlockState());
        put(cx, y + 4, cz, LANTERNE_HAUTE);
    }

    private void cabane(int px, int y, int pz, RandomSource r) {
        int lx = 3, lz = 3;
        // on degage d'abord : posee telle quelle contre la paroi, la cabane finissait a demi enterree
        for (int dx = -lx - 1; dx <= lx + 1; dx++)
            for (int dz = -lz - 1; dz <= lz + 1; dz++)
                for (int dy = 0; dy <= 4; dy++) put(px + dx, y + dy, pz + dz, AIR);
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
            // le rayon le plus serre des deux etages reliés : une echelle est une colonne droite,
            // elle ne peut pas suivre une paroi qui se resserre en montant
            double rr = Math.min(rayonA(niv[i]), rayonA(niv[i + 1])) - 1;
            int px = cx + (int) Math.round(Math.cos(a) * rr);
            int pz = cz + (int) Math.round(Math.sin(a) * rr);
            Direction face = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a))
                    ? (Math.cos(a) > 0 ? Direction.WEST : Direction.EAST)
                    : (Math.sin(a) > 0 ? Direction.NORTH : Direction.SOUTH);
            for (int y = fond + niv[i]; y <= fond + niv[i + 1]; y++) {
                put(px, y, pz, AIR);                                   // on degage avant de poser
                put(px - face.getStepX(), y, pz - face.getStepZ(), PLANCHE);
                put(px, y, pz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, face));
                put(px + face.getStepZ(), y, pz + face.getStepX(), ECHAFAUD);
            }
            // L'echelle est droite, la paroi non : plus bas, la galerie est plus loin du centre que
            // le pied de l'echelle. Sans ce petit palier, on descendait et on tombait dans le vide.
            palier(cx, fond + niv[i], cz, a, rr, rayonA(niv[i]) - 3);
            palier(cx, fond + niv[i + 1], cz, a, rr, rayonA(niv[i + 1]) - 3);
        }
    }

    /** un bout de plancher radial, du rayon d1 au rayon d2, large de trois */
    private void palier(int cx, int y, int cz, double a, double d1, double d2) {
        boolean selonX = Math.abs(Math.cos(a)) > 0.5;
        for (int d = (int) Math.round(Math.min(d1, d2)); d <= (int) Math.round(Math.max(d1, d2)); d++)
            for (int w = -1; w <= 1; w++) {
                int px = cx + (int) Math.round(Math.cos(a) * d) + (selonX ? 0 : w);
                int pz = cz + (int) Math.round(Math.sin(a) * d) + (selonX ? w : 0);
                put(px, y, pz, PLANCHE);
                for (int dy = 1; dy <= 3; dy++) put(px, y + dy, pz, AIR);
            }
    }

    /** des lanternes pendues au plafond et posees sur les rambardes */
    private void lanternes(int cx, int fond, int cz, RandomSource r) {
        for (int k = 0; k < 26; k++) {
            int dx = r.nextInt(RAYON * 2) - RAYON, dz = r.nextInt(RAYON * 2) - RAYON;
            if (dansPilier(dx, dz)) continue;
            int y = fond + FOND - 1 - r.nextInt(6);
            // sous le plafond le gouffre est au plus etroit : au rayon d'avant, la chaine
            // et sa lanterne etaient noyees dans la roche
            double rr = rayonA(y - fond) - 1;
            if (dx * dx + dz * dz > rr * rr) continue;
            put(cx + dx, y, cz + dz, CHAINE);
            put(cx + dx, y - 1, cz + dz, CHAINE);
            put(cx + dx, y - 2, cz + dz, LANTERNE_HAUTE);
        }
        for (int i = 0; i < ETAGES.length; i++) {
            double depart = i * 1.6;
            for (double a = depart; a < depart + Math.PI * 1.35; a += 0.38) {
                int px = cx + (int) Math.round(Math.cos(a) * rayonA(ETAGES[i]));
                int pz = cz + (int) Math.round(Math.sin(a) * rayonA(ETAGES[i]));
                put(px, fond + ETAGES[i] + 2, pz, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    /** de combien le puits d'entree est decale du centre : l'autotest a besoin de le viser */
    public static int decalagePuits() {
        return (int) Math.round(rayonA(ETAGES[ETAGES.length - 1]) - 2);
    }

    /** le puits d'entree, qui s'arrete au sol a son propre aplomb */
    private void puits(int cx, int yHaut, int cz) {
        // il descend au-dessus de la galerie du haut, et s'arrete un bloc plus haut qu'elle :
        // creuse jusqu'a son niveau, il perçait le plancher sur lequel il faut arriver.
        int px = cx + decalagePuits(), pz = cz;
        int sol = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, px, pz) - 1;
        if (sol <= yHaut + 4) return;
        for (int y = yHaut + 1; y <= sol; y++) {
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
        for (int dx = -1; dx <= 1; dx++)                    // le palier d'arrivee, dans la galerie
            for (int dz = -1; dz <= 1; dz++) put(px + dx, yHaut, pz + dz, PLANCHE);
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
            int e = r.nextInt(ETAGES.length);
            boolean auFond = i % 5 == 0;
            int y = auFond ? fond + 1 : fond + ETAGES[e] + 1;
            double a = r.nextDouble() * Math.PI * 2;
            double d = PILIER_R + 1 + (rayonA(auFond ? 0 : ETAGES[e]) - PILIER_R - 3) * r.nextDouble();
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
