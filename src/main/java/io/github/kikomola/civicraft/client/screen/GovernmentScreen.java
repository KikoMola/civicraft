package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Culture;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Policy;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Con que gobierno y con que cartas se rige un pueblo. */
public class GovernmentScreen extends Screen {
    private static final int SIDE = 8;
    private static final int TOP = 28;
    private static final int BOTTOM = 14;
    private static final int SLOT = 24;
    private static final int SLOT_GAP = 3;
    /** Lo que ocupan los huecos y lo que se dice de ellos, por encima de las cartas. */
    private static final int HAND = 40;
    private static final int HEADING = 12;
    private static final int GREEN = TreeScreen.GREEN;
    private static final int LOCKED = 0xFF77746A;
    private static final int RED = 0xFFF0806A;

    /** El gobierno que se ha pulsado una vez y espera a que se confirme. */
    @Nullable
    private Government chosen;
    private int leftWidth;
    private int governmentRow;
    private int cardsX;
    private int cardWidth;
    private int cardRow;

    public GovernmentScreen() {
        super(Tabs.GOVERNMENT.title());
    }

    @Override
    protected void init() {
        leftWidth = Math.clamp(width * 38 / 100, 170, 260);
        governmentRow = Math.min(36, (height - TOP - BOTTOM - 12) / Government.values().length);
        cardsX = SIDE + leftWidth + 12;
        cardWidth = Math.min(210, (width - SIDE - cardsX - 6) / 2);
        int room = height - TOP - HAND - BOTTOM - HEADING;
        int first = cards(Policy.Kind.WAR).size() + cards(Policy.Kind.WILD).size();
        cardRow = Math.min(24, Math.min(room / cards(Policy.Kind.ECONOMY).size(), (room + BOTTOM / 2 - HEADING) / first));
    }

    private static List<Policy> cards(Policy.Kind kind) {
        return Stream.of(Policy.values()).filter(policy -> policy.kind == kind).toList();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Tabs.background(g, width, height);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        Culture culture = game.culture();
        Tabs.render(g, font, Tabs.GOVERNMENT, mouseX, mouseY);
        Component income = Component.translatable("civicraft.culture.income", game.cultureIncome());
        g.drawString(font, income, width - 10 - font.width(income), 6, Ui.VIOLET, true);

        Ui.heading(g, Component.translatable("civicraft.government.choose"), SIDE, TOP - 2, leftWidth);
        for (Government government : Government.values()) {
            renderGovernment(g, culture, government, government == governmentAt(mouseX, mouseY));
        }
        renderHand(g, culture);
        Policy hovered = policyAt(mouseX, mouseY);
        for (Policy.Kind kind : Policy.Kind.values()) {
            Ui.heading(g, kindName(kind), headingX(kind), headingY(kind), cardWidth);
        }
        for (Policy policy : Policy.values()) {
            renderCard(g, culture, policy, policy == hovered);
        }
        Policy placed = placedAt(culture, mouseX, mouseY);
        if (placed != null || hovered != null) {
            g.renderTooltip(font, tooltip(culture, placed != null ? placed : hovered), mouseX, mouseY);
        } else if (governmentAt(mouseX, mouseY) != null) {
            g.renderTooltip(font, tooltip(culture, governmentAt(mouseX, mouseY)), mouseX, mouseY);
        }
    }

    // --- Gobiernos ---

    private int governmentY(Government government) {
        return TOP + 12 + government.ordinal() * governmentRow;
    }

    private void renderGovernment(GuiGraphics g, Culture culture, Government government, boolean lit) {
        int y = governmentY(government);
        int h = governmentRow - 3;
        boolean current = culture.government() == government;
        boolean known = culture.allows(government);
        g.fill(SIDE, y, SIDE + leftWidth, y + h, current ? 0xFF1D3326 : lit && known ? 0xFF33466A : known ? Ui.INK_LIGHT : 0xFF151D2C);
        Ui.frame(g, SIDE, y, leftWidth, h, current ? GREEN : government == chosen ? Ui.GOLD : known ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.renderItem(icon(government), SIDE + 4, y + (h - 16) / 2);
        int textY = y + 3;
        g.drawString(font, name(government), SIDE + 25, textY, current ? GREEN : known ? Ui.PARCHMENT : LOCKED, true);
        int x = SIDE + leftWidth - 6;
        for (Policy.Kind kind : List.of(Policy.Kind.WILD, Policy.Kind.ECONOMY, Policy.Kind.WAR)) {
            for (int i = slots(government, kind); i > 0; i--) {
                x -= 8;
                g.fill(x, textY, x + 6, textY + 8, known ? color(kind) : 0xFF000000 | (color(kind) & 0xFEFEFE) >> 1);
            }
        }
        Component line = government == chosen ? Component.translatable("civicraft.government.confirm")
                : known ? effect(government) : missing(ClientGame.ideaName(government.idea));
        float scale = Ui.smallTextScale();
        List<FormattedCharSequence> lines = font.split(line, (int) ((leftWidth - 31) / scale));
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            small(g, lines.get(i), SIDE + 25, textY + 10 + i * font.lineHeight * scale, scale, government == chosen ? Ui.GOLD : known ? Ui.MUTED : LOCKED);
        }
    }

    static int slots(Government government, Policy.Kind kind) {
        return switch (kind) {
            case WAR -> government.war;
            case ECONOMY -> government.economy;
            case WILD -> government.wild;
        };
    }

    @Nullable
    private Government governmentAt(double x, double y) {
        for (Government government : Government.values()) {
            int top = governmentY(government);
            if (x >= SIDE && x < SIDE + leftWidth && y >= top && y < top + governmentRow - 3) {
                return government;
            }
        }
        return null;
    }

    // --- Cartas puestas ---

    /** Un hueco y lo que hay en el. */
    private record Slot(Policy.Kind kind, @Nullable Policy policy) {
    }

    /** Los huecos por orden. Las cartas que no caben en los de su clase ocupan los que admiten cualquiera. */
    private static List<Slot> hand(Culture culture) {
        List<Policy> left = new ArrayList<>(culture.policies());
        List<Slot> slots = new ArrayList<>();
        for (Policy.Kind kind : Policy.Kind.values()) {
            for (int i = 0; i < culture.slots(kind); i++) {
                Policy policy = left.stream().filter(card -> kind == Policy.Kind.WILD || card.kind == kind).findFirst().orElse(null);
                left.remove(policy);
                slots.add(new Slot(kind, policy));
            }
        }
        return slots;
    }

    private void renderHand(GuiGraphics g, Culture culture) {
        List<Slot> hand = hand(culture);
        for (int i = 0; i < hand.size(); i++) {
            int x = cardsX + i * (SLOT + SLOT_GAP);
            Slot slot = hand.get(i);
            g.fill(x, TOP - 2, x + SLOT, TOP - 2 + SLOT, slot.policy() == null ? 0xFF10182A : Ui.INK_LIGHT);
            Ui.frame(g, x, TOP - 2, SLOT, SLOT, color(slot.kind()));
            Ui.frame(g, x + 1, TOP - 1, SLOT - 2, SLOT - 2, color(slot.kind()));
            if (slot.policy() != null) {
                g.renderItem(icon(slot.policy()), x + 4, TOP + 2);
            }
        }
        boolean settled = culture.isSettled();
        Component state = Component.translatable(!settled ? "civicraft.government.unrest" : culture.open() ? "civicraft.government.open"
                : culture.hasRoom() ? "civicraft.government.room"
                : culture.policies().isEmpty() ? "civicraft.government.none" : "civicraft.government.closed");
        fitted(g, state, cardsX, TOP + SLOT + 4, width - SIDE - cardsX, !settled ? RED : culture.open() || culture.hasRoom() ? Ui.GOLD : Ui.MUTED);
    }

    @Nullable
    private Policy placedAt(Culture culture, double x, double y) {
        int place = (int) Math.floor((x - cardsX) / (SLOT + SLOT_GAP));
        List<Slot> hand = hand(culture);
        return y >= TOP - 2 && y < TOP - 2 + SLOT && x >= cardsX && place < hand.size() ? hand.get(place).policy() : null;
    }

    // --- Cartas ---

    /** Las de economia, a la derecha; las que valen para cualquier hueco, debajo de las de guerra, que son menos. */
    private int headingX(Policy.Kind kind) {
        return kind == Policy.Kind.ECONOMY ? cardsX + cardWidth + 6 : cardsX;
    }

    private int headingY(Policy.Kind kind) {
        return TOP + HAND + (kind == Policy.Kind.WILD ? HEADING + cards(Policy.Kind.WAR).size() * cardRow : 0);
    }

    private int cardX(Policy policy) {
        return headingX(policy.kind);
    }

    private int cardY(Policy policy) {
        return headingY(policy.kind) + HEADING + cards(policy.kind).indexOf(policy) * cardRow;
    }

    private void renderCard(GuiGraphics g, Culture culture, Policy policy, boolean lit) {
        int x = cardX(policy);
        int y = cardY(policy);
        int h = cardRow - 2;
        boolean known = culture.allows(policy);
        boolean placed = culture.policies().contains(policy);
        boolean free = known && !placed && culture.hasRoomFor(policy);
        g.fill(x, y, x + cardWidth, y + h, placed ? 0xFF1D3326 : lit && free ? 0xFF33466A : known ? Ui.INK_LIGHT : 0xFF151D2C);
        g.fill(x, y, x + 2, y + h, known ? color(policy.kind) : Ui.BRONZE_DARK);
        if (placed || free) {
            Ui.frame(g, x, y, cardWidth, h, placed ? GREEN : Ui.BRONZE);
        }
        g.renderItem(icon(policy), x + 5, y + (h - 16) / 2);
        int textX = x + 25;
        float scale = Ui.smallTextScale();
        // En ventanas bajas no caben dos lineas si el nombre va a su tamano.
        float title = Math.min(h < 9 + 9 * scale + 3 ? scale : 1, (float) (cardWidth - 28) / font.width(name(policy)));
        float top = y + (h - 9 * title - 9 * scale) / 2 + 1;
        Ui.scaled(g, name(policy), textX, top, title, placed ? GREEN : free ? Ui.PARCHMENT : known ? Ui.MUTED : LOCKED);
        Component line = known ? Guise.text("civicraft.policy." + policy.id() + ".short") : missing(ClientGame.ideaName(policy.idea));
        int room = (int) ((cardWidth - 28) / scale);
        FormattedCharSequence text = font.width(line) <= room ? line.getVisualOrderText()
                : Language.getInstance().getVisualOrder(FormattedText.composite(font.substrByWidth(line, room - font.width("…")), FormattedText.of("…")));
        small(g, text, textX, top + 9 * title, scale, known ? Ui.MUTED : LOCKED);
    }

    @Nullable
    private Policy policyAt(double x, double y) {
        for (Policy policy : Policy.values()) {
            if (x >= cardX(policy) && x < cardX(policy) + cardWidth && y >= cardY(policy) && y < cardY(policy) + cardRow - 2) {
                return policy;
            }
        }
        return null;
    }

    // --- Textos ---

    private void small(GuiGraphics g, FormattedCharSequence text, float x, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    private static void fitted(GuiGraphics g, Component text, int x, int y, int room, int color) {
        Ui.scaled(g, text, x, y, Math.min(1, (float) room / Ui.font().width(text)), color);
    }

    private static Component missing(Component idea) {
        return Component.translatable("civicraft.problem.missing_technology", idea);
    }

    private List<FormattedCharSequence> tooltip(Culture culture, Government government) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(name(government).copy().withColor(Ui.GOLD & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(effect(government), 200));
        for (Policy.Kind kind : Policy.Kind.values()) {
            if (slots(government, kind) > 0) {
                lines.add(Component.translatable("civicraft.government.slots", kindName(kind), slots(government, kind))
                        .withColor(color(kind) & 0xFFFFFF).getVisualOrderText());
            }
        }
        if (!culture.allows(government)) {
            lines.addAll(font.split(missing(ClientGame.ideaName(government.idea)).copy().withColor(RED & 0xFFFFFF), 200));
        } else if (culture.government() != government) {
            lines.addAll(font.split(Component.translatable("civicraft.government.cost").withColor(Ui.MUTED & 0xFFFFFF), 200));
        }
        return lines;
    }

    private List<FormattedCharSequence> tooltip(Culture culture, Policy policy) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(name(policy).copy().withColor(Ui.GOLD & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(effect(policy), 200));
        Component hint;
        if (!culture.allows(policy)) {
            hint = missing(ClientGame.ideaName(policy.idea));
        } else if (culture.policies().contains(policy)) {
            hint = Component.translatable(culture.open() ? "civicraft.government.remove" : "civicraft.government.remove_later");
        } else {
            hint = Component.translatable(culture.hasRoomFor(policy) ? "civicraft.government.place" : "civicraft.government.full");
        }
        lines.addAll(font.split(hint.copy().withColor(Ui.MUTED & 0xFFFFFF), 200));
        return lines;
    }

    static Component name(Government government) {
        return Component.translatable("civicraft.government." + government.id());
    }

    static Component effect(Government government) {
        return Component.translatable("civicraft.government." + government.id() + ".desc");
    }

    static Component name(Policy policy) {
        return Component.translatable("civicraft.policy." + policy.id());
    }

    static Component effect(Policy policy) {
        return Component.translatable("civicraft.policy." + policy.id() + ".desc");
    }

    static Component kindName(Policy.Kind kind) {
        return Component.translatable("civicraft.policy.kind." + kind.id());
    }

    private static int color(Policy.Kind kind) {
        return switch (kind) {
            case WAR -> 0xFFE06A55;
            case ECONOMY -> 0xFFE9B94E;
            case WILD -> Ui.VIOLET;
        };
    }

    static ItemStack icon(Government government) {
        Item item = switch (government) {
            case TRIBE -> Items.CAMPFIRE;
            case AUTOCRACY -> Items.GOLDEN_SWORD;
            case OLIGARCHY -> Items.IRON_SWORD;
            case REPUBLIC -> Items.BELL;
            case MONARCHY -> Items.GOLDEN_HELMET;
            case THEOCRACY -> Items.ENCHANTED_BOOK;
            case MERCHANT_LEAGUE -> Items.EMERALD;
        };
        return new ItemStack(item);
    }

    static ItemStack icon(Policy policy) {
        Item item = switch (policy) {
            case NIGHT_WATCH -> Items.LANTERN;
            case DISCIPLINE -> Items.SHIELD;
            case CONSCRIPTION -> Items.LEATHER_CHESTPLATE;
            case SOLDIERS_PAY -> Items.GOLD_NUGGET;
            case SUPPLY_LINES -> Items.CHEST_MINECART;
            case SAPPERS -> Items.TNT;
            case PALACE_GUARD -> Items.GOLDEN_CHESTPLATE;
            case PLUNDER -> Items.EMERALD_BLOCK;
            case PUBLIC_WORKS -> Items.IRON_SHOVEL;
            case TRADE_POSTS -> Items.BARREL;
            case HOMESTEADS -> Items.OAK_DOOR;
            case TAX_ROLLS -> Items.WRITABLE_BOOK;
            case CRAFTSMEN -> Items.SMITHING_TABLE;
            case CITY_PLANNING -> Items.BRICKS;
            case MARKET_DAYS -> Items.CAKE;
            case SCHOLARS -> Items.LECTERN;
            case LEGACY -> Items.NETHER_STAR;
            case END_FUND -> Items.ENDER_EYE;
        };
        return new ItemStack(item);
    }

    // --- Entrada ---

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button) || Tabs.click(font, Tabs.GOVERNMENT, mouseX, mouseY)) {
            return true;
        }
        ClientGame game = ClientGame.current();
        if (game == null || game.viewer() < 0) {
            return true;
        }
        Culture culture = game.culture();
        Government government = governmentAt(mouseX, mouseY);
        if (government != null && culture.allows(government) && culture.government() != government) {
            // Cuesta un turno: que no baste con un clic.
            if (chosen == government) {
                game.adopt(government);
                play(SoundEvents.BELL_BLOCK, 0.8F);
                chosen = null;
            } else {
                chosen = government;
                play(SoundEvents.BOOK_PAGE_TURN, 1);
            }
            return true;
        }
        chosen = null;
        Policy placed = placedAt(culture, mouseX, mouseY);
        Policy policy = placed != null ? placed : policyAt(mouseX, mouseY);
        if (policy != null && culture.allows(policy)) {
            boolean enact = !culture.policies().contains(policy);
            if (!enact || culture.hasRoomFor(policy)) {
                game.decree(policy, enact);
                play(SoundEvents.BOOK_PAGE_TURN, enact ? 1.2F : 0.8F);
            }
        }
        return true;
    }

    private void play(SoundEvent sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == Tabs.GOVERNMENT.key) {
            onClose();
            return true;
        }
        return Tabs.press(Tabs.GOVERNMENT, key) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
        }
        minecraft.setScreen(new BoardScreen());
    }
}
