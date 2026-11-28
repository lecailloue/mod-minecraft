package net.ringsofash.client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.ringsofash.world.MapData;

/**
 * Ce que le joueur a vu du monde.
 *
 * La carte ne sait rien au depart : elle est blanche. Chaque morceau de terrain que le
 * joueur traverse est releve dans le vrai monde — pas dans le generateur — et retenu
 * sous forme d'une couleur par chunk. On repasse regulierement sur les chunks tout
 * proches, si bien qu'une maison batie ou une foret abattue finit par se voir.
 *
 * Tout est garde dans un fichier a cote de la sauvegarde, pour que la decouverte reste
 * acquise d'une partie a l'autre.
 */
public final class MapMemory {
    private MapMemory() {}

    /** couleur retenue pour chaque chunk, par sa cle de position */
    private static final Map<Long, int[]> SEEN = new HashMap<>();
    /** les chunks qui viennent de changer, que la carte doit repeindre */
    private static final Queue<Long> FRESH = new ArrayDeque<>();

    /** les villes ou le joueur a mis les pieds : avant cela, leur nom n'est pas sur la carte */
    private static final java.util.Set<String> VISITED = new java.util.HashSet<>();

    private static String world;
    private static boolean dirty;
    private static int sweep;
    private static boolean revealed;

    /** marque du fichier : il range quatre couleurs par chunk */
    private static final int MAGIC = 0x524F4132;        // quatre couleurs par chunk
    private static final int MAGIC4 = 0x524F4134;       // seize couleurs par chunk
    private static final int MAGIC16 = 0x524F4136;      // une couleur par bloc

    private static final int LOOK = 12;     // on releve jusqu'a 12 chunks autour du joueur
    private static final int BUDGET = 20;   // mais jamais plus de 20 chunks d'un coup
    private static final int REFRESH = 1;   // et on repasse sur les plus proches seulement

    public static void init(IEventBus bus) { bus.addListener(MapMemory::tick); }

    // ------------------------------------------------------------------ ce que la carte lit

    public static boolean known(long key) { return SEEN.containsKey(key); }

    /** la grille de CELLS x CELLS couleurs du chunk, lue ligne par ligne */
    public static int[] color(long key) { return SEEN.get(key); }

    /** une couleur par bloc : seize cases de un bloc par cote */
    public static final int CELLS = 16;
    public static final int CELL = 16 / CELLS;

    public static Iterable<Map.Entry<Long, int[]>> all() { return SEEN.entrySet(); }

    /** un chunk a repeindre, ou null s'il n'y a rien de neuf */
    public static Long nextFresh() { return FRESH.poll(); }

    public static int count() { return SEEN.size(); }

    /** le nom de ce lieu est-il connu ? */
    public static boolean visited(String place) { return revealed || VISITED.contains(place); }

    /** toute la carte est-elle devoilee (/anneaux map) ? */
    public static boolean revealed() { return revealed; }

    // ------------------------------------------------------------------ le releve

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { save(); return; }
        if (!MapScreen.inLands()) return;
        load(mc);
        if (net.ringsofash.data.Net.ClientLore.mapRevealed && !revealed) {
            revealed = true;
            dirty = true;
            MapScreen.forget();
        }
        if (mc.player.tickCount % 2400 == 0) write();     // deux minutes : on met a l'abri
        if (mc.player.tickCount % 10 != 0) return;
        town(mc);

        ChunkPos here = new ChunkPos(mc.player.blockPosition());
        if (here.x != ancreX || here.z != ancreZ) {      // on a change de chunk : on repart du centre
            ancreX = here.x;
            ancreZ = here.z;
            sweep = 0;
        }
        // on avance dans la spirale par petites bouchees : jamais de a-coup
        int[][] ordre = spirale();
        int fait = 0;
        while (fait < BUDGET && sweep < ordre.length) {
            int[] o = ordre[sweep++];
            int cx = here.x + o[0], cz = here.z + o[1];
            long key = ChunkPos.asLong(cx, cz);
            boolean proche = Math.max(Math.abs(o[0]), Math.abs(o[1])) <= REFRESH;
            if (SEEN.containsKey(key) && !proche) continue;         // deja vu et loin : on laisse
            scan(mc.level, cx, cz, key);
            fait++;
        }
        if (sweep >= ordre.length) sweep = 0;            // on recommence un tour
    }

    private static int[][] ordreSpirale;
    private static int ancreX = Integer.MIN_VALUE, ancreZ;

    /** les chunks du voisinage, du plus proche au plus lointain */
    private static int[][] spirale() {
        if (ordreSpirale != null) return ordreSpirale;
        java.util.List<int[]> l = new java.util.ArrayList<>();
        for (int dx = -LOOK; dx <= LOOK; dx++)
            for (int dz = -LOOK; dz <= LOOK; dz++) l.add(new int[]{dx, dz});
        l.sort(java.util.Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        ordreSpirale = l.toArray(new int[0][]);
        return ordreSpirale;
    }

    /** a quelle distance on reconnait un lieu qui n'est pas une ville */
    private static final int APPROCHE = 90;

    /**
     * On retient le lieu ou l'on vient de mettre les pieds : c'est ce qui lui donne son
     * nom sur la carte. Une ville se reconnait des qu'on entre dans son enceinte, un
     * autre lieu quand on s'en approche a une centaine de blocs.
     */
    private static void town(Minecraft mc) {
        if (mc.player == null) return;
        int x = mc.player.getBlockX(), z = mc.player.getBlockZ();
        for (var e : MapData.places().entrySet()) {
            if (VISITED.contains(e.getKey())) continue;
            int r = net.ringsofash.world.Towns.radius(e.getKey());
            if (r <= 0) r = APPROCHE;
            long dx = x - e.getValue()[0], dz = z - e.getValue()[1];
            if (dx * dx + dz * dz <= (long) r * r) { VISITED.add(e.getKey()); dirty = true; }
        }
    }

    /** la couleur d'un chunk : la teinte moyenne de ce qu'on voit du ciel, ombree par le relief */
    private static void scan(Level level, int cx, int cz, long key) {
        if (!level.hasChunk(cx, cz)) return;
        int wx = cx << 4, wz = cz << 4;
        if (!MapData.inside(wx, wz)) return;
        ChunkAccess chunk = level.getChunk(cx, cz);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] cells = new int[CELLS * CELLS];
        boolean any = false;
        // une couleur par case de quatre blocs : de quoi tenir le zoom
        for (int cj = 0; cj < CELLS; cj++) {
            for (int ci = 0; ci < CELLS; ci++) {
                int bx = wx + ci * CELL, bz = wz + cj * CELL;
                int alt = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
                pos.set(bx, alt - 1, bz);
                BlockState st = chunk.getBlockState(pos);
                if (st.isAir()) continue;
                int col = BlockTint.of(st, level, pos);
                // l'ombre du relief : on compare a l'altitude du bloc au nord
                int nord = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx, Math.max(wz, bz - 1));
                float shade = Math.max(0.72F, Math.min(1.22F, 1.0F + (alt - nord) * 0.06F));
                if (alt < MapData.SEA) shade *= Math.max(0.55F, 1.0F - (MapData.SEA - alt) * 0.010F);
                cells[cj * CELLS + ci] = 0xFF000000
                        | (Math.min(255, (int) (((col >> 16) & 255) * shade)) << 16)
                        | (Math.min(255, (int) (((col >> 8) & 255) * shade)) << 8)
                        | Math.min(255, (int) ((col & 255) * shade));
                any = true;
            }
        }
        if (!any) return;
        int[] old = SEEN.put(key, cells);
        if (old == null || !java.util.Arrays.equals(old, cells)) { FRESH.add(key); dirty = true; }
    }

    // ------------------------------------------------------------------ le fichier

    /** un vieux releve grossier s'etale sur la grille fine : chaque case en remplit plusieurs */
    private static int[] grossir(int[] vieux, int cote) {
        int[] cells = new int[CELLS * CELLS];
        int f = CELLS / cote;
        for (int j = 0; j < CELLS; j++)
            for (int i = 0; i < CELLS; i++)
                cells[j * CELLS + i] = vieux[(j / f) * cote + (i / f)];
        return cells;
    }

    private static Path file(String key) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("ringsofash_carte_" + key + ".dat");
    }

    /** un nom de fichier par monde : la sauvegarde locale, ou l'adresse du serveur */
    private static String worldKey(Minecraft mc) {
        String name;
        if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
            var serveur = mc.getSingleplayerServer();
            // le nom seul ne suffit pas : deux mondes peuvent s'appeler pareil.
            // On y joint la graine, qui change a chaque monde recree.
            long graine = serveur.getWorldData().worldGenOptions().seed();
            name = serveur.getWorldData().getLevelName() + "_" + Long.toHexString(graine);
        } else if (mc.getCurrentServer() != null) name = mc.getCurrentServer().ip;
        else name = "inconnu";
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) sb.append(Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : '_');
        return sb.length() > 48 ? sb.substring(0, 48) : sb.toString();
    }

    private static void load(Minecraft mc) {
        String key = worldKey(mc);
        if (key.equals(world)) return;
        SEEN.clear();
        FRESH.clear();
        VISITED.clear();
        world = key;
        dirty = false;
        revealed = net.ringsofash.data.Net.ClientLore.mapRevealed;
        Path p = file(key);
        if (!Files.exists(p)) { MapScreen.forget(); return; }
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(p)))) {
            int first = in.readInt();
            if (first == MAGIC16) {                     // une couleur par bloc
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    long k = in.readLong();
                    int[] cells = new int[256];
                    for (int c = 0; c < 256; c++) cells[c] = in.readInt();
                    SEEN.put(k, cells);
                }
            } else if (first == MAGIC4) {                      // format courant : seize couleurs
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    long k = in.readLong();
                    int[] q = new int[16];
                    for (int c = 0; c < 16; c++) q[c] = in.readInt();
                    SEEN.put(k, grossir(q, 4));
                }
            } else if (first == MAGIC) {                // quatre couleurs : on les etale
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    long k = in.readLong();
                    int[] q = {in.readInt(), in.readInt(), in.readInt(), in.readInt()};
                    SEEN.put(k, grossir(q, 2));
                }
            } else {                                    // une seule couleur
                for (int i = 0; i < first; i++) {
                    long k = in.readLong();
                    int c = in.readInt();
                    int[] cells = new int[CELLS * CELLS];
                    java.util.Arrays.fill(cells, c);
                    SEEN.put(k, cells);
                }
            }
            revealed = in.readBoolean();
            int v = in.readInt();
            for (int i = 0; i < v; i++) VISITED.add(in.readUTF());
        } catch (IOException | RuntimeException ignored) {
            SEEN.clear();
            VISITED.clear();
        }
        MapScreen.forget();      // la carte sera redessinee avec ce qu'on vient de relire
    }

    private static void write() {
        if (world == null || !dirty) return;
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file(world))))) {
            out.writeInt(MAGIC16);
            out.writeInt(SEEN.size());
            for (Map.Entry<Long, int[]> e : SEEN.entrySet()) {
                out.writeLong(e.getKey());
                for (int c : e.getValue()) out.writeInt(c);
            }
            out.writeBoolean(revealed);
            out.writeInt(VISITED.size());
            for (String v : VISITED) out.writeUTF(v);
            dirty = false;
        } catch (IOException ignored) {
            // tant pis : on reperdra la decouverte, ce n'est pas la fin du monde
        }
    }

    /** a la sortie du monde */
    private static void save() {
        if (world == null) return;
        write();
        world = null;
        dirty = false;
        revealed = false;
        net.ringsofash.data.Net.ClientLore.mapRevealed = false;
        SEEN.clear();
        FRESH.clear();
        VISITED.clear();
        BlockTint.clear();
        MapScreen.forget();
    }
}
