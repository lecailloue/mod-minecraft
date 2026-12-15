package net.ringsofash.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.ringsofash.data.Contracts;
import net.ringsofash.data.Contracts.Contrat;
import net.ringsofash.data.Contracts.Obj;
import net.ringsofash.data.PlayerLore;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.ringsofash.RingsOfAsh;
import net.ringsofash.data.Net.ClientLore;
import net.ringsofash.data.People;
import net.ringsofash.world.MapData;
import net.ringsofash.world.Towns;

/**
 * La fenetre d'une ville, ouverte d'un clic sur son nom depuis la carte.
 *
 * Le fond est la texture dessinee a la main : on ne redessine rien par-dessus, on se
 * contente de poser le plan de la ville dans son cadre, son nom a la place du mot
 * efface, les quetes dans la colonne de droite et le remplissage de la barre du bas.
 */
public class TownScreen extends Screen {
    private static final ResourceLocation TEX = RingsOfAsh.id("textures/gui/ville.png");
    private static final int W = 176, H = 166;

    // les zones relevees sur la texture elle-meme
    private static final int MAP_X = 13, MAP_Y = 11, MAP_W = 101, MAP_H = 72;
    private static final int NAME_X = 63, NAME_Y = 88;          // centre du mot efface
    private static final float NAME_SCALE = 1.4F;
    private static final int QUEST_X = 121, QUEST_Y = 26, QUEST_W = 50;
    private static final int TITLE_X = 121, TITLE_Y = 8;        // a la place du mot efface
    private static final int BAR_X = 13, BAR_Y = 144, BAR_W = 150, BAR_H = 9;
    /** la colonne des quetes s'arrete la : en dessous commence le bas du cadre */
    private static final int BAS = 130;
    /** l'echelle d'ecriture de la colonne, et la hauteur d'une ligne qui en decoule */
    private static final float ECH = 0.75F;
    private static final int PAS = 7;
    /** le remplissage laisse voir les graduations de la barre */
    private static final int FILL = 0xB4C9A04A;
    /** cote de la texture du plan : assez grand pour tenir un bloc par pixel */
    private static final int PLAN = 640;

    private final String key;
    private final int wx, wz;
    private final People who;
    private int x0, y0;
    /** premiere ligne affichee de la colonne : la liste depasse toujours la hauteur du cadre */
    private int defil;

    public TownScreen(String key, int wx, int wz) {
        super(Component.literal(MapScreen.pretty(key)));
        this.key = key;
        this.wx = wx;
        this.wz = wz;
        People o = Towns.owner(wx, wz);
        this.who = o == null ? People.HUMAN : o;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g, mx, my, pt);
        x0 = (this.width - W) / 2;
        y0 = (this.height - H) / 2;
        g.blit(TEX, x0, y0, 0, 0, W, H, 256, 256);

        plan(g);
        name(g);
        title(g);
        Contrat survole = quests(g, mx, my);
        bar(g);
        if (survole != null) g.renderComponentTooltip(this.font, detail(survole), mx, my);
    }

    /** le plan de la ville : au bloc pres, dessine a part pour cette fenetre */
    private void plan(GuiGraphics g) {
        // on cadre sur le coeur de la ville, pas sur tout son rayon protege :
        // au-dela de ~170 blocs les maisons ne font plus qu'un pixel
        int span = Math.min(170, Math.max(80, Towns.radius(key)));
        // le meme fond que la carte du menu M : parchemin, ou relief si elle est devoilee
        MapScreen.ensureTexture();
        MapScreen.fond(g, x0 + MAP_X, y0 + MAP_Y, MAP_W, MAP_H, wx - span / 2.0, wz - span / 2.0, span);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        ResourceLocation fin = MapScreen.plan(wx, wz, span, PLAN);
        if (fin != null) g.blit(fin, x0 + MAP_X, y0 + MAP_Y, MAP_W, MAP_H, 0F, 0F, PLAN, PLAN, PLAN, PLAN);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        Ui.icon(g, Ui.I_PIN, x0 + MAP_X + MAP_W / 2, y0 + MAP_Y + MAP_H / 2 - 4, 0xFFFFD070);
    }

    /** le nom de la ville, a la place du mot que portait la texture */
    private void name(GuiGraphics g) {
        String n = MapScreen.pretty(key);
        float w = this.font.width(n) * NAME_SCALE;
        g.pose().pushPose();
        g.pose().translate(x0 + NAME_X - w / 2F, y0 + NAME_Y, 0);
        g.pose().scale(NAME_SCALE, NAME_SCALE, 1F);
        g.drawString(this.font, n, 0, 0, 0xFFC9A04A, false);
        g.pose().popPose();
    }

    /** « Quêtes », dans la meme ecriture que le nom de la ville, avec le compte des rendues */
    private void title(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(x0 + TITLE_X, y0 + TITLE_Y, 0);
        g.pose().scale(1.25F, 1.25F, 1F);
        g.drawString(this.font, "Quêtes", 0, 0, 0xFFC9A04A, false);
        g.pose().popPose();
        List<Contrat> cs = Contracts.ville(key);
        if (cs.isEmpty()) return;
        int finis = 0;
        for (Contrat c : cs) if (ClientLore.finis.contains(c.id())) finis++;
        String n = finis + " sur " + cs.size();
        petit(g, n, x0 + QUEST_X + QUEST_W - (int) (this.font.width(n) * ECH), y0 + TITLE_Y + 11, 0xFF8C7A52);
    }

    /** dessine la colonne et rend le contrat survole, que l'appelant affichera en dernier */
    private Contrat quests(GuiGraphics g, int mx, int my) {
        List<Object[]> entrees = entrees();
        // une seule ligne par quete, tronquee : la colonne fait cinquante pixels et treize
        // titres replies sur trois lignes chacun n'en laissaient voir que trois. Le titre
        // entier, et tout le reste, sont dans l'infobulle.
        int haut = (BAS - QUEST_Y) / PAS;
        defil = Math.max(0, Math.min(defil, Math.max(0, entrees.size() - haut)));

        int y = y0 + QUEST_Y;
        Contrat survole = null;
        for (int i = defil; i < entrees.size() && i < defil + haut; i++, y += PAS) {
            Object[] e = entrees.get(i);
            petit(g, tronque((String) e[0]), x0 + QUEST_X, y, (Integer) e[1] | 0xFF000000);
            if (mx >= x0 + QUEST_X && mx < x0 + QUEST_X + QUEST_W && my >= y && my < y + PAS)
                survole = (Contrat) e[2];
        }
        // la liste depasse le cadre : deux chevrons disent qu'il y a autre chose
        if (defil > 0) petit(g, "\u25B4", x0 + QUEST_X + QUEST_W - 4, y0 + QUEST_Y - 7, 0xFF8C7A52);
        if (defil + haut < entrees.size()) petit(g, "\u25BE", x0 + QUEST_X + QUEST_W - 4, y0 + BAS, 0xFF8C7A52);
        return survole;
    }

    /** la colonne est etroite : on ecrit plus petit, sinon rien n'y tient */
    private void petit(GuiGraphics g, String texte, int x, int y, int couleur) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ECH, ECH, 1F);
        g.drawString(this.font, texte, 0, 0, couleur, false);
        g.pose().popPose();
    }

    /** coupe au dernier mot qui tient dans la colonne, et marque la coupe */
    private String tronque(String t) {
        int large = (int) (QUEST_W / ECH);
        if (this.font.width(t) <= large) return t;
        return this.font.plainSubstrByWidth(t, large - this.font.width("\u2026")) + "\u2026";
    }

    /** une ligne par contrat du village, avec sa marque et sa couleur selon l'etat */
    private List<Object[]> entrees() {
        List<Object[]> out = new ArrayList<>();
        // la quete principale commence dans les mines naines des Monts de Fer
        if (key.equals("montagne_solitaire") && ClientLore.quest < 1)
            out.add(new Object[]{"\u00BB L'Anneau de Cendre", 0xFFD86A, null});
        PlayerLore lore = BoardScreen.faux();
        for (Contrat c : Contracts.ville(key)) {
            int etat = etat(lore, c);
            out.add(new Object[]{MARQUES[etat] + " " + c.titre(), COULEURS[etat], c});
        }
        if (out.isEmpty()) out.add(new Object[]{"Rien à faire ici pour l'instant.", 0x7A7266, null});
        return out;
    }

    /** 0 rendu, 1 en cours, 2 a prendre, 3 verrouille */
    private int etat(PlayerLore lore, Contrat c) {
        if (ClientLore.finis.contains(c.id())) return 0;
        if (ClientLore.contrats.containsKey(c.id())) return 1;
        return Contracts.offert(lore, c) ? 2 : 3;
    }

    private static final String[] MARQUES = {"\u00B7", "\u00BB", "+", "\u00D7"};
    private static final int[] COULEURS = {0x7FA86A, 0xFFD86A, 0xD8CCA8, 0x7A7266};
    private static final String[] ETATS = {"Rendue", "En cours", "À prendre", "Verrouillée"};

    /**
     * Le detail d'un contrat, au survol : son etat, ses objectifs avec l'avancement, sa
     * recompense. On n'y touche a rien — la fenetre de la ville montre, c'est l'ancien du
     * village qui donne et qui reprend.
     */
    private List<Component> detail(Contrat c) {
        List<Component> out = new ArrayList<>();
        PlayerLore lore = BoardScreen.faux();
        int etat = etat(lore, c);
        out.add(Component.literal(c.titre()).withStyle(Style.EMPTY.withColor(0xFFD86A)));
        out.add(Component.literal(ETATS[etat]).withStyle(Style.EMPTY.withColor(COULEURS[etat])));
        if (etat == 3) {
            String pourquoi = Contracts.verrou(lore, c);
            if (!pourquoi.isEmpty()) out.add(Component.literal(pourquoi).withStyle(Style.EMPTY.withColor(0x9A8F7A)));
        }
        if (c.voyage())
            out.add(Component.literal("À rendre à " + MapScreen.pretty(c.rendu()))
                    .withStyle(Style.EMPTY.withColor(0xB0A182)));
        int[] av = ClientLore.contrats.get(c.id());
        for (int i = 0; i < c.objs().size(); i++) {
            Obj o = c.objs().get(i);
            String t = "- " + o.texte();
            if (av != null && i < av.length && o.n() > 1) t += " (" + Math.min(av[i], o.n()) + "/" + o.n() + ")";
            out.add(Component.literal(t).withStyle(Style.EMPTY.withColor(0xD8CCA8)));
        }
        StringBuilder r = new StringBuilder();
        if (c.pieces() > 0) r.append(c.pieces()).append(" pièces");
        for (ItemStack st : c.prix()) {
            if (r.length() > 0) r.append(", ");
            r.append(st.getCount()).append(" ").append(st.getHoverName().getString());
        }
        if (r.length() > 0) out.add(Component.literal("Récompense : " + r)
                .withStyle(Style.EMPTY.withColor(0x7FA86A)));
        return out;
    }

    /** la barre du bas se remplit avec la reputation du peuple qui habite ici */
    private void bar(GuiGraphics g) {
        int rep = ClientLore.rep[who.ordinal()];
        int clamped = Math.max(-100, Math.min(100, rep));
        int filled = Math.round((clamped + 100) / 200F * BAR_W);
        if (filled > 0) g.fill(x0 + BAR_X, y0 + BAR_Y, x0 + BAR_X + filled, y0 + BAR_Y + BAR_H, FILL);
        String txt = who.label + " — " + People.rank(rep) + " (" + rep + ")";
        g.drawString(this.font, txt, x0 + BAR_X + (BAR_W - this.font.width(txt)) / 2, y0 + BAR_Y + 1, 0xFFF4E6C0, true);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (mx >= x0 + QUEST_X - 2 && mx <= x0 + QUEST_X + QUEST_W + 6
                && my >= y0 + QUEST_Y - 10 && my <= y0 + BAS + 10) {
            defil = Math.max(0, defil - (int) Math.signum(dy));
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
