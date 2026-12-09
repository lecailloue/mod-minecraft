package net.ringsofash.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.ringsofash.RingsOfAsh;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Les caches des contrats d'expedition.
 *
 * Un contrat qui dit « va chercher le cor du guetteur dans la tour en ruine au nord d'Edoras »
 * ne vaut que si la tour existe. Le mod la batit donc pour de bon, a un endroit calcule depuis
 * un lieu connu de la carte, la premiere fois qu'un joueur accepte le contrat. Chaque cache est
 * une petite ruine en surface et un caveau dessous : l'objet est au fond, avec ce qui le garde.
 *
 * La position ne depend que de la cle du contrat, jamais du joueur : deux joueurs cherchent au
 * meme endroit, et le monde garde la trace de ce qui a deja ete bati.
 */
public final class Caches {
    private Caches() {}

    /** une cache : lieu d'ancrage, ecart en x et z, allure, et de quoi elle est gardee */
    public record Cache(String ancre, int dx, int dz, int allure, String garde, int nbGardes, String indice) {}

    public static final int RUINE = 0, CAIRN = 1, CAVEAU = 2, CAMP = 3;

    private static final Map<String, Cache> TABLE = new LinkedHashMap<>();

    private static void c(String cle, String ancre, int dx, int dz, int allure, String garde, int n, String indice) {
        TABLE.put(cle, new Cache(ancre, dx, dz, allure, garde, n, indice));
    }

    static {
        c("cor_guetteur", "edoras", 0, -340, RUINE, "ringsofash:dead_soldier", 3,
                "La tour de guet en ruine, au nord d'Edoras.");
        c("sceau_nain", "montagne_solitaire", -290, 180, CAVEAU, "ringsofash:goblin", 4,
                "Une galerie effondree, au sud-ouest de la Montagne Solitaire.");
        c("pierre_vision", "argonath", 150, -260, CAVEAU, "ringsofash:cave_thief", 3,
                "Un caveau sous les falaises, au nord-est de l'Argonath.");
        c("registre_mine", "gouffre_de_helm", -250, -210, RUINE, "ringsofash:goblin", 5,
                "Un poste eboule, au nord-ouest du Gouffre.");
        c("broche_elfique", "fondcombe", 260, 190, CAIRN, "ringsofash:giant_spider", 3,
                "Un cairn sous les arbres, au sud-est de Fondcombe.");
        c("clef_runique", "comte", 330, -270, CAIRN, "ringsofash:warg", 3,
                "Un tertre isole, au nord-est de la Comte.");
        c("parchemin_ancien", "esgaroth", -220, 300, CAMP, "ringsofash:orc", 5,
                "Un campement abandonne, au sud-ouest d'Esgaroth.");
        c("dent_dragon", "minas_terith", 300, -330, CAVEAU, "ringsofash:war_orc", 5,
                "Une crypte dans les collines, au nord-est de Minas Tirith.");
    }

    public static Cache get(String cle) { return TABLE.get(cle); }

    public static java.util.Set<String> cles() { return TABLE.keySet(); }

    // ------------------------------------------------------------------ ou creuser
    /**
     * Le point exact : l'ecart depuis le lieu d'ancrage, puis on s'ecarte en spirale jusqu'a
     * trouver de la terre ferme au-dessus du niveau de la mer. Sans cela une cache tomberait
     * parfois dans un lac ou dans le flanc d'une montagne.
     */
    public static BlockPos pos(ServerLevel l, String cle) {
        Cache c = TABLE.get(cle);
        if (c == null) return null;
        int[] p = MapData.place(c.ancre());
        if (p == null) return null;
        int bx = p[0] + c.dx(), bz = p[1] + c.dz();
        for (int r = 0; r <= 96; r += 8) {
            for (int a = 0; a < (r == 0 ? 1 : 12); a++) {
                double t = a * Math.PI / 6;
                int x = bx + (int) (Math.cos(t) * r), z = bz + (int) (Math.sin(t) * r);
                l.getChunk(x >> 4, z >> 4);
                int y = l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (y <= MapData.SEA + 2) continue;
                BlockState sol = l.getBlockState(new BlockPos(x, y - 1, z));
                if (!sol.isSolid()) continue;
                if (!l.getFluidState(new BlockPos(x, y, z)).isEmpty()) continue;
                return new BlockPos(x, y, z);
            }
        }
        return new BlockPos(bx, l.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, bx, bz), bz);
    }

    // ------------------------------------------------------------------ memoire du monde
    /** ce que le monde retient : quelles caches sont deja baties */
    public static class Faites extends SavedData {
        public final java.util.Set<String> faites = new java.util.LinkedHashSet<>();

        public static Faites load(CompoundTag t, HolderLookup.Provider p) {
            Faites f = new Faites();
            for (String s : t.getAllKeys()) if (t.getBoolean(s)) f.faites.add(s);
            return f;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
            for (String s : faites) t.putBoolean(s, true);
            return t;
        }
    }

    private static Faites memoire(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Faites::new, Faites::load, null), "ringsofash_caches");
    }

    // ------------------------------------------------------------------ batir
    /**
     * Batit la cache si elle ne l'est pas encore et depose l'objet au fond. Si elle existe deja
     * mais que le coffre ne contient plus l'objet (un autre joueur est passe), on l'y remet :
     * un contrat ne doit jamais devenir impossible.
     */
    public static BlockPos assure(ServerLevel l, String cle, ItemStack objet) {
        Cache c = TABLE.get(cle);
        if (c == null) return null;
        BlockPos p = pos(l, cle);
        if (p == null) return null;
        Faites m = memoire(l);
        RandomSource r = RandomSource.create(cle.hashCode() * 31L + 7);
        if (!m.faites.contains(cle)) {
            batir(l, p, c, r);
            m.faites.add(cle);
            m.setDirty();
            RingsOfAsh.LOGGER.info("[CACHE] " + cle + " batie en " + p);
        }
        depose(l, p, objet);
        return p;
    }

    /** le coffre est toujours trois blocs sous le sol, au centre du caveau */
    private static BlockPos coffre(BlockPos p) { return p.offset(0, -5, 0); }

    private static void depose(ServerLevel l, BlockPos p, ItemStack objet) {
        if (objet.isEmpty()) return;
        if (!(l.getBlockEntity(coffre(p)) instanceof Container cont)) return;
        for (int i = 0; i < cont.getContainerSize(); i++)
            if (ItemStack.isSameItem(cont.getItem(i), objet)) return;
        for (int i = 0; i < cont.getContainerSize(); i++) {
            if (cont.getItem(i).isEmpty()) { cont.setItem(i, objet.copy()); cont.setChanged(); return; }
        }
    }

    private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
        l.setBlock(new BlockPos(x, y, z), s, 2);
    }

    private static BlockState mousse(RandomSource r) {
        return r.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
    }

    private static void batir(ServerLevel l, BlockPos p, Cache c, RandomSource r) {
        int x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) l.getChunk((x0 + dx * 16) >> 4, (z0 + dz * 16) >> 4);

        // ---- le caveau : une salle de cinq sur cinq, cinq blocs sous le sol
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                for (int dy = -6; dy <= -2; dy++) {
                    boolean bord = Math.abs(dx) == 2 || Math.abs(dz) == 2 || dy == -6 || dy == -2;
                    set(l, x0 + dx, y0 + dy, z0 + dz, bord ? mousse(r) : Blocks.AIR.defaultBlockState());
                }
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) set(l, x0 + dx, y0 - 6, z0 + dz, Blocks.STONE_BRICKS.defaultBlockState());

        // le puits qui y mene, bouche en surface par des gravats
        for (int dy = -1; dy >= -2; dy--) set(l, x0, y0 + dy, z0, Blocks.AIR.defaultBlockState());
        set(l, x0, y0, z0, Blocks.GRAVEL.defaultBlockState());

        // ---- le coffre et ce qui traine autour
        set(l, x0, y0 - 5, z0, Blocks.BARREL.defaultBlockState());
        if (l.getBlockEntity(coffre(p)) instanceof Container cont) {
            cont.setItem(1, new ItemStack(Blocks.TORCH.asItem(), 4));
            cont.setItem(2, new ItemStack(net.minecraft.world.item.Items.BONE, 2 + r.nextInt(4)));
            if (r.nextBoolean()) cont.setItem(3, new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET, 1 + r.nextInt(6)));
            cont.setChanged();
        }
        for (int i = 0; i < 6; i++) {
            int dx = r.nextInt(3) - 1, dz = r.nextInt(3) - 1, dy = -5 + r.nextInt(2);
            if (dx == 0 && dz == 0) continue;
            if (l.getBlockState(new BlockPos(x0 + dx, y0 + dy, z0 + dz)).isAir())
                set(l, x0 + dx, y0 + dy, z0 + dz, Blocks.COBWEB.defaultBlockState());
        }

        // ---- l'allure en surface : c'est elle qui se voit de loin
        switch (c.allure()) {
            case CAIRN -> {
                for (int dy = 0; dy < 4; dy++) {
                    int rr = 2 - dy / 2;
                    for (int dx = -rr; dx <= rr; dx++)
                        for (int dz = -rr; dz <= rr; dz++)
                            if (dx * dx + dz * dz <= rr * rr + 1 && !(dx == 0 && dz == 0 && dy == 0))
                                set(l, x0 + dx, y0 + dy, z0 + dz, mousse(r));
                }
                set(l, x0, y0 + 4, z0, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
            }
            case CAVEAU -> {
                // une bouche de pierre a flanc de terrain, deux colonnes et un linteau
                for (int dx = -2; dx <= 2; dx++) set(l, x0 + dx, y0, z0 - 2, mousse(r));
                for (int dy = 1; dy <= 3; dy++) {
                    set(l, x0 - 2, y0 + dy, z0 - 2, mousse(r));
                    set(l, x0 + 2, y0 + dy, z0 - 2, mousse(r));
                }
                for (int dx = -2; dx <= 2; dx++) set(l, x0 + dx, y0 + 4, z0 - 2, Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
            case CAMP -> {
                for (int dx = -3; dx <= 3; dx++)
                    for (int dz = -3; dz <= 3; dz++)
                        if ((Math.abs(dx) == 3 || Math.abs(dz) == 3) && r.nextInt(3) != 0)
                            set(l, x0 + dx, y0, z0 + dz, Blocks.COBBLESTONE_WALL.defaultBlockState());
                set(l, x0 + 2, y0, z0 + 2, Blocks.CAMPFIRE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
            }
            default -> {
                // une base de tour eventree : des pans de mur, des breches, des gravats
                for (int dy = 0; dy < 5; dy++) {
                    for (int dx = -3; dx <= 3; dx++)
                        for (int dz = -3; dz <= 3; dz++) {
                            if (Math.abs(dx) != 3 && Math.abs(dz) != 3) continue;
                            if (r.nextInt(8) < dy + 1) continue;          // le haut s'est ecroule le premier
                            set(l, x0 + dx, y0 + dy, z0 + dz, mousse(r));
                        }
                }
                for (int i = 0; i < 10; i++)
                    set(l, x0 + r.nextInt(7) - 3, y0, z0 + r.nextInt(7) - 3,
                            r.nextBoolean() ? Blocks.COBBLESTONE_SLAB.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                set(l, x0, y0, z0, Blocks.GRAVEL.defaultBlockState());
            }
        }

        // ---- les gardiens, dans le caveau
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getOptional(net.minecraft.resources.ResourceLocation.parse(c.garde())).orElse(null);
        if (type != null) {
            for (int i = 0; i < c.nbGardes(); i++) {
                var m = type.create(l);
                if (!(m instanceof net.minecraft.world.entity.Mob mob)) continue;
                double ax = x0 + r.nextInt(3) - 1, az = z0 + r.nextInt(3) - 1;
                mob.moveTo(ax + 0.5, y0 - 5, az + 0.5, r.nextFloat() * 360F, 0F);
                mob.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(ax, y0 - 5, az)), MobSpawnType.STRUCTURE, null);
                mob.setPersistenceRequired();
                mob.restrictTo(new BlockPos(x0, y0 - 5, z0), 20);
                l.addFreshEntity(mob);
            }
        }
    }

    /** la direction du lieu d'ancrage vers la cache, en clair */
    public static String direction(int dx, int dz) {
        String ns = dz < -60 ? "nord" : dz > 60 ? "sud" : "";
        String eo = dx > 60 ? "est" : dx < -60 ? "ouest" : "";
        if (ns.isEmpty() && eo.isEmpty()) return "tout près";
        if (ns.isEmpty()) return "à l'" + eo;
        if (eo.isEmpty()) return "au " + ns;
        return "au " + ns + "-" + eo;
    }
}
