package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.ClientSettings;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.Affair;
import io.github.kikomola.civicraft.core.BoardMap;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Court;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Industry;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.ProjectProblem;
import io.github.kikomola.civicraft.core.Research;
import io.github.kikomola.civicraft.core.Nation;
import io.github.kikomola.civicraft.core.Culture;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Ciudad abierta: a la izquierda lo que puede producir y a la derecha como va y su cola. */
final class CityPanel {
    static final int WIDTH = 150;
    private static final int HEIGHT = 194;
    private static final int RIVAL_HEIGHT = 55;
    private static final int LIST_Y = 30;
    private static final int LIST_HEADER = 20;
    private static final int LIST_ROW = 20;
    private static final int THEME_ROW = 15;
    /** Ancho de cada icono de lo ya hecho, y los que caben en una linea. */
    private static final int BUILT = 19;
    private static final int BUILT_ROW = (WIDTH - 16) / BUILT;
    private static final int LAND_Y = 87;
    private static final int QUEUE_Y = 118;
    private static final int QUEUE_ROW = 14;
    private static final int GREEN = 0xFF9BD05A;
    private static final int COPPER = 0xFFE39A5B;
    private static final int RED = 0xFFE08A7A;
    private static final ItemStack FOOD = new ItemStack(Items.BREAD);
    private static final ItemStack TOOLS = new ItemStack(Items.IRON_PICKAXE);
    private static final ItemStack BOOK = new ItemStack(Items.BOOK);
    private static final ItemStack EMERALD = new ItemStack(Items.EMERALD);

    private final int margin;
    private final int right;
    private final int bottom;
    /** Alto de lo que se ve a la vez de la lista, y cuanto se ha bajado por ella. */
    private final int view;
    private int scroll;
    /** Apartados que ensenan tambien lo que aun no se sabe hacer. */
    private final Set<Project.Theme> unlocked = EnumSet.noneOf(Project.Theme.class);

    /**
     * Una linea de la lista: un proyecto, la cabecera de un apartado, unos cuantos de los que ya estan hechos o el resumen de lo que
     * falta por investigar.
     *
     * @param locked cuantos faltan por investigar, si es el resumen
     * @param built  los que ya estan hechos, si es una linea de esas
     */
    private record Row(Project.Theme theme, @Nullable Project project, int locked, List<Project> built) {
        Row(Project.Theme theme, @Nullable Project project, int locked) {
            this(theme, project, locked, List.of());
        }

        int height() {
            return project != null || !built.isEmpty() ? LIST_ROW : THEME_ROW;
        }
    }

    /** Ancho del boton que devuelve la libertad a una ciudad-estado, y la ciudad en la que falta confirmarlo. */
    private static final int FREEING = 54;
    private int freeing = -1;

    CityPanel(int margin, int screenWidth, int screenHeight) {
        this.margin = margin;
        this.right = screenWidth - margin - WIDTH;
        this.bottom = screenHeight - margin - 26; // encima del boton de pasar turno
        this.view = Math.clamp(screenHeight - margin - LIST_Y - LIST_HEADER - 4, LIST_ROW, 440);
    }

    /** La ciudad abierta. Mientras atacan los rivales se aparta, para que se vea lo que pasa. */
    @Nullable
    private static City open(ClientGame game) {
        return game.isRaided() ? null : game.selectedCity();
    }

    /** La ciudad abierta, si es de este jugador y por tanto se puede gobernar. */
    @Nullable
    static City own(ClientGame game) {
        City city = open(game);
        return city != null && city.owner() == game.viewer() ? city : null;
    }

    private int listHeight() {
        return LIST_HEADER + view + 4;
    }

    private int top(ClientGame game) {
        return bottom - (own(game) == null ? RIVAL_HEIGHT : HEIGHT);
    }

    /** Si la ciudad abierta fue una ciudad-estado y se le puede devolver la libertad. */
    private static boolean canFree(ClientGame game) {
        City city = own(game);
        return city != null && CityState.is(city.founder()) && game.state().problem(Affair.FREE, game.viewer(), city.founder(), -1, game.board().map()) == null;
    }

    private boolean isOnFreeing(ClientGame game, double x, double y) {
        int top = top(game) + 18;
        return x >= right + WIDTH - 8 - FREEING && x < right + WIDTH - 8 && y >= top && y < top + 13;
    }

    private void renderFreeing(GuiGraphics g, Font font, ClientGame game, City city, int mouseX, int mouseY) {
        int x = right + WIDTH - 8 - FREEING;
        int y = top(game) + 18;
        boolean lit = isOnFreeing(game, mouseX, mouseY);
        boolean sure = freeing == city.tile();
        g.fill(x, y, x + FREEING, y + 13, lit ? 0xFF33466A : Ui.INK_LIGHT);
        Ui.frame(g, x, y, FREEING, 13, lit || sure ? Ui.GOLD : Ui.BRONZE);
        Component text = Component.translatable(sure ? "civicraft.free.sure" : "civicraft.free.button");
        g.drawString(font, text, x + (FREEING - font.width(text)) / 2, y + 3, sure ? Ui.GOLD : Ui.PARCHMENT, true);
        if (lit) {
            g.renderTooltip(font, font.split(Component.translatable("civicraft.free.desc", game.playerName(city.founder()), Court.GRATITUDE), 190), mouseX, mouseY);
        }
    }

    boolean contains(ClientGame game, double x, double y) {
        if (open(game) == null) {
            return false;
        }
        return x >= right && y >= top(game)
                || own(game) != null && x < margin + WIDTH && y >= LIST_Y && y < LIST_Y + listHeight();
    }

    void render(GuiGraphics g, Font font, ClientGame game, int mouseX, int mouseY) {
        City city = open(game);
        if (city == null) {
            return;
        }
        int y = top(game);
        boolean own = own(game) != null;
        Ui.panel(g, right, y, WIDTH, own ? HEIGHT : RIVAL_HEIGHT);
        g.fill(right + 8, y + 8, right + 16, y + 16, 0xFF000000 | GameSetup.playerColor(city.owner()));
        boolean capital = game.race().isCapital(city.tile());
        if (capital) {
            Ui.crown(g, right + 20, y + 8, Ui.GOLD);
        }
        g.drawString(font, game.cityName(city), right + 20 + (capital ? Ui.CROWN_WIDTH + 4 : 0), y + 8, Ui.GOLD, true);
        Component defense = Component.translatable("civicraft.city.defense",
                city.strength(game.state().unitAt(city.tile()), game.nation(city)));
        g.drawString(font, defense, right + WIDTH - 8 - font.width(defense), y + 8, Ui.MUTED, true);
        Component land = Component.translatable("civicraft.city.territory", city.territory().size());
        Component who = own ? Component.translatable("civicraft.city.population", city.population()) : game.ruler(city);
        Ui.scaled(g, who, right + 8, y + 21, Math.min(1, (WIDTH - 16F) / font.width(who)), Ui.PARCHMENT);
        if (!CityState.is(city.owner())) { // de que vive ocupa toda la linea
            g.drawString(font, land, right + WIDTH - (own ? 23 : 8) - font.width(land), own ? y + 90 : y + 21, Ui.PARCHMENT, true);
        }
        renderFaith(g, font, city, own ? y + 74 : y + 35, own, mouseX, mouseY);
        if (own) {
            renderStats(g, font, game, city, y, mouseX, mouseY);
            renderLand(g, font, game, city, y + LAND_Y, mouseX, mouseY);
            renderQueue(g, font, game, city, y + QUEUE_Y, mouseX, mouseY);
            renderProjects(g, font, game, city, mouseX, mouseY);
        }
        freeing = freeing == city.tile() ? freeing : -1;
        if (canFree(game)) {
            renderFreeing(g, font, game, city, mouseX, mouseY);
        }
    }

    /** La fe mas extendida y cuantos la siguen. En una ciudad propia va a la derecha de la ciencia; en las demas, en su linea. */
    private void renderFaith(GuiGraphics g, Font font, City city, int y, boolean own, int mouseX, int mouseY) {
        List<Integer> followers = city.faith().followers();
        int first = -1;
        for (int player = 0; player < followers.size(); player++) {
            if (followers.get(player) > 0 && (first < 0 || followers.get(player) > followers.get(first))) {
                first = player;
            }
        }
        if (first < 0) {
            if (!own) {
                g.drawString(font, Component.translatable("civicraft.city.faithless"), right + 8, y, Ui.MUTED, true);
            }
            return;
        }
        String share = followers.get(first) + "/" + city.population();
        int color = city.religion() == first ? Ui.GOLD : Ui.MUTED;
        int end = right + WIDTH - 8;
        g.drawString(font, share, end - font.width(share), y, color, true);
        if (own) {
            FaithIcons.small(g, first, end - font.width(share) - FaithIcons.SMALL - 3, y - 1);
        } else {
            FaithIcons.small(g, first, right + 8, y - 1);
            g.drawString(font, ClientGame.religionName(first), right + 22, y, color, true);
        }
        if (mouseX >= (own ? end - 44 : right + 6) && mouseX < end + 4 && mouseY >= y - 3 && mouseY < y + 11) {
            List<Component> lines = new ArrayList<>();
            for (int player = 0; player < followers.size(); player++) {
                if (followers.get(player) > 0) {
                    lines.add(Component.translatable("civicraft.city.faith", ClientGame.religionName(player), followers.get(player)));
                }
            }
            int rest = city.population() - followers.stream().mapToInt(Integer::intValue).sum();
            if (rest > 0) {
                lines.add(Component.translatable("civicraft.city.faith", Component.translatable("civicraft.city.faithless"), rest));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    private void renderStats(GuiGraphics g, Font font, ClientGame game, City city, int y, int mouseX, int mouseY) {
        BoardMap map = game.board().map();
        Faction faction = game.faction(city.owner());
        Nation nation = game.nation(city);
        int surplus = game.state().surplus(city, map, faction);
        int turns = city.turnsToGrow(surplus, game.faction(city.owner()));
        int inner = WIDTH - 16;
        g.renderItem(FOOD, right + 6, y + 31);
        g.drawString(font, turns < 0 ? Component.translatable("civicraft.city.stagnant")
                : Component.translatable("civicraft.city.food", surplus, turns), right + 25, y + 35,
                turns < 0 ? Ui.MUTED : GREEN, true);
        g.fill(right + 8, y + 48, right + 8 + inner, y + 51, Ui.INK_LIGHT);
        g.fill(right + 8, y + 48, right + 8 + inner * city.food() / city.foodToGrow(game.faction(city.owner())), y + 51, GREEN);
        g.renderItem(TOOLS, right + 6, y + 54);
        int production = city.production(map, nation);
        g.drawString(font, city.fatigue() == 0 ? Component.translatable("civicraft.city.production", production)
                : Component.translatable("civicraft.city.fatigued", production, city.fatigue()),
                right + 25, y + 58, city.fatigue() == 0 ? COPPER : RED, true);
        income(g, font, BOOK, city.science(map, nation), Ui.TEAL, "civicraft.city.science", right + 6, y + 70, mouseX, mouseY);
        income(g, font, IdeaScreen.CULTURE, city.culture(map, nation), Ui.VIOLET, "civicraft.city.culture", right + 54, y + 70, mouseX, mouseY);
        income(g, font, EMERALD, city.emeralds(map, nation), Ui.EMERALD, "civicraft.city.emeralds", right + 6, y + 86, mouseX, mouseY);
        Ui.heading(g, Component.translatable("civicraft.city.queue"), right + 8, y + 106, inner);
    }

    /** Lo que da cada turno de algo, que se explica al pasar por encima. */
    private static void income(GuiGraphics g, Font font, ItemStack icon, int amount, int color, String text, int x, int y, int mouseX, int mouseY) {
        g.renderItem(icon, x, y);
        g.drawString(font, "+" + amount, x + 19, y + 4, color, true);
        if (mouseX >= x - 1 && mouseX < x + 44 && mouseY >= y && mouseY < y + 16) {
            g.renderTooltip(font, font.split(Component.translatable(text), 190), mouseX, mouseY);
        }
    }

    /** El boton de comprar casillas, junto a las que tiene. */
    private void renderLand(GuiGraphics g, Font font, ClientGame game, City city, int y, int mouseX, int mouseY) {
        int x = right + WIDTH - 19;
        boolean lit = mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 12;
        g.fill(x, y, x + 12, y + 12, lit || game.isBrowsingLand() ? 0xFF1F5A3A : Ui.INK_LIGHT);
        if (game.isBrowsingLand()) {
            Ui.frame(g, x, y, 12, 12, Ui.EMERALD);
        }
        small(g, EMERALD, x + 1, y + 1);
        if (lit) {
            boolean room = !game.state().frontier(city, game.board().map()).isEmpty();
            Component text = room ? Component.translatable("civicraft.city.land", city.turnsToExpand())
                    : Component.translatable("civicraft.city.land.full");
            g.renderTooltip(font, font.split(text, 190), mouseX, mouseY);
        }
    }

    /** Un icono de 10 de lado. */
    static void small(GuiGraphics g, ItemStack item, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.625F, 0.625F, 1);
        g.renderItem(item, 0, 0);
        g.pose().popPose();
    }

    private void renderQueue(GuiGraphics g, Font font, ClientGame game, City city, int y, int mouseX, int mouseY) {
        List<Industry.Job> queue = city.industry().queue();
        if (queue.isEmpty()) {
            Ui.paragraph(g, Component.translatable("civicraft.city.idle"), right + 8, y + 3, WIDTH - 16, RED);
            return;
        }
        Culture culture = game.state().culture(city.owner());
        for (int i = 0; i < queue.size(); i++) {
            Industry.Job job = queue.get(i);
            int rowY = y + i * QUEUE_ROW;
            int x = right + 8;
            if (i == 0) {
                g.fill(x, rowY, x + (WIDTH - 44) * Math.min(job.progress(), city.industry().cost(job.project(), culture)) / city.industry().cost(job.project(), culture), rowY + QUEUE_ROW - 2, 0x60E39A5B);
            }
            int left = city.industry().remaining(job, culture);
            Component turns = left == 0 ? Component.translatable("civicraft.city.waiting")
                    : turns(game, city, left);
            int end = right + WIDTH - 36 - font.width(turns);
            Component name = name(game, city, job.project());
            float scale = Math.min(1, (float) (end - 4 - x - 2) / font.width(name));
            Ui.scaled(g, name, x + 2, rowY + 2 + 4 * (1 - scale), scale, i == 0 ? Ui.PARCHMENT : Ui.MUTED);
            g.drawString(font, turns, end, rowY + 2, i == 0 ? COPPER : Ui.MUTED, true);
            if (i > 0) {
                queueButton(g, font, "▲", right + WIDTH - 32, rowY, mouseX, mouseY);
            }
            queueButton(g, font, "✕", right + WIDTH - 19, rowY, mouseX, mouseY);
            int price = i == 0 ? game.state().price(city, game.faction(city.owner())) : -1;
            if (price >= 0) {
                boolean rich = price <= game.state().emeraldsOf(city.owner());
                int bx = right + WIDTH - 32;
                boolean lit = mouseX >= bx && mouseX < bx + 12 && mouseY >= rowY && mouseY < rowY + 12;
                g.fill(bx, rowY, bx + 12, rowY + 12, lit && rich ? 0xFF1F5A3A : Ui.INK_LIGHT);
                if (rich) {
                    Ui.frame(g, bx, rowY, 12, 12, Ui.EMERALD);
                }
                small(g, EMERALD, bx + 1, rowY + 1);
                if (!rich) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200); // los objetos se pintan por delante
                    g.fill(bx, rowY, bx + 12, rowY + 12, 0xB022304A);
                    g.pose().popPose();
                }
                if (lit) {
                    g.renderTooltip(font, Component.translatable(rich ? "civicraft.city.buy" : "civicraft.city.buy_later", price,
                            game.state().emeraldsOf(city.owner())), mouseX, mouseY);
                }
            }
        }
    }

    private static void queueButton(GuiGraphics g, Font font, String symbol, int x, int y, int mouseX, int mouseY) {
        boolean lit = mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 12;
        g.fill(x, y, x + 12, y + 12, lit ? 0xFF33466A : Ui.INK_LIGHT);
        g.drawString(font, symbol, x + (13 - font.width(symbol)) / 2, y + 2, lit ? Ui.GOLD : Ui.PARCHMENT, false);
    }

    private void renderProjects(GuiGraphics g, Font font, ClientGame game, City city, int mouseX, int mouseY) {
        Ui.panel(g, margin, LIST_Y, WIDTH, listHeight());
        Ui.heading(g, Component.translatable("civicraft.city.produce"), margin + 8, LIST_Y + 7, WIDTH - 16);
        List<Row> rows = rows(game, city);
        int total = rows.stream().mapToInt(Row::height).sum();
        scroll = Math.clamp(scroll, 0, Math.max(0, total - view));
        int top = LIST_Y + LIST_HEADER;
        if (total > view) {
            int thumb = view * view / total;
            int at = top + (view - thumb) * scroll / (total - view);
            g.fill(margin + WIDTH - 4, top, margin + WIDTH - 2, top + view, Ui.INK_LIGHT);
            g.fill(margin + WIDTH - 4, at, margin + WIDTH - 2, at + thumb, Ui.BRONZE);
        }
        Row pointed = rowAt(game, city, mouseX, mouseY);
        g.enableScissor(margin, top, margin + WIDTH, top + view);
        int y = top - scroll;
        for (Row row : rows) {
            if (y + row.height() > top && y < top + view) {
                boolean lit = row.equals(pointed);
                if (row.project != null) {
                    renderProject(g, font, game, city, row.project, y, lit);
                } else if (!row.built.isEmpty()) {
                    for (int i = 0; i < row.built.size(); i++) {
                        int x = margin + 6 + i * BUILT;
                        g.fill(x, y, x + BUILT - 1, y + LIST_ROW - 2, lit && row.built.get(i) == builtAt(row, mouseX) ? 0xFF33466A : 0x5022304A);
                        g.renderItem(new ItemStack(icon(row.built.get(i), game.faction(city.owner()))), x + 1, y + 1);
                        g.fill(x, y + LIST_ROW - 3, x + BUILT - 1, y + LIST_ROW - 2, GREEN);
                    }
                } else if (row.locked == 0) {
                    renderTheme(g, font, game, city, row.theme, y, lit);
                } else {
                    boolean shown = unlocked.contains(row.theme);
                    Component text = Component.translatable(shown ? "civicraft.city.locked.hide" : "civicraft.city.locked", row.locked);
                    g.drawString(font, text, margin + 27, y + 2, lit ? Ui.GOLD : Ui.MUTED, true);
                }
            }
            y += row.height();
        }
        g.disableScissor();
        Project told = pointed == null ? null : pointed.project != null ? pointed.project : builtAt(pointed, mouseX);
        if (told != null) {
            g.renderTooltip(font, tooltip(font, game, city, told), mouseX, mouseY);
        }
    }

    /** El de los ya hechos que hay bajo el raton, o {@code null}. */
    @Nullable
    private Project builtAt(Row row, double x) {
        int index = (int) Math.floor((x - margin - 6) / BUILT);
        return index < 0 || index >= row.built.size() ? null : row.built.get(index);
    }

    /** Cabecera de un apartado, con cuantas cosas de dentro se pueden encargar ya. */
    private void renderTheme(GuiGraphics g, Font font, ClientGame game, City city, Project.Theme theme, int y, boolean lit) {
        int x = margin + 5;
        int w = WIDTH - 10;
        boolean folded = ClientSettings.isFolded(theme);
        g.fill(x, y, x + w, y + THEME_ROW - 2, lit ? 0xFF33466A : Ui.INK_LIGHT);
        g.fill(x, y, x + 2, y + THEME_ROW - 2, Ui.BRONZE);
        for (int i = 0; i < 4; i++) { // flecha: a la derecha plegado, abajo abierto
            if (folded) {
                g.fill(x + 7 + i, y + 3 + i, x + 8 + i, y + 10 - i, Ui.GOLD);
            } else {
                g.fill(x + 5 + i, y + 5 + i, x + 12 - i, y + 6 + i, Ui.GOLD);
            }
        }
        g.drawString(font, Component.translatable("civicraft.theme." + theme.id()), x + 16, y + 3, Ui.GOLD, true);
        String ready = String.valueOf(projects(game, theme).filter(project -> isListed(project, city))
                .filter(project -> game.problem(city, project) == null).count());
        g.drawString(font, ready, x + w - 5 - font.width(ready), y + 3, ready.equals("0") ? Ui.MUTED : COPPER, true);
    }

    private void renderProject(GuiGraphics g, Font font, ClientGame game, City city, Project project, int y, boolean lit) {
        ProjectProblem problem = game.problem(city, project);
        g.fill(margin + 5, y, margin + WIDTH - 5, y + LIST_ROW - 1, lit && problem == null ? 0xFF33466A : 0x5022304A);
        if (game.placing() == project) {
            Ui.frame(g, margin + 5, y, WIDTH - 10, LIST_ROW - 1, Ui.GOLD);
        }
        g.renderItem(new ItemStack(icon(project, game.faction(city.owner()))), margin + 7, y + 1);
        Component name = name(game, city, project);
        if (problem == null) {
            int left = Math.max(0, city.industry().cost(project, game.state().culture(city.owner())) - city.industry().shelved().getOrDefault(project, 0));
            Component turns = turns(game, city, left);
            int from = margin + WIDTH - 9 - font.width(turns);
            boolean fits = margin + 27 + font.width(name) + 4 <= from;
            Ui.scaled(g, name, margin + 27, y + (fits ? 6 : 7), fits ? 1 : Ui.smallTextScale(), Ui.PARCHMENT);
            g.drawString(font, turns, from, y + 6, COPPER, true);
        } else {
            g.drawString(font, name, margin + 27, y + 1, 0xFF77746A, true);
            Component reason = reason(game, city, project, problem);
            boolean fits = font.width(reason) <= WIDTH - 27 - 6;
            Ui.scaled(g, reason, margin + 27, y + (fits ? 10 : 11), fits ? 1 : Ui.smallTextScale(), 0xFF9A6A60);
        }
    }

    private static Stream<Project> projects(ClientGame game, Project.Theme theme) {
        return Arrays.stream(Project.values()).filter(project -> project.theme() == theme)
                .filter(project -> !project.isNaval() || game.board().map().world().hasSeas());
    }

    /** Lo que ya esta hecho no se ofrece, y de lo que tiene niveles, solo el que toca. */
    private static boolean isListed(Project project, City city) {
        return !city.industry().has(project) && (project.previous() == null || city.industry().has(project.previous()));
    }

    /** Lo que ya hay de un apartado; de lo que tiene niveles, solo el mejor. */
    private static List<Project> built(ClientGame game, Project.Theme theme, City city) {
        return projects(game, theme).filter(project -> city.industry().has(project))
                .filter(project -> project.next() == null || project.next().theme() != theme || !city.industry().has(project.next())).toList();
    }

    /** La lista por apartados. Lo que aun no se sabe hacer se resume en una linea que se puede abrir. */
    private List<Row> rows(ClientGame game, City city) {
        Research research = game.state().research(city.owner());
        Culture culture = game.state().culture(city.owner());
        List<Row> rows = new ArrayList<>();
        for (Project.Theme theme : Project.Theme.values()) {
            Map<Boolean, List<Project>> known = projects(game, theme).filter(project -> isListed(project, city))
                    .collect(Collectors.partitioningBy(project -> research.allows(project) && culture.allows(project)));
            List<Project> built = built(game, theme, city);
            if (known.get(true).isEmpty() && known.get(false).isEmpty() && built.isEmpty()) {
                continue;
            }
            rows.add(new Row(theme, null, 0));
            if (ClientSettings.isFolded(theme)) {
                continue;
            }
            for (int i = 0; i < built.size(); i += BUILT_ROW) {
                rows.add(new Row(theme, null, 0, built.subList(i, Math.min(built.size(), i + BUILT_ROW))));
            }
            known.get(true).forEach(project -> rows.add(new Row(theme, project, 0)));
            int locked = known.get(false).size();
            if (locked > 0) {
                rows.add(new Row(theme, null, locked));
                if (unlocked.contains(theme)) {
                    known.get(false).forEach(project -> rows.add(new Row(theme, project, 0)));
                }
            }
        }
        return rows;
    }

    private static List<FormattedCharSequence> tooltip(Font font, ClientGame game, City city, Project project) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        Component title = project.isPeculiar() ? unitFigures(project.unit(game.faction(city.owner()))) : name(game, city, project);
        lines.add(title.copy().withColor(Ui.GOLD & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(ClientGame.projectDescription(project, game.faction(city.owner())), 170));
        if (project.next() != null || project.previous() != null) {
            lines.addAll(font.split(level(project).withColor(Ui.TEAL & 0xFFFFFF), 170));
        }
        lines.add((city.industry().has(project) ? Component.translatable("civicraft.city.built").withColor(GREEN & 0xFFFFFF)
                : Component.translatable("civicraft.city.cost", city.industry().cost(project, game.state().culture(city.owner()))).withColor(COPPER & 0xFFFFFF)).getVisualOrderText());
        if (project.resource != Resource.NONE) {
            lines.add(Component.translatable("civicraft.city.resource", ClientGame.resourceName(project.resource),
                    game.state().sources(city.owner(), project.resource, game.board().map())).withColor(Ui.TEAL & 0xFFFFFF).getVisualOrderText());
        }
        if (project.district() != null) {
            lines.add(Component.translatable("civicraft.city.district", name(game, city, project.district())).withColor(Ui.TEAL & 0xFFFFFF).getVisualOrderText());
        }
        if (project.isDistrict() && !city.industry().has(project)) {
            lines.addAll(font.split(Component.translatable("civicraft.city.districts", city.districts(), city.population() / City.CITIZENS_PER_DISTRICT)
                    .withColor(Ui.TEAL & 0xFFFFFF), 170));
        }
        if (project.isWonder()) {
            lines.addAll(font.split(Component.translatable("civicraft.wonder").withColor(Ui.TEAL & 0xFFFFFF), 170));
        }
        if (game.problem(city, project) == null) {
            lines.addAll(font.split(Component.translatable("civicraft.city.shift").withColor(Ui.MUTED & 0xFFFFFF), 170));
        }
        return lines;
    }

    /** Que nivel es de los suyos y en que se convierte. */
    static MutableComponent level(Project project) {
        Project last = project;
        while (last.next() != null) {
            last = last.next();
        }
        return project == last ? Component.translatable("civicraft.level.last", project.level())
                : Component.translatable("civicraft.level", project.level(), last.level(), Guise.text("civicraft.project." + project.next().id()));
    }

    private static Component reason(ClientGame game, City city, Project project, ProjectProblem problem) {
        return switch (problem) {
            case MISSING_TECHNOLOGY -> Component.translatable("civicraft.problem.missing_technology", ClientGame.technologyName(Technology.of(project)));
            case MISSING_IDEA -> Component.translatable("civicraft.problem.missing_technology", ClientGame.ideaName(Idea.of(project)));
            case MISSING_REQUIREMENT -> Component.translatable("civicraft.problem.missing_requirement", name(game, city, project.requires));
            case MISSING_DISTRICT -> Component.translatable("civicraft.problem.missing_requirement", name(game, city, project.district()));
            case TOO_FEW_CITIZENS -> Component.translatable("civicraft.problem.too_few_citizens", city.citizensForDistrict());
            case TAKEN -> Component.translatable("civicraft.problem.taken", game.playerName(game.state().wonderOwner(project)));
            case NO_SITE -> project.isWonder() ? Guise.text("civicraft.wonder.site." + project.id()) : Component.translatable("civicraft.problem.no_site");
            case MISSING_RESOURCE -> Component.translatable("civicraft.problem.missing_requirement", ClientGame.resourceName(project.resource));
            case ENOUGH -> Component.translatable("civicraft.problem.enough", project.unit(game.faction(city.owner())).limit());
            default -> Component.translatable("civicraft.problem." + problem.id());
        };
    }

    /** Nombre de una tropa con su fuerza y su movimiento. */
    static Component unitFigures(UnitType type) {
        return Component.translatable(type.isRanged() ? "civicraft.unit.figures_ranged" : "civicraft.unit.figures",
                Guise.text("civicraft.unit." + type.id()), type.strength, type.movement);
    }

    private static Component turns(ClientGame game, City city, int points) {
        return Component.translatable("civicraft.city.turns",
                city.turnsFor(points, game.board().map(), game.nation(city)));
    }

    static Component name(ClientGame game, City city, Project project) {
        return game.projectName(project, game.faction(city.owner()));
    }

    /** El icono de un oficio de las ciudades-estado. */
    static ItemStack emblem(CityState.Trade trade) {
        return new ItemStack(switch (trade) {
            case SMITHS -> Items.ANVIL;
            case SCHOLARS -> Items.BOOKSHELF;
            case PRIESTS -> Items.CANDLE;
            case FARMERS -> Items.WHEAT;
            case MAPMAKERS -> Items.COMPASS;
            case MASONS -> Items.STONE_BRICKS;
        });
    }

    static Item icon(Project project, Faction faction) {
        return switch (project) {
            case SETTLER -> Items.BELL;
            case BUILDER -> Items.STONE_SHOVEL;
            case SCOUT, VANGUARD, HEAVY -> icon(project.unit(faction));
            case CAMP -> Items.TARGET;
            case MILITIA -> Items.IRON_SWORD;
            case BARRACKS -> Items.ANVIL;
            case IRON_GOLEM -> Items.IRON_BLOCK;
            case WARDEN -> Items.SCULK_SHRIEKER;
            case GHAST -> faction == Faction.ENDERMEN ? Items.DRAGON_BREATH : Items.FIRE_CHARGE;
            case WITCH -> Items.BREWING_STAND;
            case BREEZE -> Items.WIND_CHARGE;
            case EVOKER -> Items.TOTEM_OF_UNDYING;
            case ROOST -> Items.CRYING_OBSIDIAN;
            case DRAGON -> Items.DRAGON_BREATH;
            case WITHER -> Items.NETHER_STAR;
            case HARBOR -> Items.BARREL;
            case SHIPYARD -> Guise.isNether() ? Items.STONECUTTER : Items.OAK_BOAT;
            case BOAT -> Guise.isNether() ? Items.SADDLE : Look.of(faction).boatItem();
            case DOLPHIN -> Guise.isNether() ? Items.WARPED_FUNGUS : Items.HEART_OF_THE_SEA;
            case ALLAY -> Items.GOLDEN_APPLE;
            case GUARDIAN -> Items.PRISMARINE_CRYSTALS;
            case ELDER_GUARDIAN -> Items.WET_SPONGE;
            case WALLS -> Items.STONE_BRICK_WALL;
            case GRANARY -> Items.HAY_BLOCK;
            case MILL -> Items.WHEAT;
            case GREENHOUSE -> Items.LIGHT_BLUE_STAINED_GLASS;
            case REINFORCED_WALLS -> Items.CHISELED_STONE_BRICKS;
            case OBSIDIAN_WALLS -> Items.OBSIDIAN;
            case ARMORY -> Items.GRINDSTONE;
            case ACADEMY -> Items.WHITE_BANNER;
            case LIGHTHOUSE -> Items.LANTERN;
            case DRY_DOCK -> Items.CHAIN;
            case CAMPUS -> Items.LECTERN;
            case INDUSTRIAL_QUARTER -> Items.BRICKS;
            case COMMERCIAL_QUARTER -> Items.BUNDLE;
            case ENCHANTING_HALL -> Items.ENCHANTING_TABLE;
            case OBSERVATORY -> Items.SPYGLASS;
            case BLAST_FURNACE -> Items.BLAST_FURNACE;
            case FACTORY -> Items.PISTON;
            case BANK -> Items.GOLD_BLOCK;
            case GRAND_BAZAAR -> Items.EMERALD_BLOCK;
            case LIBRARY -> Items.BOOKSHELF;
            case WORKSHOP -> Items.SMITHING_TABLE;
            case MARKET -> Items.EMERALD;
            case JUKEBOX -> Items.JUKEBOX;
            case THEATER -> Items.PLAYER_HEAD;
            case MUSEUM -> Items.PAINTING;
            case ARTS_PLAZA -> Items.NOTE_BLOCK;
            case HOLY_SITE -> Items.FLOWERING_AZALEA;
            case MONASTERY -> Items.IRON_BARS;
            case CATHEDRAL -> Items.BELL;
            case TEMPLE -> Items.CANDLE;
            case CLERIC -> Items.ENCHANTED_BOOK;
            case MERCHANT -> Items.LEAD;
            case DESERT_PYRAMID -> Items.CHISELED_SANDSTONE;
            case JUNGLE_TEMPLE -> Items.MOSSY_COBBLESTONE;
            case OCEAN_MONUMENT -> Items.SEA_LANTERN;
            case WOODLAND_MANSION -> Items.DARK_OAK_DOOR;
            case GREAT_LIBRARY -> Items.CHISELED_BOOKSHELF;
            case ANCIENT_CITY -> Items.SCULK_CATALYST;
            case OMINOUS_CHAMBER -> Items.OMINOUS_TRIAL_KEY;
            case NETHERITE_BEACON -> Items.BEACON;
            case END_PORTAL -> Items.END_PORTAL_FRAME;
            case ENDER_EYES -> Items.ENDER_EYE;
            case EXPEDITION -> Guise.isEnd() ? Items.SUNFLOWER : Items.DRAGON_BREATH;
            case SUPPLIES -> Items.CHEST_MINECART;
        };
    }

    /** Las tropas propias de cada faccion. */
    private static Item icon(UnitType type) {
        return switch (type) {
            case CAMEL_SCOUT -> Items.SADDLE;
            case SNOW_GOLEM -> Items.CARVED_PUMPKIN;
            case CAT -> Items.STRING;
            case GOAT -> Items.GOAT_HORN;
            case SNIFFER -> Items.SNIFFER_EGG;
            case POLAR_BEAR -> Items.SALMON;
            case HORSE_RIDER -> Items.LEATHER_HORSE_ARMOR;
            case BEES -> Items.BEE_NEST;
            case COWS -> Items.LEATHER;
            case PARROT -> Items.FEATHER;
            case LLAMA -> Items.RED_CARPET;
            case ARMADILLO -> Items.ARMADILLO_SCUTE;
            case FOX -> Items.SWEET_BERRIES;
            case STRIDER -> Items.WARPED_FUNGUS_ON_A_STICK;
            case ENDERMAN -> Items.ENDER_PEARL;
            case ENDERMITES -> Items.ENDERMITE_SPAWN_EGG;
            case SHULKER -> Items.SHULKER_SHELL;
            case HOGLIN -> Items.CRIMSON_FUNGUS;
            case PIGLIN_BRUTE -> Items.GOLDEN_AXE;
            case PATROL -> Items.CROSSBOW;
            case VINDICATOR -> Items.IRON_AXE;
            case RAVAGER -> Items.OMINOUS_BOTTLE;
            case WOLVES -> Items.BONE;
            case PANDA -> Items.BAMBOO;
            default -> throw new IllegalArgumentException("No es propia de ninguna faccion: " + type);
        };
    }

    @Nullable
    private Row rowAt(ClientGame game, City city, double x, double y) {
        if (x < margin + 5 || x >= margin + WIDTH - 5 || y < LIST_Y + LIST_HEADER || y >= LIST_Y + LIST_HEADER + view) {
            return null;
        }
        double at = LIST_Y + LIST_HEADER - scroll;
        for (Row row : rows(game, city)) {
            at += row.height();
            if (y < at) {
                return row;
            }
        }
        return null;
    }

    /** @return si la rueda era para la lista de este panel */
    boolean scroll(ClientGame game, double x, double y, double amount) {
        if (!contains(game, x, y)) {
            return false;
        }
        if (own(game) != null && x < margin + WIDTH) {
            scroll -= (int) Math.signum(amount) * LIST_ROW; // al pintar no pasa de los extremos
        }
        return true;
    }

    /** @return si el clic era para este panel */
    boolean click(ClientGame game, double x, double y) {
        if (!contains(game, x, y)) {
            return false;
        }
        City city = own(game);
        if (city == null) {
            return true;
        }
        if (canFree(game) && isOnFreeing(game, x, y)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            if (freeing == city.tile()) {
                game.agree(Affair.FREE, city.founder(), -1);
                freeing = -1;
            } else {
                freeing = city.tile();
            }
            return true;
        }
        Row clicked = rowAt(game, city, x, y);
        if (clicked != null) {
            if (!clicked.built.isEmpty()) {
                return true;
            }
            if (clicked.project == null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
                if (clicked.locked == 0) {
                    ClientSettings.toggleFolded(clicked.theme);
                } else if (!unlocked.remove(clicked.theme)) {
                    unlocked.add(clicked.theme);
                }
            } else if (game.problem(city, clicked.project) == null) {
                game.choose(clicked.project, Screen.hasShiftDown());
            }
            return true;
        }
        if (x >= right + WIDTH - 19 && x < right + WIDTH - 7 && y >= top(game) + LAND_Y && y < top(game) + LAND_Y + 12) {
            game.toggleLand();
            return true;
        }
        int row = (int) Math.floor((y - top(game) - QUEUE_Y) / QUEUE_ROW);
        if (x >= right && row >= 0 && row < city.industry().queue().size()) {
            if (x >= right + WIDTH - 19 && x < right + WIDTH - 7) {
                game.editQueue(row, false);
            } else if (row == 0 && x >= right + WIDTH - 32 && x < right + WIDTH - 20) {
                game.buy();
            } else if (row > 0 && x >= right + WIDTH - 32 && x < right + WIDTH - 20) {
                game.editQueue(row, true);
            }
        }
        return true;
    }
}
