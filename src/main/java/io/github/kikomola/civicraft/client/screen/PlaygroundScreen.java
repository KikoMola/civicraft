package io.github.kikomola.civicraft.client.screen;

import java.util.List;
import java.util.function.UnaryOperator;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.Playground;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Rehearsal;
import io.github.kikomola.civicraft.core.Rehearsal.Act;
import io.github.kikomola.civicraft.core.Rehearsal.Cast;
import io.github.kikomola.civicraft.core.Rehearsal.Role;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Los mandos del {@link Playground}: a la izquierda, quien sale; abajo, que hace y a que ritmo. */
public class PlaygroundScreen extends Screen {
    private static final int MARGIN = 6;
    private static final int TOP = 34;
    private static final int PANEL = 146;
    private static final int COLUMNS = 6;
    private static final int CELL = 20;
    private static final int STEP = 22;
    private static final int ROLE_HEIGHT = 46;
    private static final int ROW = 18;
    private static final int TAB = 18;
    private static final int BAR = ROW * 3 + 14;
    private static final int ACTS_PER_ROW = 6;
    private static final double[] RATES = {0.25, 0.5, 1, 2};
    private static final String[] RATE_NAMES = {"¼×", "½×", "1×", "2×"};
    private static final int NORMAL_RATE = 2;

    /** Lo ultimo que se eligio, para encontrarlo igual al volver. */
    private static Cast last = new Cast(World.OVERWORLD, new Role(Faction.SIROCCO, UnitType.WARDEN, false), new Role(Faction.BLIZZARD, null, true), false);

    private final Screen parent;
    @Nullable
    private Playground playground;
    /** Si se esta eligiendo a quien esta enfrente. */
    private boolean choosingRival;
    private int rate = NORMAL_RATE;
    private boolean paused;
    private long lastFrame = Util.getMillis();

    public PlaygroundScreen(Screen parent) {
        super(Component.translatable("civicraft.playground"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (playground == null) {
            playground = new Playground(last);
            playground.setLooping(true);
        }
        playground.frame((double) (MARGIN + PANEL) / width, (double) BAR / height);
        rebuildControls();
    }

    private void addHeader() {
        Component back = Component.translatable("gui.back");
        addRenderableWidget(new UiButton(width - 66, 5, 60, 18, back, UiButton.Style.NORMAL, this::onClose));
        int right = width - 72;
        for (int i = World.values().length - 1; i >= 0; i--) {
            World world = World.values()[i];
            Component name = Component.translatable("civicraft.world." + world.id());
            right -= font.width(name) + 14;
            UiButton button = addRenderableWidget(new UiButton(right, 5, font.width(name) + 10, 18, name, UiButton.Style.NORMAL, () -> travel(world)));
            button.setSelected(last.world() == world);
        }
    }

    // --- Reparto ---

    private void addPanel() {
        int x = MARGIN + 8;
        int inner = PANEL - 16;
        int half = (inner - 4) / 2;
        addRenderableWidget(new RoleCard(x, TOP + 8, half, false));
        addRenderableWidget(new RoleCard(x + half + 4, TOP + 8, half, true));
        int y = TOP + 8 + ROLE_HEIGHT + 4;
        addRenderableWidget(new UiButton(x, y, 14, 16, Component.literal("◀"), UiButton.Style.NORMAL, () -> changeFaction(-1)));
        addRenderableWidget(new UiButton(x + inner - 14, y, 14, 16, Component.literal("▶"), UiButton.Style.NORMAL, () -> changeFaction(1)));
        y += 20;
        Role role = chosen();
        List<UnitType> roster = role.isCity() ? List.of() : Rehearsal.roster(role.faction(), last.world());
        if (choosingRival) {
            UiButton unit = addRenderableWidget(new UiButton(x, y, half, 16, Component.translatable("civicraft.playground.unit"), UiButton.Style.NORMAL,
                    () -> change(r -> r.isCity() ? soldier(r.faction()) : r)));
            unit.setSelected(!role.isCity());
            UiButton city = addRenderableWidget(new UiButton(x + half + 4, y, half, 16, Component.translatable("civicraft.playground.city"), UiButton.Style.NORMAL,
                    () -> change(r -> new Role(r.faction(), null, r.isCity() && r.strong(), r.free()))));
            city.setSelected(role.isCity());
            y += TAB;
        }
        List<Project> landmarks = Rehearsal.landmarks(last.world());
        for (int i = 0; i < cells(); i++) {
            int left = x + i % COLUMNS * STEP;
            int top = y + i / COLUMNS * STEP;
            addRenderableWidget(role.free() != null ? new FreeCell(left, top, CityState.values()[i]) : role.isCity() ? new LandmarkCell(left, top, i == 0 ? null : landmarks.get(i - 1)) : new UnitCell(left, top, roster.get(i)));
        }
        y += (cells() + COLUMNS - 1) / COLUMNS * STEP;
        String kind = role.isCity() ? "walls" : "herd";
        UiButton strong = addRenderableWidget(new UiButton(x, y, half, 16, Component.translatable("civicraft.playground." + kind), UiButton.Style.NORMAL,
                () -> change(r -> new Role(r.faction(), r.unit(), !r.strong(), r.free()))));
        strong.setSelected(role.strong());
        strong.active = role.isCity() || role.unit().isGregarious();
        strong.setTooltip(Tooltip.create(Component.translatable("civicraft.playground." + kind + ".about")));
        UiButton mortal = addRenderableWidget(new UiButton(x + half + 4, y, half, 16, Component.translatable("civicraft.playground.mortal"), UiButton.Style.NORMAL,
                () -> recast(new Cast(last.world(), last.lead(), last.rival(), !last.mortal(), last.armor(), last.grown(), last.landmark()))));
        mortal.setSelected(last.mortal());
        mortal.setTooltip(Tooltip.create(Component.translatable("civicraft.playground.mortal.about")));
        y += TAB;
        UiButton armor = addRenderableWidget(new UiButton(x, y, half, 16, Component.translatable("civicraft.playground.armor." + last.armor()), UiButton.Style.NORMAL,
                () -> recast(new Cast(last.world(), last.lead(), last.rival(), last.mortal(), (last.armor() + 1) % (Unit.BEST_ARMOR + 1), last.grown(), last.landmark()))));
        armor.setSelected(last.armor() > 0);
        armor.setTooltip(Tooltip.create(Component.translatable("civicraft.playground.armor.about")));
        UiButton grown = addRenderableWidget(new UiButton(x + half + 4, y, half, 16, Component.translatable("civicraft.playground.grown"), UiButton.Style.NORMAL,
                () -> recast(new Cast(last.world(), last.lead(), last.rival(), last.mortal(), last.armor(), !last.grown(), last.landmark()))));
        grown.setSelected(last.grown() && last.rival().isCity());
        grown.active = last.rival().isCity();
        grown.setTooltip(Tooltip.create(Component.translatable("civicraft.playground.grown.about")));
    }

    private int panelHeight() {
        return 8 + ROLE_HEIGHT + 4 + 20 + (choosingRival ? TAB : 0) + (cells() + COLUMNS - 1) / COLUMNS * STEP + TAB + 16 + 8;
    }

    /** Lo que hay para elegir: unidades o, si es una ciudad, lo que puede tener al lado, que tambien puede ser nada. */
    private int cells() {
        return chosen().free() != null ? CityState.values().length : chosen().isCity() ? 1 + Rehearsal.landmarks(last.world()).size() : Rehearsal.roster(chosen().faction(), last.world()).size();
    }

    private Role chosen() {
        return choosingRival ? last.rival() : last.lead();
    }

    private void change(UnaryOperator<Role> how) {
        recast(with(last.world(), choosingRival ? last.lead() : how.apply(last.lead()), choosingRival ? how.apply(last.rival()) : last.rival()));
    }

    /** Lo mismo con otro reparto. */
    private static Cast with(World world, Role lead, Role rival) {
        return new Cast(world, lead, rival, last.mortal(), last.armor(), last.grown(), last.landmark());
    }

    private void recast(Cast cast) {
        last = cast;
        playground.cast(cast);
        rebuildControls();
    }

    private void rebuildControls() {
        clearWidgets();
        addPanel();
        addBar();
        addHeader();
    }

    private void changeFaction(int delta) {
        change(role -> {
            // Las ciudades-estado van detras de todas las facciones, y solo valen como ciudad.
            int choices = Faction.ARMED.size() + (role.isCity() ? 1 : 0);
            Faction faction = Faction.values()[Math.floorMod(role.faction().ordinal() + delta, choices)];
            return new Role(faction, role.isCity() ? null : counterpart(role, faction, last.world()), role.strong());
        });
    }

    /** La primera unidad de una faccion, o de la de enfrente si es de una ciudad-estado. */
    private static Role soldier(Faction faction) {
        Faction home = faction == Faction.NEUTRAL ? last.lead().faction() : faction;
        return new Role(home, Rehearsal.roster(home, last.world()).getFirst(), false);
    }

    private void travel(World world) {
        Role lead = last.lead();
        Role rival = last.rival();
        recast(with(world, new Role(lead.faction(), counterpart(lead, lead.faction(), world), lead.strong()),
                rival.isCity() ? rival : new Role(rival.faction(), counterpart(rival, rival.faction(), world), rival.strong())));
    }

    /** La unidad que hace en otra faccion o en otro mundo lo mismo que la de un papel. */
    private static UnitType counterpart(Role role, Faction faction, World world) {
        List<UnitType> roster = Rehearsal.roster(faction, world);
        Faction old = role.faction();
        UnitType unit = role.unit();
        UnitType same = unit == old.scout ? faction.scout : unit == old.vanguard ? faction.vanguard : unit == old.heavy ? faction.heavy
                : unit.isMount() ? roster.getLast() : unit;
        return roster.contains(same) ? same : roster.getFirst();
    }

    // --- Actos y ritmo ---

    private void addBar() {
        int x = MARGIN + PANEL + MARGIN + 6;
        int inner = width - MARGIN - 6 - x;
        int y = height - MARGIN - BAR + 6;
        int each = (inner - 4 * (ACTS_PER_ROW - 1)) / ACTS_PER_ROW;
        for (Act act : Act.values()) {
            int i = act.ordinal();
            addRenderableWidget(new ActButton(x + i % ACTS_PER_ROW * (each + 4), y + i / ACTS_PER_ROW * ROW, each, act));
        }
        y += 2 * ROW + 2;
        int small = 26;
        int wide = (inner - 4 * (small + 3) - 3) / 2;
        UiButton pause = addRenderableWidget(new UiButton(x, y, wide, 16, Component.translatable("civicraft.playground." + (paused ? "resume" : "pause")),
                UiButton.Style.PRIMARY, this::togglePause));
        pause.setTooltip(Tooltip.create(Component.translatable("civicraft.playground.pause.about")));
        for (int i = 0; i < RATES.length; i++) {
            int index = i;
            UiButton button = addRenderableWidget(new UiButton(x + wide + 3 + i * (small + 3), y, small, 16, Component.literal(RATE_NAMES[i]),
                    UiButton.Style.NORMAL, () -> setRate(index)));
            button.setSelected(rate == i);
        }
        UiButton loop = addRenderableWidget(new UiButton(x + inner - wide, y, wide, 16, Component.translatable("civicraft.playground.loop"),
                UiButton.Style.NORMAL, this::toggleLoop));
        loop.setSelected(playground.isLooping());
        loop.setTooltip(Tooltip.create(Component.translatable("civicraft.playground.loop.about")));
    }

    private void setRate(int index) {
        rate = index;
        applyRate();
    }

    private void togglePause() {
        paused = !paused;
        applyRate();
    }

    private void applyRate() {
        playground.setRate(paused ? 0 : RATES[rate]);
        rebuildControls();
    }

    private void toggleLoop() {
        playground.setLooping(!playground.isLooping());
        rebuildControls();
    }

    /** Lo que ya se esta viendo se para; lo demas empieza. */
    private void perform(Act act) {
        if (playground.act() == act) {
            playground.stop();
        } else {
            playground.play(act);
        }
    }

    // --- Entrada ---

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            togglePause();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            toggleLoop();
            return true;
        }
        // Las dos que van detras del 0 valen para los que hacen once y doce.
        int number = switch (key) {
            case GLFW.GLFW_KEY_0 -> 9;
            case GLFW.GLFW_KEY_MINUS -> 10;
            case GLFW.GLFW_KEY_EQUAL -> 11;
            default -> key - GLFW.GLFW_KEY_1;
        };
        if (number >= 0 && number < Act.values().length) {
            perform(Act.values()[number]);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    /** Si el raton esta sobre el escenario y no sobre los mandos. */
    private boolean onStage(double mouseX, double mouseY) {
        return mouseX > MARGIN + PANEL && mouseY > 28 && mouseY < height - MARGIN - BAR;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (onStage(mouseX, mouseY)) {
            playground.pan(dragX, dragY, height);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (onStage(mouseX, mouseY)) {
            playground.zoom(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        if (playground != null) {
            playground.close();
            playground = null;
        }
    }

    // --- Dibujo ---

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
        lastFrame = now;
        g.fill(0, 0, width, height, switch (last.world()) {
            case OVERWORLD -> 0xFF0F1729;
            case NETHER -> 0xFF260A08;
            case END -> 0xFF09050F;
        });
        g.flush();
        playground.draw(seconds);
        BoardScreen.renderHealth(g, playground.game(), width, height);
        g.fill(0, 0, width, 27, 0xE00C1322);
        g.fill(0, 27, width, 28, Ui.BRONZE);
        Ui.scaled(g, title, 12, 7, 1.6F, Ui.PARCHMENT);
        Ui.panel(g, MARGIN, TOP, PANEL, panelHeight());
        Ui.panel(g, MARGIN + PANEL + MARGIN, height - MARGIN - BAR, width - PANEL - 3 * MARGIN, BAR);
        Component faction = Component.translatable("civicraft.faction." + chosen().faction().id() + ".short");
        g.drawCenteredString(font, Ui.fit(faction, PANEL - 50), MARGIN + PANEL / 2, TOP + 8 + ROLE_HEIGHT + 8, 0xFF000000 | chosen().faction().accentColor);
    }

    private static float time() {
        return Util.getMillis() % 3_600_000L / 1000F;
    }

    private static Component cityState(CityState city) {
        return Component.translatable("civicraft.city_state." + city.id()).append("\n").append(ClientGame.trade(city));
    }

    private static Component name(Role role) {
        return role.free() != null ? cityState(role.free()) : role.isCity() ? Component.translatable("civicraft.playground.city") : Guise.unit(role.unit(), role.faction());
    }

    /** Uno de los dos papeles, con quien lo hace. */
    private final class RoleCard extends UiButton {
        private final boolean rival;

        RoleCard(int x, int y, int width, boolean rival) {
            super(x, y, width, ROLE_HEIGHT, Component.translatable("civicraft.playground." + (rival ? "rival" : "lead")), Style.NORMAL, () -> {
                choosingRival = rival;
                rebuildControls();
            });
            this.rival = rival;
            setTooltip(Tooltip.create(name(rival ? last.rival() : last.lead())));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean chosen = choosingRival == rival;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, chosen ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, chosen ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            float scale = Ui.smallTextScale();
            Ui.scaled(g, getMessage(), x + (width - font.width(getMessage()) * scale) / 2, y + 3, scale, chosen ? Ui.GOLD : Ui.MUTED);
            Role role = rival ? last.rival() : last.lead();
            g.enableScissor(x + 1, y + 10, x + width - 1, y + height - 1);
            if (role.isCity()) {
                g.pose().pushPose();
                g.pose().translate(x + width / 2F - 12, y + 16, 0);
                g.pose().scale(1.5F, 1.5F, 1.5F);
                g.renderItem(role.free() != null ? CityPanel.emblem(role.free().trade) : icon(role.strong()), 0, 0);
                g.pose().popPose();
            } else {
                Unit unit = Rehearsal.portrait(role, rival ? 1 : 0);
                Diorama.portrait(g, unit, role.faction(), x + width / 2F - 15, y + 10, 1, time());
            }
            g.disableScissor();
        }
    }

    private static ItemStack icon(boolean walls) {
        return new ItemStack(walls ? Items.STONE_BRICK_WALL : Items.BELL);
    }

    /** Una de las unidades que se pueden elegir. */
    private final class UnitCell extends UiButton {
        private final UnitType type;

        UnitCell(int x, int y, UnitType type) {
            super(x, y, CELL, CELL, name(new Role(chosen().faction(), type, false)), Style.NORMAL,
                    () -> change(role -> new Role(role.faction(), type, role.strong())));
            this.type = type;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Role role = chosen();
            boolean selected = role.unit() == type;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, selected ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, selected ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            g.enableScissor(x + 1, y + 1, x + width - 1, y + height - 1);
            Unit unit = Rehearsal.portrait(new Role(role.faction(), type, false), choosingRival ? 1 : 0);
            Diorama.portrait(g, unit, role.faction(), x + 1.5F, y, 0.56F, time());
            g.disableScissor();
        }
    }

    /** Lo que la ciudad puede tener al lado o, sin nada, la ciudad sola. */
    private final class LandmarkCell extends UiButton {
        @Nullable
        private final Project landmark;

        LandmarkCell(int x, int y, @Nullable Project landmark) {
            super(x, y, CELL, CELL, landmark == null ? Component.translatable("civicraft.playground.alone") : Guise.text(last.world(), "civicraft.project." + landmark.id()),
                    Style.NORMAL, () -> recast(new Cast(last.world(), last.lead(), last.rival(), last.mortal(), last.armor(), last.grown(), landmark)));
            this.landmark = landmark;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean selected = last.landmark() == landmark;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, selected ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, selected ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            g.renderItem(landmark == null ? PlaygroundScreen.icon(false) : new ItemStack(CityPanel.icon(landmark, last.rival().faction())), x + 2, y + 2);
        }
    }

    /** Una de las ciudades-estado, con el emblema de su oficio. */
    private final class FreeCell extends UiButton {
        private final CityState city;

        FreeCell(int x, int y, CityState city) {
            super(x, y, CELL, CELL, cityState(city), Style.NORMAL, () -> change(role -> new Role(role.faction(), null, role.strong(), city)));
            this.city = city;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean selected = last.rival().free() == city;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, selected ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, selected ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            g.renderItem(CityPanel.emblem(city.trade), x + 2, y + 2);
        }
    }

    /** Un acto, con el numero de su tecla. Apagado si con este reparto no se puede. */
    private final class ActButton extends UiButton {
        private final Act act;

        ActButton(int x, int y, int width, Act act) {
            super(x, y, width, 16, Component.translatable("civicraft.playground.act." + act.id()), Style.NORMAL, () -> perform(act));
            this.act = act;
            active = playground.acts().contains(act);
            Component about = Component.translatable("civicraft.playground.act." + act.id() + ".about");
            setTooltip(Tooltip.create(active ? about : Component.empty().append(about).append("\n")
                    .append(Component.translatable("civicraft.playground.act." + act.id() + ".needs").withColor(Ui.GOLD))));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            setSelected(playground.act() == act);
            super.renderWidget(g, mouseX, mouseY, partialTick);
        }
    }
}
