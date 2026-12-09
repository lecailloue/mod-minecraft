package net.ringsofash.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.ringsofash.data.Contracts.Contrat;
import net.ringsofash.data.Contracts.Kind;
import net.ringsofash.data.Contracts.Obj;
import net.ringsofash.world.MapData;
import net.ringsofash.world.Towns;

import java.util.ArrayList;
import java.util.List;

/**
 * Le carnet de contrats d'un joueur : ce qu'il a accepte, ou il en est, et ce qui se passe
 * quand il rend son travail.
 *
 * Les quatre genres d'objectif se suivent de quatre manieres differentes. Abattre se compte
 * a la mort de la bete ; parler et explorer se cochent une fois pour toutes ; rapporter ne
 * se compte pas du tout, on regarde simplement l'inventaire au moment de la remise, ce qui
 * evite de surveiller chaque objet ramasse ou jete.
 */
public final class ContractLog {
    private ContractLog() {}

    /** a quelle distance d'un lieu on considere qu'on y est */
    private static final int PORTEE_LIEU = 72;

    public static void register(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(ContractLog::onDeath);
        NeoForge.EVENT_BUS.addListener(ContractLog::onTick);
    }

    // ------------------------------------------------------------------ accepter, abandonner
    public static void accepter(ServerPlayer p, String id) {
        PlayerLore lore = ModData.lore(p);
        Contrat c = Contracts.get(id);
        if (c == null || !Contracts.offert(lore, c)) return;
        if (lore.contratsActifs.size() >= 8) {
            p.displayClientMessage(Component.literal("Vous portez déjà huit contrats. Rendez-en un d'abord.").withStyle(ChatFormatting.RED), true);
            return;
        }
        lore.contratsActifs.put(id, new int[c.objs().size()]);
        for (ItemStack s : c.fourni()) net.ringsofash.world.Travel.give(p, s.copy());
        // les contrats d'expedition font batir leur cache pour de bon, et posent un repere sur la carte
        for (Obj o : c.objs()) {
            if (o.kind() != Kind.TROUVER || o.cache().isEmpty()) continue;
            var ca = net.ringsofash.world.Caches.get(o.cache());
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(o.cible()));
            net.minecraft.core.BlockPos ou = net.ringsofash.world.Caches.assure(p.serverLevel(), o.cache(), new ItemStack(item));
            if (ou == null || ca == null) continue;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,
                    new Net.AddMarker(ou.getX(), ou.getZ(), c.titre(), 0xE0A030));
            p.displayClientMessage(Component.literal(ca.indice() + " Un repère est posé sur votre carte.").withStyle(ChatFormatting.AQUA), false);
        }
        p.displayClientMessage(Component.literal("Contrat accepté : " + c.titre()).withStyle(ChatFormatting.GOLD), false);
        if (c.voyage())
            p.displayClientMessage(Component.literal("À rendre à " + nom(c.rendu()) + ".").withStyle(ChatFormatting.YELLOW), false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.0F);
        Net.sync(p);
    }

    public static void abandonner(ServerPlayer p, String id) {
        PlayerLore lore = ModData.lore(p);
        if (lore.contratsActifs.remove(id) == null) return;
        Contrat c = Contracts.get(id);
        p.displayClientMessage(Component.literal("Contrat abandonné" + (c == null ? "" : " : " + c.titre())).withStyle(ChatFormatting.GRAY), false);
        Net.sync(p);
    }

    // ------------------------------------------------------------------ avancement
    /** combien d'exemplaires de cet objet le joueur porte sur lui */
    public static int enMain(Player p, String itemId) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(itemId));
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** l'avancement d'un objectif, tel qu'on doit l'afficher */
    public static int avancement(Player p, Contrat c, int[] etat, int i) {
        Obj o = c.objs().get(i);
        if (o.kind() == Kind.RAPPORTER || o.kind() == Kind.TROUVER) return Math.min(o.n(), enMain(p, o.cible()));
        return i < etat.length ? Math.min(o.n(), etat[i]) : 0;
    }

    public static boolean complet(Player p, Contrat c, int[] etat) {
        for (int i = 0; i < c.objs().size(); i++)
            if (avancement(p, c, etat, i) < c.objs().get(i).n()) return false;
        return true;
    }

    /** fait avancer un objectif et previent le joueur quand il franchit un palier */
    private static void pousse(ServerPlayer p, String id, int[] etat, int i, int ajout) {
        Contrat c = Contracts.get(id);
        if (c == null || i >= etat.length) return;
        Obj o = c.objs().get(i);
        if (etat[i] >= o.n()) return;
        etat[i] = Math.min(o.n(), etat[i] + ajout);
        boolean fini = etat[i] >= o.n();
        p.displayClientMessage(Component.literal((fini ? "✔ " : "") + o.texte() + " (" + etat[i] + "/" + o.n() + ")")
                .withStyle(fini ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        if (fini && complet(p, c, etat)) {
            p.displayClientMessage(Component.literal("« " + c.titre() + " » est prêt : rendez-vous à " + nom(c.rendu()) + ".").withStyle(ChatFormatting.GOLD), false);
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.5F, 1.6F);
        }
        Net.sync(p);
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        Entity mort = e.getEntity();
        String type = EntityType.getKey(mort.getType()).toString();
        Story.onKill(p, type);
        PlayerLore lore = ModData.lore(p);
        for (var en : lore.contratsActifs.entrySet()) {
            Contrat c = Contracts.get(en.getKey());
            if (c == null) continue;
            for (int i = 0; i < c.objs().size(); i++) {
                Obj o = c.objs().get(i);
                if (o.kind() == Kind.TUER && o.cible().equals(type)) pousse(p, en.getKey(), en.getValue(), i, 1);
            }
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
        PlayerLore lore = ModData.lore(p);
        // l'histoire se verifie meme sans contrat en cours : un rapport ou un jalon ne previent personne
        verifieHistoire(p, lore);
        if (lore.contratsActifs.isEmpty()) return;
        int px = p.getBlockX(), pz = p.getBlockZ();
        for (var en : lore.contratsActifs.entrySet()) {
            Contrat c = Contracts.get(en.getKey());
            if (c == null) continue;
            for (int i = 0; i < c.objs().size(); i++) {
                Obj o = c.objs().get(i);
                if (o.kind() != Kind.EXPLORER || en.getValue()[i] > 0) continue;
                int[] lieu = MapData.place(o.cible());
                if (lieu == null) continue;
                long dx = px - lieu[0], dz = pz - lieu[1];
                if (dx * dx + dz * dz <= (long) PORTEE_LIEU * PORTEE_LIEU) pousse(p, en.getKey(), en.getValue(), i, 1);
            }
        }
    }

    /** l'histoire regarde ses lieux elle-meme, puis se demande si le chapitre est plein */
    private static void verifieHistoire(ServerPlayer p, PlayerLore lore) {
        var ch = Story.courant(lore);
        if (ch == null) return;
        int px = p.getBlockX(), pz = p.getBlockZ();
        for (int i = 0; i < ch.objs().size(); i++) {
            Obj o = ch.objs().get(i);
            if (o.kind() != Kind.EXPLORER) continue;
            int[] lieu = MapData.place(o.cible());
            if (lieu == null) continue;
            long dx = px - lieu[0], dz = pz - lieu[1];
            if (dx * dx + dz * dz <= (long) PORTEE_LIEU * PORTEE_LIEU) Story.onLieu(p, o.cible());
        }
        Story.verifie(p, lore);
    }

    /** appele quand le joueur parle a l'ancien d'un village : coche les objectifs « parler » */
    public static void parle(ServerPlayer p, String ville) {
        Story.onParle(p, ville);
        PlayerLore lore = ModData.lore(p);
        for (var en : lore.contratsActifs.entrySet()) {
            Contrat c = Contracts.get(en.getKey());
            if (c == null) continue;
            for (int i = 0; i < c.objs().size(); i++) {
                Obj o = c.objs().get(i);
                if (o.kind() == Kind.PARLER && o.cible().equals(ville) && en.getValue()[i] == 0)
                    pousse(p, en.getKey(), en.getValue(), i, 1);
            }
        }
    }

    // ------------------------------------------------------------------ rendre
    /** les contrats que le joueur peut rendre dans ce village, maintenant */
    public static List<Contrat> aRendre(Player p, String ville) {
        PlayerLore lore = ModData.lore(p);
        List<Contrat> l = new ArrayList<>();
        for (var en : lore.contratsActifs.entrySet()) {
            Contrat c = Contracts.get(en.getKey());
            if (c != null && c.rendu().equals(ville) && complet(p, c, en.getValue())) l.add(c);
        }
        return l;
    }

    public static void rendre(ServerPlayer p, String id) {
        PlayerLore lore = ModData.lore(p);
        Contrat c = Contracts.get(id);
        int[] etat = lore.contratsActifs.get(id);
        if (c == null || etat == null) return;
        String ici = Towns.key(p.getBlockX(), p.getBlockZ());
        if (!c.rendu().equals(ici)) {
            p.displayClientMessage(Component.literal("Ce contrat se rend à " + nom(c.rendu()) + ".").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!complet(p, c, etat)) return;

        // on prend ce qui etait demande
        for (Obj o : c.objs()) {
            if (o.kind() != Kind.RAPPORTER && o.kind() != Kind.TROUVER) continue;
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(o.cible()));
            int reste = o.n();
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && reste > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.is(item)) continue;
                int pris = Math.min(reste, s.getCount());
                s.shrink(pris);
                reste -= pris;
            }
        }

        lore.contratsActifs.remove(id);
        lore.contratsFinis.add(id);

        for (ItemStack s : c.prix()) net.ringsofash.world.Travel.give(p, s.copy());
        if (c.pieces() > 0) net.ringsofash.world.Travel.give(p, Contracts.piece(c.peuple(), c.pieces()));
        if (c.xp() > 0) Jobs.addXp(p, Jobs.Job.WARRIOR, c.xp());

        p.displayClientMessage(Component.literal("« " + c.fin() + " »").withStyle(ChatFormatting.GREEN), false);
        p.displayClientMessage(Component.literal("Contrat rendu : " + c.titre()).withStyle(ChatFormatting.GOLD), false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6F, 1.2F);
        if (c.rep() > 0) Rep.add(p, c.peuple(), c.rep(), "contrat rendu");
        // rendre un contrat a un autre peuple que celui qui l'a donne les rapproche tous les deux
        People hote = Towns.owner(p.getBlockX(), p.getBlockZ());
        if (hote != null && hote != c.peuple() && c.rep() > 0) Rep.add(p, hote, Math.max(1, c.rep() / 2), "service rendu");
        Net.sync(p);
    }

    // ------------------------------------------------------------------ noms
    private static final java.util.Map<String, String> NOMS = java.util.Map.of(
            "comte", "la Comté",
            "fondcombe", "Fondcombe",
            "edoras", "Edoras",
            "gouffre_de_helm", "le Gouffre de Helm",
            "minas_terith", "Minas Tirith",
            "esgaroth", "Esgaroth",
            "argonath", "l'Argonath",
            "montagne_solitaire", "la Montagne Solitaire");

    public static String nom(String cle) { return NOMS.getOrDefault(cle, cle); }
}
