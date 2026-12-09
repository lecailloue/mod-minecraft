package net.ringsofash.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.ringsofash.data.Contracts.Kind;
import net.ringsofash.data.Contracts.Obj;
import net.ringsofash.gen.Reg;

import java.util.ArrayList;
import java.util.List;

/**
 * La quete principale, en chapitres qui s'enchainent.
 *
 * Le joueur n'en a qu'un a la fois : le chapitre courant s'affiche en tete du journal, et des que
 * ses objectifs sont remplis il se ferme tout seul, paie sa recompense et ouvre le suivant. Rien
 * a accepter, rien a rendre : c'est l'histoire qui avance, pas un contrat qu'on prend.
 *
 * Trois chapitres ne se terminent pas par un objectif ordinaire mais par un jalon du vieux
 * compteur d'histoire (PlayerLore.quest), celui que posent les evenements du jeu : trouver
 * l'Anneau, le jeter dans le cratere, abattre le Seigneur de Cendre. Ils restent la source de
 * verite ; les chapitres ne font que les attendre.
 */
public final class Story {
    private Story() {}

    public record Chapitre(String titre, String texte, String indice, List<Obj> objs,
                           List<ItemStack> prix, int rep) {}

    private static List<Chapitre> chapitres;

    private static Obj tuer(String e, int n, String t) { return new Obj(Kind.TUER, e, n, t, ""); }
    private static Obj rapporter(Item i, int n, String t) { return new Obj(Kind.RAPPORTER, Contracts.id(i), n, t, ""); }
    private static Obj parler(String v, String t) { return new Obj(Kind.PARLER, v, 1, t, ""); }
    private static Obj explorer(String v, String t) { return new Obj(Kind.EXPLORER, v, 1, t, ""); }
    private static Obj jalon(int n, String t) { return new Obj(Kind.JALON, String.valueOf(n), 1, t, ""); }

    private static ItemStack st(java.util.function.Supplier<? extends Item> s, int n) { return new ItemStack(s.get(), n); }

    private static void c(List<Chapitre> l, String titre, String texte, String indice,
                          List<Obj> objs, List<ItemStack> prix, int rep) {
        l.add(new Chapitre(titre, texte, indice, objs, prix, rep));
    }

    private static List<Chapitre> batir() {
        List<Chapitre> l = new ArrayList<>();

        c(l, "L'arrivée",
                "Vous vous réveillez aux abords de la Comté, un anneau de semi-homme au doigt et aucun souvenir du chemin. "
                        + "Les gens d'ici sont accueillants, et leur ancien sait toujours quelque chose.",
                "« Allez donc voir l'ancien de la Comté. »",
                List.of(parler("comte", "Parler à l'ancien de la Comté")),
                List.of(st(Reg.WAYBREAD, 4), st(Reg.HALFLING_STEW, 2)), 3);

        c(l, "Les routes ne sont plus sûres",
                "L'ancien ne vous croira utile que si vous l'êtes. Des gobelins descendent des collines depuis des mois, "
                        + "et personne dans la Comté ne sait tenir une lame.",
                "« Débarrassez-nous des gobelins, et nous parlerons. »",
                List.of(tuer("ringsofash:goblin", 8, "Abattre 8 gobelins"),
                        tuer("ringsofash:warg", 2, "Abattre 2 wargs")),
                List.of(st(Reg.MAN_DAGGER, 1), st(Reg.HEALING_BALM, 2)), 4);

        c(l, "La vallée cachée",
                "Votre anneau n'est pas un bijou de semi-homme ordinaire, dit l'ancien. Seuls les elfes sauront le lire. "
                        + "Leur vallée est à l'est, loin, et la route traverse des bois que les araignées ont pris.",
                "« Montez à Fondcombe. Les elfes sauront. »",
                List.of(explorer("fondcombe", "Atteindre Fondcombe"),
                        parler("fondcombe", "Parler à l'ancien de Fondcombe")),
                List.of(st(Reg.ELVEN_CLOAK, 1), st(Reg.MIRUVOR, 2)), 5);

        c(l, "Le conseil de Fondcombe",
                "Les elfes reconnaissent l'anneau : un des moindres, disent-ils, mais fait de la même main que les autres. "
                        + "Avant de vous en dire plus ils demandent une offrande, et que les sentiers soient nettoyés.",
                "« Douze clochelunes, et les araignées en moins. »",
                List.of(rapporter(Reg.BI_MOONBELL.get(), 12, "Rapporter 12 clochelunes"),
                        tuer("ringsofash:giant_spider", 5, "Abattre 5 araignées géantes")),
                List.of(st(Reg.ELVEN_DAGGER, 1), st(Reg.NIGHT_PHIAL, 2)), 6);

        c(l, "Les hauts cols",
                "Le vôtre est un anneau mineur. Le grand, celui qui compte, dort au fond des mines naines des Monts de Fer. "
                        + "Pour y arriver il faut passer les hauts cols, et les trolls y règnent la nuit.",
                "« Passez les monts. Les nains vous ouvriront. »",
                List.of(tuer("ringsofash:cave_troll", 3, "Abattre 3 trolls des cavernes"),
                        explorer("montagne_solitaire", "Atteindre la Montagne Solitaire"),
                        parler("montagne_solitaire", "Parler à l'ancien des nains")),
                List.of(st(Reg.DWARVEN_HELMET, 1), st(Reg.DWARF_ALE, 3)), 6);

        c(l, "Sous la montagne",
                "Les nains savent de quoi vous parlez et n'aiment pas en parler. Les galeries profondes sont aux gobelins "
                        + "depuis deux générations ; reprenez-en assez pour qu'on vous laisse descendre.",
                "« Nettoyez les galeries, et la porte du fond s'ouvrira. »",
                List.of(tuer("ringsofash:goblin", 20, "Abattre 20 gobelins"),
                        tuer("ringsofash:goblin_king", 1, "Abattre un roi des gobelins")),
                List.of(st(Reg.MINER_HELMET, 1), st(Reg.STONE_PHIAL, 2)), 7);

        c(l, "L'Anneau de Cendre",
                "Au bout des galeries, une salle que personne n'a ouverte depuis longtemps, et un démon de braise qui la garde. "
                        + "L'Anneau de Cendre est derrière lui.",
                "« L'Anneau est au fond des mines naines, gardé par le feu. »",
                List.of(jalon(1, "Mettre la main sur l'Anneau de Cendre")),
                List.of(st(Reg.EMBER_PHIAL, 2)), 8);

        c(l, "Le poids de l'Anneau",
                "L'Anneau est à vous, et déjà il pèse. Il ne faut pas le garder : il faut le détruire, et pour cela traverser "
                        + "tout le sud. Les cavaliers d'Edoras tiennent la route.",
                "« Descendez à Edoras. Ne montrez l'Anneau à personne. »",
                List.of(explorer("edoras", "Atteindre Edoras"),
                        parler("edoras", "Parler à l'ancien d'Edoras")),
                List.of(st(Reg.ROHAN_HELMET, 1), st(Reg.SMOKED_VENISON, 6)), 7);

        c(l, "Le Gouffre tient",
                "Les orques noirs sont déjà en marche et le Gouffre de Helm est sur leur chemin. On ne vous laissera pas "
                        + "passer tant que la forteresse n'est pas sûre.",
                "« Tenez le Gouffre, et la route du sud s'ouvre. »",
                List.of(explorer("gouffre_de_helm", "Atteindre le Gouffre de Helm"),
                        tuer("ringsofash:war_orc", 15, "Abattre 15 orques noirs")),
                List.of(st(Reg.GONDOR_CHESTPLATE, 1), st(Reg.STRENGTH_RUNE, 1)), 8);

        c(l, "La cité blanche",
                "Minas Tirith regarde le Mordor depuis toujours et n'a jamais aimé ce qu'elle voit. Son intendant veut "
                        + "savoir qui traverse ses terres avec une chose pareille au doigt.",
                "« Présentez-vous à Minas Tirith. »",
                List.of(explorer("minas_terith", "Atteindre Minas Tirith"),
                        parler("minas_terith", "Parler à l'ancien de Minas Tirith"),
                        tuer("ringsofash:orc_chief", 1, "Abattre un chef orque sur la route")),
                List.of(st(Reg.KNIGHT_HELMET, 1), st(Reg.VIGOR_PHIAL, 2)), 9);

        c(l, "La vallée de Morgul",
                "Une seule route monte vers le Mordor, et elle passe sous une citadelle qui brille en vert la nuit. "
                        + "Ce qui en sort ne meurt pas tout à fait.",
                "« Passez sous Minas Morgul, et ne vous arrêtez pas. »",
                List.of(explorer("minas_morgul", "Approcher de Minas Morgul"),
                        tuer("ringsofash:shadow_rider", 5, "Abattre 5 êtres des ombres")),
                List.of(st(Reg.SHADE_PHIAL, 2), st(Reg.LIGHT_PHIAL, 1)), 9);

        c(l, "Sous l'Œil",
                "La plaine de cendre, et au bout la tour. L'Œil balaie la plaine et l'air lui-même brûle. "
                        + "Il faut la longer sans être vu, ou se battre jusqu'au cratère.",
                "« Approchez de Barad-dûr. Tenez-vous dans l'ombre des rochers. »",
                List.of(explorer("barad_dur", "Approcher de Barad-dûr"),
                        tuer("ringsofash:war_orc", 20, "Abattre 20 orques noirs")),
                List.of(st(Reg.ASH_CLOAK, 1), st(Reg.FEATHER_PHIAL, 2)), 10);

        c(l, "Le Mont Funeste",
                "Le cratère est ouvert devant vous. L'Anneau n'a jamais été aussi lourd ni aussi persuasif. "
                        + "Il n'y a qu'un geste à faire, et il est difficile.",
                "« Jetez l'Anneau dans la lave du cratère.  »",
                List.of(jalon(2, "Jeter l'Anneau de Cendre dans la lave")),
                List.of(st(Reg.EMBER_CORE, 1)), 10);

        c(l, "Le Seigneur de Cendre",
                "L'Anneau a fondu, et son maître est sorti de l'ombre pour le réclamer. Le lac s'est figé. "
                        + "Il ne reste qu'à descendre.",
                "« Il vous attend sur le lac figé. »",
                List.of(jalon(3, "Vaincre le Seigneur de Cendre")),
                List.of(), 0);

        return l;
    }

    public static List<Chapitre> tous() {
        if (chapitres == null) chapitres = batir();
        return chapitres;
    }

    public static int nombre() { return tous().size(); }

    /**
     * Le chapitre en cours, ou null quand l'histoire est finie. On en profite pour remettre le
     * tableau d'avancement a la bonne longueur : une sauvegarde faite avant que ce chapitre ne
     * change de nombre d'objectifs le laisserait trop court, et le chapitre deviendrait infini.
     */
    public static Chapitre courant(PlayerLore lore) {
        if (lore.chapitre < 0 || lore.chapitre >= nombre()) return null;
        Chapitre c = tous().get(lore.chapitre);
        if (lore.chapitreAv.length != c.objs().size()) {
            int[] neuf = new int[c.objs().size()];
            System.arraycopy(lore.chapitreAv, 0, neuf, 0, Math.min(neuf.length, lore.chapitreAv.length));
            lore.chapitreAv = neuf;
        }
        return c;
    }

    public static String indice(PlayerLore lore) {
        Chapitre c = courant(lore);
        return c == null ? "« La Hautemarche vous doit sa paix. Vous serez toujours chez vous ici. »" : c.indice();
    }

    // ------------------------------------------------------------------ avancement
    /** l'avancement d'un objectif : rapporter se lit sur l'inventaire, le jalon sur le vieux compteur */
    public static int avancement(Player p, PlayerLore lore, Chapitre c, int i) {
        Obj o = c.objs().get(i);
        if (o.kind() == Kind.RAPPORTER || o.kind() == Kind.TROUVER)
            return Math.min(o.n(), ContractLog.enMain(p, o.cible()));
        if (o.kind() == Kind.JALON) return lore.quest >= Integer.parseInt(o.cible()) ? 1 : 0;
        return i < lore.chapitreAv.length ? Math.min(o.n(), lore.chapitreAv[i]) : 0;
    }

    public static boolean complet(Player p, PlayerLore lore, Chapitre c) {
        for (int i = 0; i < c.objs().size(); i++)
            if (avancement(p, lore, c, i) < c.objs().get(i).n()) return false;
        return true;
    }

    private static void pousse(ServerPlayer p, PlayerLore lore, Chapitre c, int i, int ajout) {
        if (i >= lore.chapitreAv.length) return;
        Obj o = c.objs().get(i);
        if (lore.chapitreAv[i] >= o.n()) return;
        lore.chapitreAv[i] = Math.min(o.n(), lore.chapitreAv[i] + ajout);
        boolean fini = lore.chapitreAv[i] >= o.n();
        p.displayClientMessage(Component.literal((fini ? "✔ " : "") + o.texte() + " (" + lore.chapitreAv[i] + "/" + o.n() + ")")
                .withStyle(fini ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
    }

    /** appele a chaque mort, chaque dialogue, chaque pas : fait avancer le chapitre et le ferme quand il est plein */
    public static void onKill(ServerPlayer p, String type) {
        PlayerLore lore = ModData.lore(p);
        Chapitre c = courant(lore);
        if (c == null) return;
        for (int i = 0; i < c.objs().size(); i++) {
            Obj o = c.objs().get(i);
            if (o.kind() == Kind.TUER && o.cible().equals(type)) pousse(p, lore, c, i, 1);
        }
        verifie(p, lore);
    }

    public static void onParle(ServerPlayer p, String ville) {
        PlayerLore lore = ModData.lore(p);
        Chapitre c = courant(lore);
        if (c == null) return;
        for (int i = 0; i < c.objs().size(); i++) {
            Obj o = c.objs().get(i);
            if (o.kind() == Kind.PARLER && o.cible().equals(ville)) pousse(p, lore, c, i, 1);
        }
        verifie(p, lore);
    }

    public static void onLieu(ServerPlayer p, String lieu) {
        PlayerLore lore = ModData.lore(p);
        Chapitre c = courant(lore);
        if (c == null) return;
        for (int i = 0; i < c.objs().size(); i++) {
            Obj o = c.objs().get(i);
            if (o.kind() == Kind.EXPLORER && o.cible().equals(lieu)) pousse(p, lore, c, i, 1);
        }
        verifie(p, lore);
    }

    /** rien de neuf, mais rapporter et les jalons ne previennent personne : on regarde de temps en temps */
    public static void verifie(ServerPlayer p, PlayerLore lore) {
        Chapitre c = courant(lore);
        if (c == null || !complet(p, lore, c)) return;

        for (Obj o : c.objs()) {
            if (o.kind() != Kind.RAPPORTER) continue;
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

        for (ItemStack s : c.prix()) net.ringsofash.world.Travel.give(p, s.copy());
        lore.chapitre++;
        Chapitre suite = courant(lore);
        lore.chapitreAv = new int[suite == null ? 0 : suite.objs().size()];

        p.displayClientMessage(Component.literal("Chapitre terminé : " + c.titre()).withStyle(ChatFormatting.GOLD), false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.7F, 1.0F);
        if (c.rep() > 0) for (People pp : People.values()) lore.addRep(pp, c.rep() / 2 + 1);
        if (suite != null) {
            p.displayClientMessage(Component.literal("Chapitre suivant : " + suite.titre()).withStyle(ChatFormatting.AQUA), false);
            p.displayClientMessage(Component.literal(suite.indice()).withStyle(ChatFormatting.YELLOW), false);
        } else {
            p.displayClientMessage(Component.literal("L'histoire de la Hautemarche s'achève. Elle vous doit sa paix.").withStyle(ChatFormatting.GOLD), false);
        }
        Net.sync(p);
        // un chapitre peut en remplir un autre d'un coup (un jalon deja franchi) : on enchaine
        if (suite != null && complet(p, lore, suite)) verifie(p, lore);
    }
}
