package net.ringsofash.data;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.ringsofash.gen.Reg;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Les contrats que les anciens des villages confient aux voyageurs.
 *
 * Un contrat est pris chez l'ancien d'un village et rendu chez un autre : c'est ce qui fait
 * circuler le joueur d'un bout de la Hautemarche a l'autre. Chacun porte un rang (1 a 3) :
 * les premiers sont des corvees de voisinage, les derniers envoient dans les tanieres, les
 * mines a gobelins et jusqu'aux marches du Mordor. Un rang ne s'ouvre qu'avec la reputation
 * et les contrats deja rendus, de sorte qu'un village se decouvre dans l'ordre.
 *
 * Ce fichier ne contient que le catalogue et les regles de deblocage ; le suivi des objectifs
 * et la remise vivent dans ContractState.
 */
public final class Contracts {
    private Contracts() {}

    public enum Kind {
        /** abattre n creatures d'un type donne */
        TUER,
        /** remettre n exemplaires d'un objet : compte sur l'inventaire, consomme a la remise */
        RAPPORTER,
        /** aller parler a l'ancien d'un autre village */
        PARLER,
        /** se rendre sur un lieu de la carte */
        EXPLORER,
        /**
         * Mettre la main sur un objet precis cache dans le monde. A l'acceptation le mod batit
         * la cache pour de bon (voir world.Caches) et pose un repere sur la carte du joueur ;
         * l'objectif se compte ensuite comme un « rapporter », sur l'inventaire.
         */
        TROUVER,
        /** Jalon de la quete principale : le vieux compteur PlayerLore.quest a atteint ce palier. */
        JALON
    }

    /** cible : identifiant d'entite, d'objet, ou cle de lieu selon le genre ; cache : la cle de la cache pour TROUVER */
    public record Obj(Kind kind, String cible, int n, String texte, String cache) {}

    public record Contrat(String id, String ville, String rendu, People peuple, int rang,
                          String titre, String intro, String fin,
                          List<Obj> objs, List<ItemStack> fourni, List<ItemStack> prix,
                          int pieces, int rep, int xp, int repMin, List<String> apres) {

        /** vrai si ce contrat se rend ailleurs qu'ou il a ete pris */
        public boolean voyage() { return !ville.equals(rendu); }
    }

    // ------------------------------------------------------------------ petites fabriques
    private static Obj tuer(String e, int n, String t) { return new Obj(Kind.TUER, e, n, t, ""); }
    private static Obj rapporter(Item i, int n, String t) { return new Obj(Kind.RAPPORTER, id(i), n, t, ""); }
    private static Obj parler(String ville, String t) { return new Obj(Kind.PARLER, ville, 1, t, ""); }
    private static Obj explorer(String lieu, String t) { return new Obj(Kind.EXPLORER, lieu, 1, t, ""); }
    private static Obj trouver(Item i, String cache, String t) { return new Obj(Kind.TROUVER, id(i), 1, t, cache); }

    public static String id(Item i) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).toString(); }

    private static ItemStack st(java.util.function.Supplier<? extends Item> s, int n) { return new ItemStack(s.get(), n); }
    private static ItemStack st(Item i, int n) { return new ItemStack(i, n); }

    /** chaque peuple paie dans sa propre monnaie */
    public static ItemStack piece(People p, int n) {
        Item i = switch (p) {
            case HUMAN -> Reg.GONDOR_COIN.get();
            case ELF -> Reg.ELVEN_COIN.get();
            case DWARF -> Reg.DWARVEN_COIN.get();
            case HALFLING -> Reg.SILVER_COIN.get();
        };
        return new ItemStack(i, n);
    }

    // ------------------------------------------------------------------ le catalogue
    private static Map<String, Contrat> tous;
    private static Map<String, List<Contrat>> parVille;

    private static void ajoute(List<Contrat> l, String id, String ville, String rendu, People peuple, int rang,
                               String titre, String intro, String fin, List<Obj> objs,
                               List<ItemStack> fourni, List<ItemStack> prix, int pieces, int rep, int xp,
                               int repMin, String... apres) {
        l.add(new Contrat(id, ville, rendu, peuple, rang, titre, intro, fin, objs, fourni, prix,
                pieces, rep, xp, repMin, List.of(apres)));
    }

    private static List<Contrat> batir() {
        List<Contrat> l = new ArrayList<>();
        People H = People.HUMAN, E = People.ELF, D = People.DWARF, S = People.HALFLING;

        // ================================================= la Comte (semi-hommes)
        ajoute(l, "comte_1", "comte", "comte", S, 1,
                "Les gobelins du verger",
                "« Des gobelins descendent la nuit et nous volent nos pommes. Ce ne sont pas des guerriers, mais nous ne sommes pas des guerriers non plus. »",
                "« Vous nous avez rendu nos nuits. Tenez, et revenez quand vous voudrez. »",
                List.of(tuer("ringsofash:goblin", 10, "Abattre 10 gobelins")),
                List.of(), List.of(st(Reg.HOBBIT_PIE, 3), st(Reg.BI_PIPEWEED, 4)), 6, 4, 60, -14);

        ajoute(l, "comte_2", "comte", "comte", S, 1,
                "La réserve d'hiver",
                "« L'hiver vient et nos celliers sonnent creux. Du blé, des champignons, et nous dormirons tranquilles. »",
                "« Voilà qui nous mènera jusqu'au printemps. »",
                List.of(rapporter(Items.WHEAT, 24, "Rapporter 24 gerbes de blé"),
                        rapporter(Items.BROWN_MUSHROOM, 12, "Rapporter 12 champignons bruns")),
                List.of(), List.of(st(Reg.HALFLING_STEW, 4), st(Reg.HONEY_CAKE, 2)), 8, 5, 70, -14);

        ajoute(l, "comte_3", "comte", "fondcombe", S, 2,
                "Le colis pour Fondcombe",
                "« Un présent pour les elfes : notre meilleure herbe à pipe. La route est longue et les loups ont faim. Portez-le, et ne l'ouvrez pas. »",
                "« De la part de la Comté ? Vous avez fait bien du chemin. Les nôtres s'en souviendront. »",
                List.of(rapporter(Reg.BI_PIPEWEED.get(), 8, "Livrer 8 herbes à pipe à l'ancien de Fondcombe")),
                List.of(st(Reg.BI_PIPEWEED, 8)), List.of(st(Reg.ELVEN_CORDIAL, 1), st(Reg.WAYBREAD, 6)), 18, 8, 140, -5, "comte_1");

        ajoute(l, "comte_4", "comte", "comte", S, 2,
                "Les loups de la lande",
                "« Des wargs rôdent aux limites de nos champs. Tant qu'ils vivent, personne n'ira plus aux moissons. »",
                "« Nos faucheurs peuvent retourner aux champs. Merci à vous. »",
                List.of(tuer("ringsofash:warg", 6, "Abattre 6 wargs"),
                        rapporter(Reg.WARG_FANG.get(), 3, "Rapporter 3 crocs de warg en preuve")),
                List.of(), List.of(st(Reg.HALFLING_BOOTS, 1)), 20, 9, 160, 5, "comte_1");

        ajoute(l, "comte_5", "comte", "comte", S, 3,
                "Ce qui dort sous la colline",
                "« Un de nos jeunes s'est perdu dans une tanière de trolls et n'en est pas revenu. Allez voir. Et si vous trouvez un troll, faites-en de la pierre. »",
                "« Vous êtes le premier à en revenir. La Comté ne l'oubliera pas. »",
                List.of(tuer("ringsofash:cave_troll", 4, "Abattre 4 trolls des cavernes"),
                        rapporter(Reg.TROLL_TOOTH.get(), 2, "Rapporter 2 dents de troll")),
                List.of(), List.of(st(Reg.ELVEN_ROPE, 1), st(Reg.LIFE_RUNE, 1)), 40, 14, 320, 25, "comte_4");

        // ================================================= Fondcombe (elfes)
        ajoute(l, "fondcombe_1", "fondcombe", "fondcombe", E, 1,
                "Les fleurs de la vallée",
                "« La clochelune ne pousse plus dans nos jardins depuis que l'ombre s'étend. Rapportez-nous-en, et nous la ferons renaître. »",
                "« Chaque fleur que vous rapportez est une nuit de gagnée. »",
                List.of(rapporter(Reg.BI_MOONBELL.get(), 12, "Rapporter 12 clochelunes")),
                List.of(), List.of(st(Reg.NIGHT_PHIAL, 2), st(Reg.MALLORN_LEAF, 3)), 10, 5, 80, -14);

        ajoute(l, "fondcombe_2", "fondcombe", "fondcombe", E, 1,
                "Les araignées des hauteurs",
                "« Les araignées géantes descendent des pentes. Elles n'ont pas toujours été si nombreuses ; quelque chose les pousse. »",
                "« Nos sentiers sont libres. Prenez ceci. »",
                List.of(tuer("ringsofash:giant_spider", 8, "Abattre 8 araignées géantes"),
                        rapporter(Reg.SPIDER_SILK.get(), 6, "Rapporter 6 soies d'araignée")),
                List.of(), List.of(st(Reg.ELVEN_CLOAK, 1)), 14, 7, 120, -10);

        ajoute(l, "fondcombe_3", "fondcombe", "edoras", E, 2,
                "Message aux cavaliers",
                "« Les cavaliers d'Edoras doivent savoir ce que nos guetteurs ont vu à l'est. Allez le leur dire de vive voix : un parchemin se perd, une parole non. »",
                "« Les elfes nous envoient donc un messager. Parlez, nous écoutons. »",
                List.of(parler("edoras", "Parler à l'ancien d'Edoras")),
                List.of(st(Reg.ANCIENT_SCROLL, 1)), List.of(st(Reg.ELVEN_BROOCH, 1), st(Reg.MIRUVOR, 2)), 22, 9, 150, -5, "fondcombe_1");

        ajoute(l, "fondcombe_4", "fondcombe", "fondcombe", E, 2,
                "L'argent de la lune",
                "« Nos forges manquent de lunargent. Il n'en reste que dans les veines profondes, là où la roche est froide. »",
                "« Avec cela nous referons des lames dignes de ce nom. »",
                List.of(rapporter(Reg.LUNARGENT_INGOT.get(), 6, "Rapporter 6 lingots de lunargent")),
                List.of(), List.of(st(Reg.ELVEN_DAGGER, 1), st(Reg.SIGHT_RUNE, 1)), 26, 10, 200, 10, "fondcombe_1");

        ajoute(l, "fondcombe_5", "fondcombe", "fondcombe", E, 3,
                "Ce que la citadelle verte éclaire",
                "« Nous voulons savoir ce qui vit encore à Minas Morgul. Approchez-en, regardez, et revenez. Surtout, revenez. »",
                "« Vous avez vu la lueur verte et vous en êtes revenu. Peu peuvent en dire autant. »",
                List.of(explorer("minas_morgul", "Approcher de Minas Morgul"),
                        tuer("ringsofash:shadow_rider", 3, "Abattre 3 êtres des ombres")),
                List.of(st(Reg.LIGHT_PHIAL, 1)), List.of(st(Reg.ELVEN_LONGBOW, 1), st(Reg.SHADE_PHIAL, 2)), 55, 16, 420, 30, "fondcombe_4");

        // ================================================= Edoras (hommes)
        ajoute(l, "edoras_1", "edoras", "edoras", H, 1,
                "Les chevaux volés",
                "« Des orques ont emmené trois de nos chevaux. Les chevaux sont perdus ; les orques, eux, sont encore à portée de lance. »",
                "« Les chevaux ne reviendront pas, mais justice est faite. »",
                List.of(tuer("ringsofash:orc", 12, "Abattre 12 orques")),
                List.of(), List.of(st(Reg.ROHAN_HELMET, 1)), 12, 6, 110, -14);

        ajoute(l, "edoras_2", "edoras", "edoras", H, 1,
                "La soif de la garde",
                "« Nos gardes montent la nuit entière. Un peu de bière naine et ils tiendront l'hiver. »",
                "« Vous venez de vous faire une garnison d'amis. »",
                List.of(rapporter(Reg.DWARF_ALE.get(), 6, "Rapporter 6 bières naines")),
                List.of(), List.of(st(Reg.SMOKED_VENISON, 6), st(Reg.VIGOR_PHIAL, 1)), 10, 5, 80, -14);

        ajoute(l, "edoras_3", "edoras", "gouffre_de_helm", H, 2,
                "Les armes pour le Gouffre",
                "« Le Gouffre de Helm manque de fer. Menez-leur ces lingots d'acier noir ; la route passe par des collines que les wargs aiment trop. »",
                "« Du fer d'Edoras. Vous l'avez fait passer. Il nous servira. »",
                List.of(rapporter(Reg.BLACK_STEEL_INGOT.get(), 8, "Livrer 8 lingots d'acier noir au Gouffre de Helm")),
                List.of(st(Reg.BLACK_STEEL_INGOT, 8)), List.of(st(Reg.MAN_SWORD, 1)), 24, 10, 180, -5, "edoras_1");

        ajoute(l, "edoras_4", "edoras", "edoras", H, 2,
                "La meute du chef",
                "« Un chef orque mène les bandes qui nous harcèlent. Coupez la tête, le reste se dispersera. »",
                "« Les bandes se sont dispersées dès le lendemain. Vous aviez raison. »",
                List.of(tuer("ringsofash:orc_chief", 1, "Abattre un chef orque"),
                        rapporter(Reg.ORC_BANNER.get(), 1, "Rapporter son fanion")),
                List.of(), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.STRENGTH_RUNE, 1)), 30, 12, 260, 10, "edoras_1");

        ajoute(l, "edoras_5", "edoras", "edoras", H, 3,
                "Le cor des morts",
                "« On entend un cor dans les marais, la nuit. Allez-y, trouvez ce qui souffle dedans, et faites-le taire. »",
                "« Le cor s'est tu. Dormez ici cette nuit, vous l'avez mérité. »",
                List.of(tuer("ringsofash:dead_soldier", 10, "Abattre 10 soldats spectraux"),
                        rapporter(Reg.WIGHT_DUST.get(), 4, "Rapporter 4 poussières des tertres")),
                List.of(), List.of(st(Reg.DEAD_HORN, 1), st(Reg.GUARD_RUNE, 1)), 48, 15, 380, 25, "edoras_4");

        // ================================================= le Gouffre de Helm (hommes)
        ajoute(l, "helm_1", "gouffre_de_helm", "gouffre_de_helm", H, 1,
                "Nettoyer les pentes",
                "« Les gobelins nichent dans les éboulis au-dessus de la forteresse. Tant qu'ils y sont, nos sentinelles ne dorment pas. »",
                "« Les pentes sont nettes. Bon travail. »",
                List.of(tuer("ringsofash:goblin", 16, "Abattre 16 gobelins")),
                List.of(), List.of(st(Reg.GONDOR_HELMET, 1)), 12, 6, 110, -14);

        ajoute(l, "helm_2", "gouffre_de_helm", "gouffre_de_helm", H, 1,
                "De la pierre pour la muraille",
                "« La muraille s'effrite. Apportez-nous de la pierre taillée, beaucoup, et nous rendrons sa dent au Gouffre. »",
                "« La brèche est refermée. »",
                List.of(rapporter(Items.STONE_BRICKS, 64, "Rapporter 64 briques de pierre")),
                List.of(), List.of(st(Reg.RUNE_SOLIDITY_1, 1)), 10, 5, 90, -14);

        ajoute(l, "helm_3", "gouffre_de_helm", "minas_terith", H, 2,
                "Le compte des lances",
                "« Minas Tirith veut savoir ce que nous pouvons lever. Portez ce registre à son ancien, et ne le laissez à personne d'autre. »",
                "« Le compte du Gouffre. Nous saurons sur quoi compter. »",
                List.of(rapporter(Reg.DWARVEN_LEDGER.get(), 1, "Livrer le registre à l'ancien de Minas Tirith"),
                        parler("minas_terith", "Parler à l'ancien de Minas Tirith")),
                List.of(st(Reg.DWARVEN_LEDGER, 1)), List.of(st(Reg.GONDOR_CHESTPLATE, 1)), 28, 11, 210, -5, "helm_1");

        ajoute(l, "helm_4", "gouffre_de_helm", "gouffre_de_helm", H, 2,
                "Les mineurs disparus",
                "« Trois mineurs sont descendus dans une mine à gobelins et ne sont pas remontés. Descendez, et rapportez ce que vous trouverez. »",
                "« Au moins savons-nous. Leurs familles vous remercient. »",
                List.of(tuer("ringsofash:goblin_king", 1, "Abattre un roi des gobelins"),
                        rapporter(Reg.GOBLIN_TRINKET.get(), 3, "Rapporter 3 babioles de gobelin")),
                List.of(), List.of(st(Reg.MINER_HELMET, 1), st(Reg.RUNE_CAVE, 1)), 32, 12, 280, 10, "helm_1");

        ajoute(l, "helm_5", "gouffre_de_helm", "gouffre_de_helm", H, 3,
                "Les trolls de la gorge",
                "« Des trolls de pierre bloquent la gorge. Le jour ils dorment ; la nuit ils écrasent nos convois. À vous de choisir l'heure. »",
                "« La gorge est rouverte. Prenez cela : elle a servi à un homme meilleur que moi. »",
                List.of(tuer("ringsofash:troll_chief", 1, "Abattre un chef de meute troll"),
                        tuer("ringsofash:stone_troll", 5, "Abattre 5 trolls de pierre")),
                List.of(), List.of(st(Reg.KNIGHT_CHESTPLATE, 1), st(Reg.RUNE_PROTECTION_2, 1)), 55, 16, 420, 25, "helm_4");

        // ================================================= Minas Tirith (hommes)
        ajoute(l, "tirith_1", "minas_terith", "minas_terith", H, 1,
                "Les guetteurs de l'Anduin",
                "« Des orques passent le fleuve en barque. Allez les attendre sur la rive. »",
                "« Le fleuve est calme ce soir. »",
                List.of(tuer("ringsofash:war_orc", 10, "Abattre 10 orques noirs")),
                List.of(), List.of(st(Reg.GONDOR_LEGGINGS, 1)), 16, 7, 140, -14);

        ajoute(l, "tirith_2", "minas_terith", "minas_terith", H, 1,
                "L'herbe des guérisseurs",
                "« Nos blessés sont nombreux et l'athelas manque. Cherchez-en où la terre est encore saine. »",
                "« Vous avez sauvé plus d'hommes que bien des épées. »",
                List.of(rapporter(Reg.ATHELAS.get(), 10, "Rapporter 10 athelas")),
                List.of(), List.of(st(Reg.HEALING_BALM, 4), st(Reg.ANTIDOTE, 2)), 14, 7, 120, -14);

        ajoute(l, "tirith_3", "minas_terith", "esgaroth", H, 2,
                "La route du nord",
                "« Esgaroth ne répond plus à nos courriers. Allez voir, parlez à leur ancien, et dites-nous ce qui se passe là-haut. »",
                "« Vous venez de Minas Tirith ? Nous pensions que le sud nous avait oubliés. »",
                List.of(explorer("esgaroth", "Atteindre Esgaroth"),
                        parler("esgaroth", "Parler à l'ancien d'Esgaroth")),
                List.of(st(Reg.WAYBREAD, 4)), List.of(st(Reg.SEEING_STONE, 1)), 30, 11, 220, -5, "tirith_1");

        ajoute(l, "tirith_4", "minas_terith", "minas_terith", H, 2,
                "L'arsenal",
                "« La garde blanche veut des lames neuves. Du lunargent et de l'orrune : rien de moins. »",
                "« La garde blanche vous salue. »",
                List.of(rapporter(Reg.LUNARGENT_INGOT.get(), 4, "Rapporter 4 lingots de lunargent"),
                        rapporter(Reg.ORRUNE_INGOT.get(), 4, "Rapporter 4 lingots d'orrune")),
                List.of(), List.of(st(Reg.KNIGHT_HELMET, 1), st(Reg.RUNE_DAMAGE_2, 1)), 34, 13, 300, 15, "tirith_1");

        ajoute(l, "tirith_5", "minas_terith", "minas_terith", H, 3,
                "Les marches de l'ombre",
                "« Allez jusqu'aux portes du Mordor. Comptez ce que vous voyez. Et si une araignée vous barre la route, ne la contournez pas. »",
                "« Nous savons maintenant ce qui nous attend. C'est déjà beaucoup. »",
                List.of(explorer("barad_dur", "Approcher de Barad-dûr"),
                        tuer("ringsofash:orc_chief", 2, "Abattre 2 chefs orques")),
                List.of(st(Reg.SHADE_PHIAL, 1)), List.of(st(Reg.KNIGHT_LEGGINGS, 1), st(Reg.MAN_GREATSWORD, 1)), 70, 18, 520, 35, "tirith_4");

        // ================================================= Esgaroth (hommes du lac)
        ajoute(l, "esgaroth_1", "esgaroth", "esgaroth", H, 1,
                "Ce qui rôde sous les pontons",
                "« Quelque chose traîne les filets par le fond. Nos pêcheurs n'osent plus sortir. »",
                "« Les filets remontent pleins. Merci. »",
                List.of(tuer("ringsofash:lurker", 4, "Abattre 4 guetteurs des profondeurs")),
                List.of(), List.of(st(Reg.TIDE_RUNE, 1), st(Reg.WATER_PHIAL, 1)), 14, 7, 130, -14);

        ajoute(l, "esgaroth_2", "esgaroth", "esgaroth", H, 1,
                "Le bois de la reconstruction",
                "« La moitié de la ville est sur pilotis et la moitié des pilotis est pourrie. Du bois, beaucoup de bois. »",
                "« La ville tiendra encore un siècle. »",
                List.of(rapporter(Items.OAK_LOG, 48, "Rapporter 48 bûches de chêne")),
                List.of(), List.of(st(Reg.SWIFT_PHIAL, 2)), 10, 5, 90, -14);

        ajoute(l, "esgaroth_3", "esgaroth", "comte", H, 2,
                "Le poisson pour la Comté",
                "« Les semi-hommes nous achètent notre poisson fumé depuis trois générations. Portez-leur cette caisse, et prenez le temps de bavarder : ils aiment ça. »",
                "« Du poisson d'Esgaroth ! Vous nous rendez un grand service. Restez donc manger. »",
                List.of(rapporter(Items.COOKED_COD, 16, "Livrer 16 cabillauds cuits à l'ancien de la Comté")),
                List.of(st(Items.COOKED_COD, 16)), List.of(st(Reg.HOBBIT_PIE, 4), st(Reg.LUCK_RUNE, 1)), 22, 9, 170, -5, "esgaroth_1");

        ajoute(l, "esgaroth_4", "esgaroth", "esgaroth", H, 2,
                "Les voleurs du lac",
                "« Des créatures blêmes montent des grottes et nous volent jusqu'aux casseroles. Elles sont rapides. Soyez-le plus. »",
                "« On peut de nouveau laisser sa porte ouverte. »",
                List.of(tuer("ringsofash:cave_thief", 8, "Abattre 8 créatures blêmes")),
                List.of(), List.of(st(Reg.SPEED_RUNE, 1), st(Reg.MAN_DAGGER, 1)), 26, 10, 200, 10, "esgaroth_1");

        ajoute(l, "esgaroth_5", "esgaroth", "esgaroth", H, 3,
                "L'écaille",
                "« Il y a bien longtemps un ver est venu du nord. Les vieux disent qu'il dort encore. Rapportez-nous une écaille, et nous saurons s'ils mentent. »",
                "« Alors ils ne mentaient pas. Que les eaux nous gardent. »",
                List.of(rapporter(Reg.DRAGON_SCALE.get(), 1, "Rapporter une écaille de dragon")),
                List.of(), List.of(st(Reg.MITHRIL_HELMET, 1), st(Reg.FLAME_RUNE, 1)), 80, 20, 600, 30, "esgaroth_4");

        // ================================================= l'Argonath (hommes du fleuve)
        ajoute(l, "argonath_1", "argonath", "argonath", H, 1,
                "Les rôdeurs de la rive",
                "« Des hommes sauvages campent au pied des statues. Ils ne sont pas méchants, mais ils sont armés et ils ont faim. »",
                "« Ils sont partis. Nous n'aurons pas eu à les tuer tous. »",
                List.of(tuer("ringsofash:wild_man", 8, "Disperser 8 hommes sauvages")),
                List.of(), List.of(st(Reg.RANGER_CLOAK, 1)), 14, 6, 120, -14);

        ajoute(l, "argonath_2", "argonath", "fondcombe", H, 2,
                "La pierre des rois",
                "« Une des statues se fend. Les elfes savent tailler la pierre mieux que nous : allez leur demander conseil, de ma part. »",
                "« Les rois de pierre ? Nous enverrons quelqu'un. Vous avez bien fait de venir. »",
                List.of(parler("fondcombe", "Parler à l'ancien de Fondcombe")),
                List.of(), List.of(st(Reg.ELVEN_BROOCH, 1), st(Reg.RUNE_SOLIDITY_2, 1)), 24, 10, 180, -5, "argonath_1");

        ajoute(l, "argonath_3", "argonath", "argonath", H, 2,
                "Le gué des orques",
                "« Ils passent le gué à la nuit tombée, toujours au même endroit. Attendez-les là. »",
                "« Le gué est à nous de nouveau. »",
                List.of(tuer("ringsofash:war_orc", 14, "Abattre 14 orques noirs"),
                        rapporter(Reg.ORC_TOOTH.get(), 8, "Rapporter 8 crocs d'orque")),
                List.of(), List.of(st(Reg.MAN_SPEAR, 1), st(Reg.RUNE_REACH_2, 1)), 28, 11, 230, 10, "argonath_1");

        ajoute(l, "argonath_4", "argonath", "argonath", H, 3,
                "Ce que le fleuve charrie",
                "« Depuis un mois le fleuve rejette des choses mortes qui bougent encore. Remontez jusqu'aux marais et voyez d'où elles viennent. »",
                "« Le fleuve est redevenu un fleuve. »",
                List.of(tuer("ringsofash:dead_soldier", 12, "Abattre 12 soldats spectraux"),
                        rapporter(Reg.WRAITH_ESSENCE.get(), 3, "Rapporter 3 essences de spectre")),
                List.of(), List.of(st(Reg.NAZGUL_HELMET, 1), st(Reg.RUNE_BLACK, 1)), 52, 15, 400, 25, "argonath_3");

        // ================================================= la Montagne Solitaire (nains)
        ajoute(l, "erebor_1", "montagne_solitaire", "montagne_solitaire", D, 1,
                "Le charbon des forges",
                "« Nos forges mangent du charbon plus vite que nous n'en tirons. Descendez en chercher, et ne vous perdez pas. »",
                "« Les forges ronflent de nouveau. »",
                List.of(rapporter(Items.COAL, 64, "Rapporter 64 charbons")),
                List.of(), List.of(st(Reg.DWARF_ALE, 4), st(Reg.DWARVEN_HELMET, 1)), 14, 6, 120, -14);

        ajoute(l, "erebor_2", "montagne_solitaire", "montagne_solitaire", D, 1,
                "Les gobelins des galeries",
                "« Ils creusent vers nous depuis l'ouest. Allez leur apprendre à qui appartient la pierre. »",
                "« La pierre reste naine. »",
                List.of(tuer("ringsofash:goblin", 20, "Abattre 20 gobelins"),
                        rapporter(Reg.GOBLIN_EAR.get(), 10, "Rapporter 10 oreilles de gobelin")),
                List.of(), List.of(st(Reg.DWARVEN_AXE, 1)), 18, 8, 160, -14);

        ajoute(l, "erebor_3", "montagne_solitaire", "edoras", D, 2,
                "Le marché des chevaux",
                "« Edoras veut notre acier, nous voulons leurs chevaux. Portez-leur ces lingots et revenez avec leur parole. »",
                "« De l'acier nain, et sans une égratignure sur la route. Nous traiterons. »",
                List.of(rapporter(Reg.BLACK_STEEL_INGOT.get(), 10, "Livrer 10 lingots d'acier noir à Edoras"),
                        parler("edoras", "Parler à l'ancien d'Edoras")),
                List.of(st(Reg.BLACK_STEEL_INGOT, 10)), List.of(st(Reg.DWARVEN_SIGNET, 1), st(Reg.DWARVEN_CHESTPLATE, 1)), 30, 12, 240, -5, "erebor_1");

        ajoute(l, "erebor_4", "montagne_solitaire", "montagne_solitaire", D, 2,
                "Le registre perdu",
                "« Un registre de nos veines s'est perdu dans une mine abandonnée. Sans lui nous creusons à l'aveugle. »",
                "« Nous savons de nouveau où frapper. »",
                List.of(rapporter(Reg.DWARVEN_LEDGER.get(), 1, "Rapporter le registre de la mine"),
                        tuer("ringsofash:goblin_king", 1, "Abattre le roi gobelin qui le gardait")),
                List.of(), List.of(st(Reg.DWARVEN_WAR_PICK, 1), st(Reg.MINER_HELMET, 1)), 34, 13, 300, 10, "erebor_2");

        ajoute(l, "erebor_5", "montagne_solitaire", "montagne_solitaire", D, 3,
                "Le feu sous la montagne",
                "« Quelque chose de très vieux et de très chaud s'est réveillé dans les profondeurs. Allez voir. Si vous en revenez, la couronne est à vous. »",
                "« Vous en êtes revenu. Alors elle est à vous, comme promis. »",
                List.of(tuer("ringsofash:fire_demon", 1, "Abattre le Fléau de Braise"),
                        rapporter(Reg.DEMON_HEART.get(), 1, "Rapporter son cœur de braise")),
                List.of(), List.of(st(Reg.DWARFKING_HELMET, 1), st(Reg.EMBER_CORE, 2)), 90, 22, 700, 30, "erebor_4");

        // ================================================= les expeditions (rang 4)
        // Ce sont les contrats longs : un objet precis, cache quelque part pour de bon, qu'il
        // faut aller chercher et souvent rapporter a un autre village que celui qui l'a demande.

        ajoute(l, "exp_cor", "edoras", "edoras", H, 4,
                "Le cor du dernier guetteur",
                "« Au nord, une tour de guet est tombée il y a cent ans. Son capitaine y a laissé son cor. Rapportez-le : tant qu'il sonnera, Edoras tiendra. »",
                "« Il sonne encore. Montez sur le mur ce soir, vous l'entendrez. »",
                List.of(trouver(Reg.WAR_HORN.get(), "cor_guetteur", "Trouver le cor de guerre dans la tour en ruine"),
                        tuer("ringsofash:dead_soldier", 6, "Faire taire les gardiens de la tour")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.ROHAN_LEGGINGS, 1), st(Reg.RUNE_PROTECTION_2, 1)), 60, 16, 460, 20, "edoras_4");

        ajoute(l, "exp_sceau", "montagne_solitaire", "montagne_solitaire", D, 4,
                "Le sceau des anciens rois",
                "« Une galerie s'est effondrée sur le sceau de nos rois. Les gobelins y sont depuis. Reprenez-le, et nous vous devrons plus que de l'or. »",
                "« Le sceau est rentré sous la montagne. Vous avez la parole des nains. »",
                List.of(trouver(Reg.DWARVEN_SIGNET.get(), "sceau_nain", "Trouver le sceau nain dans la galerie effondrée"),
                        tuer("ringsofash:goblin", 15, "Nettoyer la galerie de ses gobelins")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.DWARVEN_LEGGINGS, 1), st(Reg.DWARVEN_HAMMER, 1)), 65, 17, 480, 20, "erebor_4");

        ajoute(l, "exp_pierre", "argonath", "minas_terith", H, 4,
                "La pierre de vision",
                "« Sous les falaises dort une pierre de vision. Nous n'en voulons pas ici. Trouvez-la et portez-la à Minas Tirith : qu'ils en fassent ce qu'ils voudront. »",
                "« Une pierre de vision, et intacte. L'Intendant voudra vous voir. »",
                List.of(trouver(Reg.SEEING_STONE.get(), "pierre_vision", "Trouver la pierre de vision dans le caveau des falaises"),
                        parler("minas_terith", "La remettre en main propre à l'ancien de Minas Tirith")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.KNIGHT_BOOTS, 1), st(Reg.SIGHT_RUNE, 1)), 70, 18, 520, 15, "argonath_3");

        ajoute(l, "exp_registre", "gouffre_de_helm", "montagne_solitaire", H, 4,
                "Le registre de la mine perdue",
                "« Un poste éboulé au nord-ouest garde le registre d'une mine que personne ne retrouve. Les nains le cherchent depuis vingt ans : portez-le-leur, et faites-nous un ami de plus. »",
                "« Vingt ans que nous le cherchons. Les hommes du Gouffre viennent de gagner notre amitié, et vous la nôtre. »",
                List.of(trouver(Reg.DWARVEN_LEDGER.get(), "registre_mine", "Trouver le registre dans le poste éboulé"),
                        parler("montagne_solitaire", "Le remettre à l'ancien de la Montagne Solitaire")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.DWARVEN_WAR_PICK, 1), st(Reg.MINER_HELMET, 1)), 60, 16, 460, 15, "helm_4");

        ajoute(l, "exp_broche", "fondcombe", "comte", E, 4,
                "La broche de celle qui est partie",
                "« Une des nôtres est morte sous les arbres au sud-est, il y a longtemps. Sa broche est restée dans son cairn. Rapportez-la, puis portez-la à la Comté : c'est là qu'elle allait. »",
                "« Alors c'est ici qu'elle venait. Nous la garderons dans la salle commune, et son nom avec. »",
                List.of(trouver(Reg.ELVEN_BROOCH.get(), "broche_elfique", "Trouver la broche elfique dans le cairn"),
                        tuer("ringsofash:giant_spider", 6, "Écarter les araignées du cairn"),
                        parler("comte", "Porter la broche à l'ancien de la Comté")),
                List.of(), List.of(st(Reg.ELVEN_BOOTS, 1), st(Reg.MIRUVOR, 3)), 58, 16, 440, 20, "fondcombe_4");

        ajoute(l, "exp_clef", "comte", "fondcombe", S, 4,
                "La clé que personne ne sait lire",
                "« Un tertre au nord-est cache une clé couverte de signes. Nous ne savons pas les lire ; les elfes, oui. Allez la chercher, puis montez à Fondcombe. »",
                "« Une clé runique. Nous savons quelle porte elle ouvre, et ce n'est pas une bonne nouvelle. Merci de l'avoir apportée. »",
                List.of(trouver(Reg.RUNE_KEY.get(), "clef_runique", "Trouver la clé runique dans le tertre"),
                        tuer("ringsofash:warg", 5, "Chasser les wargs qui rôdent autour"),
                        parler("fondcombe", "Montrer la clé à l'ancien de Fondcombe")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.RUNE_MAGIC, 1), st(Reg.ELVEN_CORDIAL, 2)), 55, 15, 420, 20, "comte_4");

        ajoute(l, "exp_parchemin", "esgaroth", "esgaroth", H, 4,
                "Ce que les orques transportaient",
                "« Un campement orque abandonné au sud-ouest. Ils y ont laissé un parchemin, et nous voulons savoir ce qu'il dit avant eux. »",
                "« Des ordres, et une date. Nous avons trois semaines. Merci de nous les avoir données. »",
                List.of(trouver(Reg.ANCIENT_SCROLL.get(), "parchemin_ancien", "Trouver le parchemin dans le campement"),
                        tuer("ringsofash:orc", 14, "Disperser ceux qui y campent encore")),
                List.of(), List.of(st(Reg.MAN_BOW, 1), st(Reg.RUNE_DAMAGE_2, 1)), 56, 15, 440, 20, "esgaroth_4");

        ajoute(l, "exp_dent", "minas_terith", "esgaroth", H, 4,
                "La dent du ver",
                "« Dans une crypte au nord-est dort une dent de dragon. Esgaroth jure qu'un ver vit encore au nord ; qu'ils la comparent, et qu'ils cessent de nous écrire. »",
                "« La même dent, exactement. Alors il vit. Prévenez le sud, et prévenez-vous vous-même. »",
                List.of(trouver(Reg.DRAGON_TOOTH.get(), "dent_dragon", "Trouver la dent de dragon dans la crypte"),
                        tuer("ringsofash:war_orc", 10, "Franchir les collines tenues par les orques"),
                        parler("esgaroth", "Porter la dent à l'ancien d'Esgaroth")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.MITHRIL_BOOTS, 1), st(Reg.RUNE_FIRE, 1)), 85, 20, 640, 25, "tirith_4");


        // ================================================= la Comte, suite
        ajoute(l, "comte_b1", "comte", "comte", S, 2,
                "Les champignons du vieux bois",
                "« Ma mère faisait une soupe dont on parle encore. Il me faut ses champignons : les blancs du bois, pas ceux du jardin. Et des bleuets, pour après. »",
                "« Tenez, la première assiette est pour vous. Elle aurait approuvé. »",
                List.of(rapporter(Reg.BI_AMBER_MUSHROOM.get(), 8, "Rapporter 8 champignons d'ambre"),
                        rapporter(Items.SWEET_BERRIES, 16, "Rapporter 16 baies")),
                List.of(), List.of(st(Reg.MUSHROOM_SOUP, 4), st(Reg.HOBBIT_PIE, 2)), 10, 5, 90, -14);

        ajoute(l, "comte_b2", "comte", "comte", S, 2,
                "Le trésor de la grand-tante",
                "« Elle cachait sa bague sous une pierre, quelque part dehors, et elle est morte sans dire laquelle. Trouvez-la avant qu'un autre ne s'en charge. »",
                "« Dans la famille, enfin. Gardez-la, nous n'en voulons plus : elle a fait assez de mal comme ça. »",
                List.of(trouver(Reg.HALFLING_RING.get(), "broche_elfique", "Trouver la bague sous la pierre")),
                List.of(), List.of(st(Reg.HALFLING_RING, 1), st(Reg.HONEY_CAKE, 3)), 16, 7, 130, -10, "comte_2");

        ajoute(l, "comte_b3", "comte", "comte", S, 3,
                "Les araignées du cellier",
                "« Quelque chose a tissé sous la cave de l'auberge. Des toiles larges comme un drap. Personne ne descend plus chercher la bière, et ça devient grave. »",
                "« La bière coule de nouveau. Vous êtes désormais chez vous ici. »",
                List.of(tuer("ringsofash:giant_spider", 8, "Abattre 8 araignées géantes"),
                        rapporter(Reg.SPIDER_SILK.get(), 6, "Rapporter 6 soies d'araignée")),
                List.of(), List.of(st(Reg.ANTIDOTE, 3), st(Reg.HALFLING_STEW, 3)), 24, 9, 190, 0, "comte_1");

        ajoute(l, "comte_b4", "comte", "esgaroth", S, 3,
                "Le courrier du Long Lac",
                "« Esgaroth nous achète notre herbe et nous paie en poisson salé. Portez-leur la récolte, et revenez me dire s'ils ont encore peur du nord. »",
                "« De l'herbe de la Comté ! Il y a des mois qu'on l'attend. Dites-leur que le lac tient bon. »",
                List.of(rapporter(Reg.BI_PIPEWEED.get(), 12, "Livrer 12 herbes à pipe à Esgaroth"),
                        parler("esgaroth", "Parler à l'ancien d'Esgaroth")),
                List.of(st(Reg.BI_PIPEWEED, 12)), List.of(st(Reg.SMOKED_VENISON, 4), st(Items.STRING, 16)), 30, 10, 230, 5, "comte_3");

        ajoute(l, "comte_b5", "comte", "comte", S, 4,
                "Le renard qui n'en est pas un",
                "« Nos poules disparaissent une par une, et ce ne sont pas les renards : les traces sont trop grandes et vont vers la lande. Allez voir ce qui rôde. »",
                "« Des voleurs des cavernes, dans la Comté. Où va le monde ? Merci d'y être allé à notre place. »",
                List.of(tuer("ringsofash:cave_thief", 10, "Abattre 10 voleurs des cavernes"),
                        rapporter(Reg.GOBLIN_TRINKET.get(), 4, "Rapporter 4 babioles volées")),
                List.of(), List.of(st(Reg.HALFLING_BOOTS, 1), st(Reg.RUNE_HOBBIT, 1)), 38, 12, 300, 15, "comte_b3");

        ajoute(l, "comte_b6", "comte", "fondcombe", S, 4,
                "Ce que l'ancien n'ose pas dire",
                "« Des cavaliers noirs ont demandé un nom à la frontière. Le mien, peut-être. Je n'en dormirai plus. Allez prévenir les elfes, eux sauront. »",
                "« Ils cherchent donc si loin à l'ouest. Vous avez bien fait de venir. Dites à votre ancien de ne pas dormir près des fenêtres. »",
                List.of(tuer("ringsofash:shadow_rider", 2, "Échapper à 2 cavaliers noirs — ou les abattre"),
                        parler("fondcombe", "Avertir l'ancien de Fondcombe")),
                List.of(), List.of(st(Reg.ELVEN_CLOAK, 1), st(Reg.MIRUVOR, 2)), 45, 14, 380, 20, "comte_b4");

        ajoute(l, "comte_b7", "comte", "comte", S, 5,
                "La fête des cent onze ans",
                "« Un anniversaire comme on n'en verra plus. Il me faut de quoi nourrir tout le pays, et un feu d'artifice que les elfes n'auraient pas renié. »",
                "« Toute la Comté s'en souviendra. Et vous y aurez votre place d'honneur, aussi longtemps qu'il y aura des Hobbits. »",
                List.of(rapporter(Items.WHEAT, 64, "Rapporter 64 gerbes de blé"),
                        rapporter(Reg.ROAST_BOAR.get(), 6, "Rapporter 6 sangliers rôtis"),
                        rapporter(Reg.SMOKE_POWDER.get(), 12, "Rapporter 12 poudres fumigènes")),
                List.of(), List.of(st(Reg.HALFLING_RING, 1), st(Reg.HOBBIT_PIE, 8), st(Reg.LUCK_RUNE, 1)), 60, 18, 500, 30, "comte_b5");

        // ================================================= Fondcombe, suite
        ajoute(l, "fondcombe_b1", "fondcombe", "fondcombe", E, 2,
                "Les feuilles de la maison",
                "« L'athelas pousse où les hommes l'ont oubliée. Nous en manquons, et l'hiver amène toujours des blessés. Cueillez-en, et ne coupez pas la racine. »",
                "« Cueillie proprement. Vous avez la main douce, pour quelqu'un qui porte une épée. »",
                List.of(rapporter(Reg.ATHELAS.get(), 10, "Cueillir 10 feuilles d'athelas"),
                        rapporter(Reg.MALLORN_LEAF.get(), 4, "Cueillir 4 feuilles de mallorne")),
                List.of(), List.of(st(Reg.HEALING_BALM, 3), st(Reg.ELVEN_CORDIAL, 1)), 14, 6, 110, -5);

        ajoute(l, "fondcombe_b2", "fondcombe", "fondcombe", E, 3,
                "La broche perdue",
                "« Une broche de notre maison s'est perdue sur la route de l'est, il y a bien longtemps. Elle n'a pas de prix, et pourtant quelqu'un l'a vendue. Retrouvez-la. »",
                "« Elle est rentrée. Portez-la : elle vous ouvrira des portes que l'or ne force pas. »",
                List.of(trouver(Reg.ELVEN_BROOCH.get(), "broche_elfique", "Retrouver la broche elfique"),
                        tuer("ringsofash:orc", 8, "Écarter les orques du chemin")),
                List.of(), List.of(st(Reg.ELVEN_BROOCH, 1), st(Reg.WAYBREAD, 6)), 28, 11, 220, 5, "fondcombe_2");

        ajoute(l, "fondcombe_b3", "fondcombe", "fondcombe", E, 3,
                "Le chant qui manque",
                "« Un de nos livres est resté dans une ruine du sud quand nous l'avons quittée. Sans lui, un chant entier s'éteindra avec le dernier qui le sait. »",
                "« Nous le rechanterons ce soir. Restez, si vous voulez l'entendre une fois. »",
                List.of(trouver(Reg.ANCIENT_SCROLL.get(), "parchemin_ancien", "Retrouver le parchemin dans la ruine"),
                        rapporter(Items.PAPER, 12, "Rapporter 12 feuilles pour la copie")),
                List.of(), List.of(st(Reg.ELVEN_WINE, 2), st(Reg.RUNE_ELVEN, 1)), 32, 12, 260, 10, "fondcombe_1");

        ajoute(l, "fondcombe_b4", "fondcombe", "fondcombe", E, 4,
                "L'argent de lune",
                "« Notre forge demande un métal que seule la montagne donne, et les nains n'en vendent plus. Allez le chercher vous-même, puisqu'ils ne veulent pas nous l'accorder. »",
                "« Du lunargent pur. Ce que nous en ferons durera plus longtemps que vous et moi. »",
                List.of(rapporter(Reg.RAW_LUNARGENT.get(), 16, "Extraire 16 lunargents bruts"),
                        rapporter(Reg.BRUMECRISTAL.get(), 6, "Rapporter 6 brumecristaux")),
                List.of(), List.of(st(Reg.LUNARGENT_INGOT, 4), st(Reg.ELVEN_BOW, 1)), 48, 15, 400, 18, "fondcombe_3");

        ajoute(l, "fondcombe_b5", "fondcombe", "fondcombe", E, 4,
                "Les gués gardés",
                "« Les gués de la rivière sont le seul passage à des lieues. Les orques y viennent en nombre depuis la nouvelle lune. Tenez-les une nuit, et nous saurons combien ils sont. »",
                "« Vous avez tenu. Nous avons compté. Ce n'est pas une bande : c'est une armée en marche. »",
                List.of(tuer("ringsofash:war_orc", 14, "Abattre 14 orques de guerre au gué"),
                        tuer("ringsofash:orc_chief", 2, "Abattre 2 chefs orques"),
                        rapporter(Reg.ORC_BANNER.get(), 1, "Rapporter leur bannière")),
                List.of(st(Reg.ELVEN_ROPE, 4)), List.of(st(Reg.ELVEN_SPEAR, 1), st(Reg.RUNE_PROTECTION_2, 1)), 55, 17, 460, 22, "fondcombe_4");

        ajoute(l, "fondcombe_b6", "fondcombe", "fondcombe", E, 5,
                "Le cœur du bois",
                "« Un arbre du vieux bois est mourant, et avec lui tout ce qui vit dessous. Il lui faut de la sève vive et le cœur d'un sylvain mort de sa belle mort. Ne tuez rien pour l'obtenir. »",
                "« Il reverdira. Peu d'étrangers auront laissé une telle trace chez nous. »",
                List.of(rapporter(Reg.LIVING_SAP.get(), 8, "Rapporter 8 sèves vives"),
                        rapporter(Reg.SYLVAN_HEART.get(), 1, "Rapporter un cœur sylvain"),
                        rapporter(Reg.BI_GOLDEN_SAPLING.get(), 2, "Rapporter 2 pousses dorées")),
                List.of(), List.of(st(Reg.ELVEN_CHESTPLATE, 1), st(Reg.RUNE_FOREST, 1)), 70, 20, 560, 28, "fondcombe_b4");

        ajoute(l, "fondcombe_b7", "fondcombe", "minas_terith", E, 5,
                "Le message qu'on ne confie pas",
                "« Ceci doit arriver à la Cité Blanche, et à personne d'autre. Si l'on vous prend, jetez-le dans l'eau. Je ne vous demanderai pas de jurer : je vous regarde, cela suffit. »",
                "« De Fondcombe, et de main d'elfe. Il y a cinquante ans qu'on n'avait pas vu cela ici. Le Seigneur de la Cité vous recevra. »",
                List.of(explorer("minas_terith", "Atteindre Minas Tirith"),
                        parler("minas_terith", "Remettre le message en main propre"),
                        tuer("ringsofash:shadow_rider", 3, "Semer 3 cavaliers noirs sur la route")),
                List.of(st(Reg.ANCIENT_SCROLL, 1)), List.of(st(Reg.ELVEN_CLOAK, 1), st(Reg.MIRUVOR, 3)), 80, 22, 620, 30, "fondcombe_b3");

        // ================================================= la Montagne Solitaire, suite
        ajoute(l, "erebor_b1", "montagne_solitaire", "montagne_solitaire", D, 2,
                "Le filon abandonné",
                "« Une galerie du troisième niveau donne encore du fer, mais plus personne n'y descend depuis l'éboulement. Rapportez-en de quoi tenir le mois. »",
                "« De quoi rallumer la forge. Vous descendez mieux que certains des nôtres. »",
                List.of(rapporter(Items.RAW_IRON, 32, "Extraire 32 fers bruts"),
                        rapporter(Items.COAL, 24, "Rapporter 24 charbons")),
                List.of(st(Reg.MINER_HELMET, 1)), List.of(st(Reg.DWARF_ALE, 3), st(Reg.DWARVEN_HELMET, 1)), 16, 6, 120, -10);

        ajoute(l, "erebor_b2", "montagne_solitaire", "montagne_solitaire", D, 3,
                "Le registre de la mine",
                "« Avant l'éboulement, un contremaître tenait le compte de tout ce qui sortait de la roche. Ce registre vaut plus que le fer : il dit où creuser. »",
                "« Vingt ans de comptes. Nous savons de nouveau où est le filon. Buvez avec nous. »",
                List.of(trouver(Reg.DWARVEN_LEDGER.get(), "registre_mine", "Retrouver le registre du contremaître"),
                        tuer("ringsofash:goblin", 12, "Dégager 12 gobelins des galeries")),
                List.of(), List.of(st(Reg.DWARVEN_AXE, 1), st(Reg.DWARF_ALE, 4)), 34, 12, 270, 5, "erebor_2");

        ajoute(l, "erebor_b3", "montagne_solitaire", "montagne_solitaire", D, 3,
                "Le sceau du roi sous la montagne",
                "« Sans le sceau, aucun acte n'a de valeur, et nos voisins le savent. Il a été perdu lors de la fuite. Rendez-le-nous, et vous rendrez son droit à un royaume. »",
                "« Le sceau. Le vrai. Ce que vous tenez dans la main a fait et défait des rois. »",
                List.of(trouver(Reg.DWARVEN_SIGNET.get(), "sceau_nain", "Retrouver le sceau royal"),
                        tuer("ringsofash:cave_troll", 5, "Abattre 5 trolls des cavernes qui gardaient la cache")),
                List.of(), List.of(st(Reg.DWARVEN_SIGNET, 1), st(Reg.DWARVEN_CHESTPLATE, 1)), 40, 14, 330, 12, "erebor_3");

        ajoute(l, "erebor_b4", "montagne_solitaire", "montagne_solitaire", D, 4,
                "Le métal noir",
                "« Il y a une veine que nous ne touchons plus : elle brûle les mains et fausse les balances. Mais une lame d'acier noir vaut dix lames de fer. Apportez-m'en. »",
                "« Vous n'avez rien laissé dans la mine ? Un doigt, un œil ? Alors vous êtes plus chanceux que mon frère. »",
                List.of(rapporter(Reg.RAW_SOMBREFER.get(), 20, "Extraire 20 sombrefers bruts"),
                        rapporter(Reg.BRAISITE.get(), 8, "Rapporter 8 braisites")),
                List.of(), List.of(st(Reg.BLACK_STEEL_INGOT, 5), st(Reg.DWARVEN_WAR_PICK, 1)), 52, 16, 420, 20, "erebor_b1");

        ajoute(l, "erebor_b5", "montagne_solitaire", "montagne_solitaire", D, 4,
                "Ce qui est remonté du fond",
                "« Quelque chose est sorti des profondeurs et a pris le quatrième niveau. Nous n'y sommes pas retournés. Vous, vous êtes payé pour ça. »",
                "« Alors le fond est à nous de nouveau. Pour un temps. Il y a toujours plus bas. »",
                List.of(tuer("ringsofash:lurker", 10, "Abattre 10 rôdeurs des profondeurs"),
                        tuer("ringsofash:troll_chief", 1, "Abattre le chef des trolls"),
                        rapporter(Reg.TROLL_HIDE.get(), 4, "Rapporter 4 peaux de troll")),
                List.of(st(Items.TORCH, 32)), List.of(st(Reg.DWARVEN_HAMMER, 1), st(Reg.RUNE_CAVE, 1)), 60, 18, 490, 24, "erebor_4");

        ajoute(l, "erebor_b6", "montagne_solitaire", "esgaroth", D, 5,
                "La dette d'Esgaroth",
                "« Quand le ver est tombé, la ville du lac a brûlé pour nous. Nous avons promis de l'or. Portez-le, et dites-leur que les nains tiennent parole, même tard. »",
                "« De l'or des nains, enfin. Dites-leur que nous n'avions pas oublié non plus. Mais que nous ne comptions plus. »",
                List.of(rapporter(Items.GOLD_INGOT, 24, "Porter 24 lingots d'or à Esgaroth"),
                        parler("esgaroth", "Remettre l'or à l'ancien d'Esgaroth")),
                List.of(st(Items.GOLD_INGOT, 24)), List.of(st(Reg.DWARFKING_HELMET, 1), st(Reg.DWARVEN_COIN, 40)), 75, 20, 560, 28, "erebor_b2");

        ajoute(l, "erebor_b7", "montagne_solitaire", "montagne_solitaire", D, 5,
                "La forge des sept",
                "« Une forge d'avant la fuite dort sous la salle basse. Rallumez-la, et nous referons ce que nous ne savons plus faire. Il y faut du feu qui ne vient pas d'ici. »",
                "« Elle chante de nouveau. Écoutez. Voilà huit générations qu'aucun de nous n'avait entendu ça. »",
                List.of(rapporter(Reg.EMBER_CORE.get(), 3, "Rapporter 3 cœurs de braise"),
                        rapporter(Reg.ORRUNE_INGOT.get(), 8, "Rapporter 8 lingots d'orrune"),
                        rapporter(Reg.LUNARGENT_INGOT.get(), 4, "Rapporter 4 lingots de lunargent")),
                List.of(), List.of(st(Reg.DWARFKING_CHESTPLATE, 1), st(Reg.RUNE_FIRE, 1)), 90, 24, 700, 32, "erebor_b4");

        // ================================================= Esgaroth, suite
        ajoute(l, "esgaroth_b1", "esgaroth", "esgaroth", H, 2,
                "Les filets du Long Lac",
                "« Le poisson se fait rare et les filets reviennent déchirés. Quelque chose vit dessous. En attendant, il faut nourrir la ville. »",
                "« De quoi tenir la semaine. On vous servira une assiette, vous l'avez gagnée. »",
                List.of(rapporter(Items.COD, 24, "Rapporter 24 morues"),
                        rapporter(Items.STRING, 16, "Rapporter 16 fils pour les filets")),
                List.of(), List.of(st(Reg.SMOKED_VENISON, 4), st(Items.STRING, 24)), 12, 6, 100, -10);

        ajoute(l, "esgaroth_b2", "esgaroth", "esgaroth", H, 3,
                "Ce qui déchire les filets",
                "« Je vous l'avais dit : il y a quelque chose dessous. Les pêcheurs ne sortent plus la nuit. Descendez, et revenez me dire que j'avais tort. »",
                "« Vous n'aviez pas tort non plus. Au moins, maintenant, nous savons contre quoi nous pêchons. »",
                List.of(tuer("ringsofash:lurker", 12, "Abattre 12 rôdeurs dans le lac"),
                        rapporter(Reg.SPIDER_VENOM.get(), 4, "Rapporter 4 venins pour l'apothicaire")),
                List.of(), List.of(st(Reg.ANTIDOTE, 4), st(Reg.MAN_SPEAR, 1)), 30, 11, 240, 5, "esgaroth_b1");

        ajoute(l, "esgaroth_b3", "esgaroth", "esgaroth", H, 3,
                "La pierre de vision",
                "« Un marchand jure avoir vu une pierre sombre où bougeaient des images. Il l'a cachée et il est mort. Je veux savoir si c'était du vin ou la vérité. »",
                "« C'était la vérité. Dieu nous garde. Rangez-la, et ne regardez pas dedans. »",
                List.of(trouver(Reg.SEEING_STONE.get(), "pierre_vision", "Retrouver la pierre de vision"),
                        tuer("ringsofash:cave_thief", 8, "Écarter 8 pilleurs de la cache")),
                List.of(), List.of(st(Reg.NIGHT_PHIAL, 2), st(Reg.GONDOR_COIN, 30)), 36, 13, 290, 10, "esgaroth_2");

        ajoute(l, "esgaroth_b4", "esgaroth", "esgaroth", H, 4,
                "Le bois de la nouvelle ville",
                "« Esgaroth a brûlé une fois et brûlera deux. Cette fois, nous bâtirons en pierre. Il me faut de la pierre de quille et des bras. »",
                "« Les pilotis tiendront cent ans. Vous aurez une maison ici si vous la voulez. »",
                List.of(rapporter(Reg.BI_KEEL_STONE.get(), 32, "Rapporter 32 pierres de quille"),
                        rapporter(Items.OAK_LOG, 48, "Rapporter 48 rondins de chêne")),
                List.of(), List.of(st(Reg.KNIGHT_BOOTS, 1), st(Reg.GONDOR_COIN, 40)), 44, 14, 350, 16, "esgaroth_3");

        ajoute(l, "esgaroth_b5", "esgaroth", "esgaroth", H, 4,
                "L'écaille sur la grève",
                "« Un enfant a rapporté ça de la grève. Une écaille, large comme ma main. Allez voir au nord, et si vous trouvez ce que je crois, ne le réveillez pas. »",
                "« Il dort encore. Tant qu'il dort, la ville vit. Taisez-vous là-dessus. »",
                List.of(rapporter(Reg.DRAGON_SCALE.get(), 4, "Rapporter 4 écailles de dragon"),
                        explorer("montagne_solitaire", "Pousser jusqu'au pied de la Montagne"),
                        tuer("ringsofash:warg", 10, "Écarter 10 wargs de la route du nord")),
                List.of(), List.of(st(Reg.KNIGHT_CHESTPLATE, 1), st(Reg.RUNE_FIRE, 1)), 58, 17, 450, 22, "esgaroth_4");

        ajoute(l, "esgaroth_b6", "esgaroth", "edoras", H, 5,
                "Les chevaux qu'on nous doit",
                "« Le Rohan nous a acheté du fer il y a trois ans et paie en chevaux qui n'arrivent jamais. Allez le leur rappeler. Poliment. »",
                "« Trois ans ? Alors la route est coupée, pas notre parole. Prenez-les, et dites-leur pourquoi. »",
                List.of(explorer("edoras", "Atteindre Edoras"),
                        parler("edoras", "Réclamer la dette à l'ancien d'Edoras"),
                        tuer("ringsofash:wild_man", 10, "Traverser les terres des hommes sauvages")),
                List.of(), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.GONDOR_COIN, 60)), 70, 19, 540, 26, "esgaroth_b4");

        ajoute(l, "esgaroth_b7", "esgaroth", "esgaroth", H, 5,
                "Le feu sous le lac",
                "« Il y a une chaleur sous l'eau à l'est, là où rien ne gèle jamais. Mes pêcheurs ont peur. Allez voir, et rapportez-moi ce qui chauffe. »",
                "« Des cœurs de braise, sous notre lac. C'est le feu d'Udûn, celui des profondeurs. Il faut le dire au sud. »",
                List.of(rapporter(Reg.EMBER_CORE.get(), 2, "Rapporter 2 cœurs de braise"),
                        tuer("ringsofash:fire_demon", 3, "Abattre 3 démons de feu"),
                        rapporter(Reg.DEMON_HEART.get(), 1, "Rapporter un cœur de démon")),
                List.of(st(Reg.WATER_PHIAL, 2)), List.of(st(Reg.MITHRIL_HELMET, 1), st(Reg.RUNE_ICE, 1)), 85, 22, 650, 30, "esgaroth_b5");

        // ================================================= Edoras, suite
        ajoute(l, "edoras_b1", "edoras", "edoras", H, 2,
                "Les juments du pré long",
                "« Des wargs ont dispersé le troupeau et nos poulains sont dehors. Chassez-les loin, puis ramenez-moi de quoi nourrir ceux qui restent. »",
                "« Le troupeau est rentré. Un cavalier qui marche à pied, ça nous change. »",
                List.of(tuer("ringsofash:warg", 10, "Abattre 10 wargs dans la plaine"),
                        rapporter(Items.HAY_BLOCK, 12, "Rapporter 12 ballots de foin")),
                List.of(), List.of(st(Reg.ROHAN_BOOTS, 1), st(Reg.ROAST_BOAR, 3)), 18, 7, 140, -8);

        ajoute(l, "edoras_b2", "edoras", "edoras", H, 3,
                "Le cor du guetteur",
                "« Chaque colline avait son cor, et chaque cor son homme. Celle du nord s'est tue. Montez-y, et rapportez le cor si l'homme n'y est plus. »",
                "« Il est mort à son poste, alors. Nous sonnerons son cor à sa place. Vous avez fait le chemin, le reste nous regarde. »",
                List.of(trouver(Reg.HORN.get(), "cor_guetteur", "Retrouver le cor du guetteur"),
                        tuer("ringsofash:orc", 10, "Abattre 10 orques sur la colline")),
                List.of(), List.of(st(Reg.WAR_HORN, 1), st(Reg.ROHAN_HELMET, 1)), 32, 12, 260, 5, "edoras_2");

        ajoute(l, "edoras_b3", "edoras", "edoras", H, 3,
                "Les sangliers de guerre",
                "« Les hommes sauvages montent des sangliers et brûlent nos fermes de l'ouest. Prenez-en assez pour qu'ils comptent leurs morts avant de revenir. »",
                "« L'ouest dormira. Jusqu'à la prochaine lune, du moins. »",
                List.of(tuer("ringsofash:wild_man", 14, "Abattre 14 hommes sauvages"),
                        rapporter(Reg.BOAR_TUSK.get(), 6, "Rapporter 6 défenses de sanglier")),
                List.of(), List.of(st(Reg.MAN_GREATSWORD, 1), st(Reg.HEALING_BALM, 3)), 38, 13, 310, 10, "edoras_1");

        ajoute(l, "edoras_b4", "edoras", "edoras", H, 4,
                "Le cheval blanc",
                "« Un étalon blanc court seul depuis la mort de son cavalier. Personne ne l'approche. Rapportez-moi de quoi l'amadouer, et nous verrons bien. »",
                "« Il a mangé dans votre main. Alors il est à vous autant qu'à nous. »",
                List.of(rapporter(Items.GOLDEN_APPLE, 3, "Rapporter 3 pommes d'or"),
                        rapporter(Reg.BI_WILD_WHEAT.get(), 24, "Rapporter 24 blés sauvages"),
                        rapporter(Items.LEAD, 2, "Rapporter 2 longes")),
                List.of(), List.of(st(Reg.ROHAN_LEGGINGS, 1), st(Reg.RUNE_SPEED_2, 1)), 46, 15, 370, 16, "edoras_3");

        ajoute(l, "edoras_b5", "edoras", "edoras", H, 4,
                "Ce que murmure le conseiller",
                "« Un homme chuchote à l'oreille de nos maîtres et nos armées ne marchent plus. Trouvez ce qu'il reçoit, et de qui. Discrètement. »",
                "« De l'or d'Isengard, dans sa cassette. Nous savons maintenant pourquoi le roi dort les yeux ouverts. »",
                List.of(explorer("orthanc", "Remonter la piste jusqu'à Orthanc"),
                        tuer("ringsofash:sorcerer", 4, "Abattre 4 sorciers sur le chemin"),
                        rapporter(Reg.BI_GOLD_PILE.get(), 2, "Rapporter la preuve : 2 tas d'or d'Isengard")),
                List.of(), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.SIGHT_RUNE, 1)), 56, 17, 440, 20, "edoras_4");

        ajoute(l, "edoras_b6", "edoras", "gouffre_de_helm", H, 5,
                "L'appel du Gouffre",
                "« Si Edoras tombe, le Gouffre tient. Portez-y nos vivres et nos fers avant que la route ne soit coupée. Après, il sera trop tard pour tout le monde. »",
                "« Vous arrivez à temps. D'une heure, peut-être. Entrez, et refermez derrière vous. »",
                List.of(rapporter(Items.BREAD, 32, "Porter 32 pains au Gouffre"),
                        rapporter(Items.IRON_INGOT, 24, "Porter 24 lingots de fer"),
                        parler("gouffre_de_helm", "Remettre le convoi à l'ancien du Gouffre")),
                List.of(st(Items.BREAD, 32), st(Items.IRON_INGOT, 24)),
                List.of(st(Reg.ROHAN_HELMET, 1), st(Reg.GONDOR_COIN, 50)), 68, 19, 520, 24, "edoras_b3");

        ajoute(l, "edoras_b7", "edoras", "edoras", H, 5,
                "La charge de l'aube",
                "« Nous sortirons par la grande porte au lever du jour, et nous ne reviendrons peut-être pas. Chevauchez avec nous, ou tenez-vous à l'écart : je ne vous en voudrai pas. »",
                "« Vous avez chargé avec le Rohan. Il y a des hommes qui vivent toute leur vie sans pouvoir dire ça. »",
                List.of(tuer("ringsofash:war_orc", 20, "Abattre 20 orques de guerre"),
                        tuer("ringsofash:orc_chief", 3, "Abattre 3 chefs orques"),
                        rapporter(Reg.ORC_BANNER.get(), 2, "Rapporter 2 bannières prises")),
                List.of(st(Reg.HEALING_BALM, 2)), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.MAN_GREATSWORD, 1), st(Reg.RUNE_DAMAGE_2, 1)), 88, 23, 680, 30, "edoras_b6");

        // ================================================= le Gouffre de Helm, suite
        ajoute(l, "helm_b1", "gouffre_de_helm", "gouffre_de_helm", H, 2,
                "Les réserves de la caverne",
                "« Un siège se gagne au cellier avant de se gagner au mur. Nos réserves sont basses et personne n'ose sortir. Vous, vous pouvez. »",
                "« De quoi tenir deux mois de plus. Les hommes mangeront, donc les hommes tiendront. »",
                List.of(rapporter(Items.DRIED_KELP, 32, "Rapporter 32 vivres séchés"),
                        rapporter(Reg.CRAM.get(), 12, "Rapporter 12 crams")),
                List.of(), List.of(st(Reg.KNIGHT_BOOTS, 1), st(Reg.HEALING_BALM, 2)), 16, 7, 130, -8);

        ajoute(l, "helm_b2", "gouffre_de_helm", "gouffre_de_helm", H, 3,
                "La brèche du mur",
                "« Le mur a une faiblesse là où l'eau passe. Les nôtres le savent depuis toujours ; je crains que d'autres l'aient appris. Bouchez-la avant qu'on nous l'apprenne de force. »",
                "« Scellée. Si quelqu'un tente encore par là, il lui faudra plus que de la poudre. »",
                List.of(rapporter(Items.STONE_BRICKS, 64, "Rapporter 64 pierres taillées"),
                        tuer("ringsofash:orc", 12, "Chasser 12 orques venus repérer le mur")),
                List.of(), List.of(st(Reg.KNIGHT_LEGGINGS, 1), st(Reg.GONDOR_COIN, 25)), 30, 11, 240, 5, "helm_1");

        ajoute(l, "helm_b3", "gouffre_de_helm", "gouffre_de_helm", H, 3,
                "Les blessés de la caverne",
                "« Nous avons plus de blessés que de lits et plus de lits que de remèdes. Trouvez-moi de quoi soigner, ou trouvez-moi de quoi creuser des tombes. »",
                "« Douze hommes marcheront encore grâce à ça. Je ne vous demanderai pas où vous l'avez pris. »",
                List.of(rapporter(Reg.ATHELAS.get(), 12, "Rapporter 12 feuilles d'athelas"),
                        rapporter(Reg.HEALING_BALM.get(), 6, "Rapporter 6 baumes de soin"),
                        rapporter(Reg.ANTIDOTE.get(), 4, "Rapporter 4 antidotes")),
                List.of(), List.of(st(Reg.KNIGHT_HELMET, 1), st(Reg.LIFE_RUNE, 1)), 36, 13, 300, 10, "helm_2");

        ajoute(l, "helm_b4", "gouffre_de_helm", "gouffre_de_helm", H, 4,
                "La poudre d'Isengard",
                "« Ils ont un feu qui mange la pierre. Je veux savoir ce que c'est avant de le voir sous mon mur. Rapportez-m'en, et rapportez-moi celui qui le porte. »",
                "« Alors c'est une poudre, pas une sorcellerie. Une poudre, ça se mouille. Merci : vous venez de sauver ce mur. »",
                List.of(rapporter(Reg.SMOKE_POWDER.get(), 16, "Rapporter 16 poudres"),
                        tuer("ringsofash:war_orc", 16, "Abattre 16 orques de guerre"),
                        tuer("ringsofash:sorcerer", 2, "Abattre 2 sorciers porteurs")),
                List.of(), List.of(st(Reg.KNIGHT_CHESTPLATE, 1), st(Reg.RUNE_PROTECTION_2, 1)), 52, 16, 420, 18, "helm_b2");

        ajoute(l, "helm_b5", "gouffre_de_helm", "gouffre_de_helm", H, 4,
                "Les chemins sous la montagne",
                "« Il y a des galeries derrière la caverne profonde. Si elles mènent dehors, elles mènent aussi dedans. Allez au bout, et dites-moi ce qu'il y a de l'autre côté. »",
                "« Un passage, et des trolls dedans. Nous le murerons. Mieux vaut perdre une issue que gagner une porte. »",
                List.of(tuer("ringsofash:cave_troll", 8, "Abattre 8 trolls des cavernes"),
                        tuer("ringsofash:goblin", 20, "Abattre 20 gobelins dans les galeries"),
                        rapporter(Reg.TROLL_TOOTH.get(), 5, "Rapporter 5 dents de troll")),
                List.of(st(Items.TORCH, 32)), List.of(st(Reg.MAN_SWORD, 1), st(Reg.RUNE_CAVE, 1)), 58, 17, 460, 22, "helm_3");

        ajoute(l, "helm_b6", "gouffre_de_helm", "edoras", H, 5,
                "Les feux d'alarme",
                "« Rallumez les bûchers d'alarme entre ici et Edoras. Qu'on nous voie venir, ou qu'on vienne à nous. Dans les deux cas, nous ne serons plus seuls. »",
                "« Nous avons vu vos feux depuis la grande porte. Toute la plaine les a vus. Le Rohan répond. »",
                List.of(rapporter(Reg.BI_ALARM_PYRE.get(), 6, "Dresser 6 bûchers d'alarme"),
                        explorer("edoras", "Rejoindre Edoras par la route des feux"),
                        parler("edoras", "Annoncer les feux à l'ancien d'Edoras")),
                List.of(st(Reg.BI_ALARM_PYRE, 6)), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.WAR_HORN, 1)), 70, 20, 540, 26, "helm_b4");

        ajoute(l, "helm_b7", "gouffre_de_helm", "gouffre_de_helm", H, 5,
                "La nuit sans fin",
                "« Ils viennent ce soir, dix mille contre nous. Tenez le mur jusqu'au jour. Je ne vous promets rien d'autre que le jour. »",
                "« Le soleil. Je ne l'avais jamais regardé comme ça. Prenez ce que vous voulez de l'armurerie, elle est à vous. »",
                List.of(tuer("ringsofash:war_orc", 30, "Tenir le mur : 30 orques de guerre"),
                        tuer("ringsofash:orc_chief", 4, "Abattre 4 chefs orques"),
                        tuer("ringsofash:shadow_chief", 1, "Abattre le chef de l'ombre")),
                List.of(st(Reg.HEALING_BALM, 3), st(Reg.ANTIDOTE, 2)),
                List.of(st(Reg.KNIGHT_CHESTPLATE, 1), st(Reg.MAN_GREATSWORD, 1), st(Reg.RUNE_THORNS_2, 1)), 95, 25, 720, 32, "helm_b5");

        // ================================================= Minas Tirith, suite
        ajoute(l, "tirith_b1", "minas_terith", "minas_terith", H, 2,
                "Les archives du sixième cercle",
                "« Personne n'a lu ces rayons depuis trois générations et la poussière y est plus épaisse que le savoir. Classez, recopiez, et rapportez ce qui compte. »",
                "« Vous lisez le vieux parler ? Alors revenez : il y a ici de quoi occuper une vie. »",
                List.of(rapporter(Items.BOOK, 12, "Rapporter 12 livres recopiés"),
                        rapporter(Items.PAPER, 32, "Rapporter 32 feuilles")),
                List.of(), List.of(st(Reg.GONDOR_HELMET, 1), st(Reg.GONDOR_COIN, 25)), 18, 7, 140, -5);

        ajoute(l, "tirith_b2", "minas_terith", "minas_terith", H, 3,
                "L'arbre blanc",
                "« L'arbre de la cour est mort et nul ne replante à sa place. Apportez-moi une fleur du vieil arbre, prise là où il en reste. Je veux croire qu'il refleurira. »",
                "« Elle est vivante. Dans ma main. Gardez cela pour vous : la cité n'est pas prête à l'espérer. »",
                List.of(rapporter(Reg.BI_WHITE_TREE_BLOOM.get(), 3, "Rapporter 3 fleurs de l'arbre blanc"),
                        rapporter(Reg.LIVING_SAP.get(), 4, "Rapporter 4 sèves vives")),
                List.of(), List.of(st(Reg.GONDOR_CHESTPLATE, 1), st(Reg.BI_WHITE_TREE_BLOOM, 1)), 34, 12, 280, 8, "tirith_1");

        ajoute(l, "tirith_b3", "minas_terith", "minas_terith", H, 3,
                "La clef runique",
                "« Une porte du troisième niveau n'a plus de clef, et ce qu'il y a derrière n'a plus de nom. Trouvez la clef. Nous ouvrirons ensemble, s'il le faut. »",
                "« Elle tourne encore. Nous ouvrirons demain, de jour, et avec des gardes. »",
                List.of(trouver(Reg.RUNE_KEY.get(), "clef_runique", "Retrouver la clef runique"),
                        tuer("ringsofash:dead_soldier", 10, "Abattre 10 soldats morts")),
                List.of(), List.of(st(Reg.GONDOR_LEGGINGS, 1), st(Reg.LIGHT_PHIAL, 2)), 40, 13, 320, 12, "tirith_2");

        ajoute(l, "tirith_b4", "minas_terith", "minas_terith", H, 4,
                "Les morts de la vallée",
                "« Nos sentinelles de l'est ne rentrent plus. Celles qui rentrent ne parlent plus. Allez dans la vallée et rapportez-moi de quoi comprendre. »",
                "« De la poussière de spectre. Alors ce n'est pas la peur qui les a pris, c'est autre chose. Dites-le bas. »",
                List.of(tuer("ringsofash:dead_soldier", 16, "Abattre 16 soldats morts"),
                        rapporter(Reg.WIGHT_DUST.get(), 6, "Rapporter 6 poussières de spectre"),
                        rapporter(Reg.WRAITH_ESSENCE.get(), 2, "Rapporter 2 essences de spectre")),
                List.of(st(Reg.LIGHT_PHIAL, 2)), List.of(st(Reg.GONDOR_BOOTS, 1), st(Reg.RUNE_LIGHT, 1)), 54, 16, 430, 18, "tirith_3");

        ajoute(l, "tirith_b5", "minas_terith", "minas_terith", H, 4,
                "Ce qui regarde depuis Morgul",
                "« Une lueur verte monte de la vallée maudite et nos guetteurs en rêvent la nuit. Approchez-vous assez pour voir, et pas assez pour être vu. »",
                "« Vous en êtes revenu avec vos yeux et votre nom. Peu de gens peuvent le dire. »",
                List.of(explorer("minas_morgul", "Approcher Minas Morgul"),
                        tuer("ringsofash:shadow_rider", 3, "Échapper à 3 cavaliers noirs"),
                        rapporter(Reg.BI_MORGUL_GLOW.get(), 4, "Rapporter 4 lueurs de Morgul")),
                List.of(st(Reg.SHADE_PHIAL, 2)), List.of(st(Reg.GONDOR_CHESTPLATE, 1), st(Reg.RUNE_BLACK, 1)), 64, 18, 500, 22, "tirith_b4");

        ajoute(l, "tirith_b6", "minas_terith", "argonath", H, 5,
                "La garde du fleuve",
                "« L'Anduin est notre dernier mur. Portez l'ordre aux rôdeurs des Argonath : qu'ils tiennent le passage, quoi qu'il leur en coûte. »",
                "« Un ordre de la Cité, enfin. Nous tenions déjà, mais c'est plus facile quand quelqu'un vous l'a demandé. »",
                List.of(explorer("argonath", "Descendre jusqu'aux Argonath"),
                        parler("argonath", "Remettre l'ordre aux rôdeurs"),
                        tuer("ringsofash:orc", 16, "Dégager la rive de 16 orques")),
                List.of(st(Reg.ANCIENT_SCROLL, 1)), List.of(st(Reg.RANGER_CLOAK, 1), st(Reg.MAN_BOW, 1)), 72, 20, 560, 25, "tirith_b3");

        ajoute(l, "tirith_b7", "minas_terith", "minas_terith", H, 5,
                "Le siège",
                "« Ils seront sous nos murs avant la fin du mois. Tout ce que vous rapporterez, un homme le portera. Tout ce que vous tuerez, un homme ne l'affrontera pas. »",
                "« La Cité tient. Vous y êtes pour quelque chose, et je tiens à ce qu'on l'écrive. »",
                List.of(tuer("ringsofash:war_orc", 25, "Abattre 25 orques de guerre"),
                        tuer("ringsofash:troll_chief", 2, "Abattre 2 chefs trolls aux portes"),
                        rapporter(Items.ARROW, 128, "Fournir 128 flèches aux archers")),
                List.of(st(Reg.HEALING_BALM, 3)),
                List.of(st(Reg.MITHRIL_CHESTPLATE, 1), st(Reg.RUNE_PROTECTION_3, 1)), 100, 26, 760, 32, "tirith_b5");

        // ================================================= les Argonath, suite
        ajoute(l, "argonath_b1", "argonath", "argonath", H, 2,
                "Les pierres du passage",
                "« Les crues ont descellé les marches sous les statues. Un rôdeur y a déjà laissé une jambe. Remontez-moi de quoi les refaire. »",
                "« Les marches tiennent. Les Argonath nous survivront encore un peu. »",
                List.of(rapporter(Reg.BI_WHITE_STONE.get(), 32, "Rapporter 32 pierres blanches"),
                        rapporter(Reg.BI_PEBBLES.get(), 16, "Rapporter 16 galets du fleuve")),
                List.of(), List.of(st(Reg.RANGER_CLOAK, 1), st(Reg.GONDOR_COIN, 20)), 16, 7, 130, -5);

        ajoute(l, "argonath_b2", "argonath", "argonath", H, 3,
                "Ce que le fleuve a emporté",
                "« Une barque a chaviré au printemps avec tout ce qu'un homme possédait. Le fleuve rend toujours, mais pas toujours où l'on cherche. »",
                "« Sa veuve aura au moins ça. Ne lui dites pas où vous l'avez trouvé. »",
                List.of(trouver(Reg.DWARVEN_SIGNET.get(), "sceau_nain", "Retrouver le coffret au fil de l'eau"),
                        tuer("ringsofash:lurker", 8, "Abattre 8 rôdeurs dans les hauts-fonds")),
                List.of(), List.of(st(Reg.MAN_DAGGER, 1), st(Reg.GONDOR_COIN, 30)), 30, 11, 240, 5, "argonath_2");

        ajoute(l, "argonath_b3", "argonath", "argonath", H, 3,
                "Les guetteurs de la rive est",
                "« Quelque chose traverse de nuit et ne laisse que des traces de botte ferrée. Veillez une nuit avec nous, et nous saurons combien ils sont. »",
                "« Vingt par nuit, toutes les nuits. Ce n'est pas une patrouille, c'est un déménagement. »",
                List.of(tuer("ringsofash:orc", 18, "Abattre 18 orques au passage"),
                        rapporter(Reg.ORC_TOOTH.get(), 10, "Rapporter 10 dents d'orque")),
                List.of(), List.of(st(Reg.MAN_BOW, 1), st(Reg.SIGHT_RUNE, 1)), 36, 13, 300, 10, "argonath_1");

        ajoute(l, "argonath_b4", "argonath", "argonath", H, 4,
                "Les aigles des hauteurs",
                "« Les grands aigles nichent au-dessus du défilé. On dit qu'une plume des leurs porte chance ; moi je dis qu'elle porte un message plus vite qu'un cheval. Négociez. »",
                "« Donnée, pas arrachée. C'est la seule façon avec eux. Vous apprenez vite. »",
                List.of(rapporter(Reg.GIANT_EAGLE_FEATHER.get(), 3, "Obtenir 3 plumes d'aigle géant"),
                        rapporter(Reg.SMOKED_VENISON.get(), 8, "Apporter 8 viandes fumées en offrande")),
                List.of(), List.of(st(Reg.WIND_FEATHER, 2), st(Reg.RUNE_WIND, 1)), 48, 15, 380, 16, "argonath_3");

        ajoute(l, "argonath_b5", "argonath", "argonath", H, 4,
                "La cache du rôdeur",
                "« Un des nôtres est mort sans dire où il cachait ses relevés. Dix ans de passages notés jour par jour. Cela vaut une armée, pour qui sait lire. »",
                "« Dix ans. Et tout y est. Nous saurons désormais où ils passeront avant eux. »",
                List.of(trouver(Reg.ANCIENT_SCROLL.get(), "parchemin_ancien", "Retrouver les relevés du rôdeur"),
                        tuer("ringsofash:cave_thief", 10, "Écarter 10 pilleurs de la cache")),
                List.of(), List.of(st(Reg.RANGER_CLOAK, 1), st(Reg.RUNE_SPEED_2, 1)), 54, 16, 420, 20, "argonath_b3");

        ajoute(l, "argonath_b6", "argonath", "minas_terith", H, 5,
                "Ce qu'il faut dire à la Cité",
                "« Nous ne tiendrons pas le passage un hiver de plus. Allez le dire à Minas Tirith, avec nos comptes. Qu'ils envoient des hommes ou qu'ils cessent d'écrire. »",
                "« Vos comptes sont lus. Des hommes partiront. Pas assez, jamais assez, mais ils partiront. »",
                List.of(explorer("minas_terith", "Remonter jusqu'à Minas Tirith"),
                        parler("minas_terith", "Porter les comptes au Seigneur de la Cité"),
                        tuer("ringsofash:war_orc", 12, "Forcer le passage : 12 orques de guerre")),
                List.of(st(Reg.ANCIENT_SCROLL, 1)), List.of(st(Reg.GONDOR_CHESTPLATE, 1), st(Reg.GONDOR_COIN, 60)), 70, 20, 540, 26, "argonath_b5");

        ajoute(l, "argonath_b7", "argonath", "argonath", H, 5,
                "Le dernier gué",
                "« S'ils passent ici, ils passent partout. Nous serons douze contre leur armée. Restez, et nous serons treize. »",
                "« Treize. Et le fleuve est toujours à nous. Allez dormir : vous l'avez mérité plus que nous. »",
                List.of(tuer("ringsofash:war_orc", 22, "Tenir le gué : 22 orques de guerre"),
                        tuer("ringsofash:orc_chief", 3, "Abattre 3 chefs orques"),
                        tuer("ringsofash:warg", 12, "Abattre 12 wargs")),
                List.of(st(Reg.HEALING_BALM, 2)), List.of(st(Reg.MAN_GREATSWORD, 1), st(Reg.RUNE_DAMAGE_2, 1)), 88, 23, 680, 30, "argonath_b6");

        return l;
    }

    private static void charge() {
        if (tous != null) return;
        Map<String, Contrat> m = new LinkedHashMap<>();
        Map<String, List<Contrat>> v = new LinkedHashMap<>();
        List<String> villes = net.ringsofash.world.Towns.all();
        for (Contrat c : batir()) {
            // un garde-fou : deux contrats ne doivent jamais partager un identifiant
            if (m.containsKey(c.id())) throw new IllegalStateException("contrat en double : " + c.id());
            // un contrat dont le village n'existe pas sur la carte n'a pas lieu d'etre
            if (!villes.contains(c.ville()) || !villes.contains(c.rendu())) continue;
            m.put(c.id(), c);
            v.computeIfAbsent(c.ville(), k -> new ArrayList<>()).add(c);
        }
        for (List<Contrat> l : v.values()) l.sort((a, b) -> a.rang() - b.rang());
        tous = m;
        parVille = v;
    }

    public static Contrat get(String id) { charge(); return tous.get(id); }

    public static List<Contrat> ville(String cle) { charge(); return parVille.getOrDefault(cle, List.of()); }

    public static List<Contrat> tous() { charge(); return List.copyOf(tous.values()); }

    /** combien de contrats de ce village le joueur a deja rendus */
    public static int rendus(PlayerLore lore, String ville) {
        int n = 0;
        for (String id : lore.contratsFinis) {
            Contrat c = get(id);
            if (c != null && c.ville().equals(ville)) n++;
        }
        return n;
    }

    /**
     * Ce village propose-t-il ce contrat au joueur aujourd'hui ? Il faut la reputation demandee,
     * les contrats prealables, et le rang precedent entame : un inconnu n'herite pas des affaires
     * serieuses du village des son arrivee.
     */
    public static boolean offert(PlayerLore lore, Contrat c) {
        if (lore.contratsFinis.contains(c.id()) || lore.contratsActifs.containsKey(c.id())) return false;
        if (lore.rep(c.peuple()) < c.repMin()) return false;
        for (String a : c.apres()) if (!lore.contratsFinis.contains(a)) return false;
        return rendus(lore, c.ville()) >= palier(c.rang());
    }

    /** la raison pour laquelle il n'est pas encore offert, pour l'afficher au joueur */
    public static String verrou(PlayerLore lore, Contrat c) {
        if (lore.rep(c.peuple()) < c.repMin())
            return "Réputation requise chez les " + c.peuple().label + " : " + c.repMin() + " (vous : " + lore.rep(c.peuple()) + ")";
        for (String a : c.apres()) {
            Contrat p = get(a);
            if (p != null && !lore.contratsFinis.contains(a)) return "Terminez d'abord « " + p.titre() + " »";
        }
        int faut = palier(c.rang());
        if (rendus(lore, c.ville()) < faut)
            return "Rendez " + faut + " contrats à ce village (vous : " + rendus(lore, c.ville()) + ")";
        return "";
    }

    /**
     * Combien de contrats rendus ce village exige avant d'ouvrir ce rang.
     *
     * Le plafond etait a quatre quand chaque village n'offrait que cinq affaires ordinaires :
     * passe le rang trois, plus rien ne retenait. Avec une douzaine de contrats par village,
     * l'echelle peut monter sans jamais demander plus que ce que le village propose.
     */
    public static int palier(int rang) { return Math.min((rang - 1) * 2, 8); }

    /** tous les identifiants, dans un ordre stable : sert a encoder l'etat sur le reseau */
    public static List<String> ids() { charge(); return List.copyOf(tous.keySet()); }

    private static final List<Kind> KINDS = Arrays.asList(Kind.values());
    public static Kind kind(int i) { return KINDS.get(i); }
}
