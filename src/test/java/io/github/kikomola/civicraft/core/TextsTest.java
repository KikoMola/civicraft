package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Todo lo que sale en la enciclopedia y en los consejos esta escrito, y en los dos idiomas. */
class TextsTest {
    private static final Map<String, String> SPANISH = texts("es_es");
    private static final Map<String, String> ENGLISH = texts("en_us");

    /** Los archivos llevan un texto por linea, asi que basta con leerlas. */
    private static Map<String, String> texts(String language) {
        try (InputStream file = TextsTest.class.getResourceAsStream("/assets/civicraft/lang/" + language + ".json")) {
            Map<String, String> all = new HashMap<>();
            Matcher line = Pattern.compile("(?m)^ *\"([^\"]+)\": \"(.*)\",?$").matcher(new String(file.readAllBytes(), StandardCharsets.UTF_8));
            while (line.find()) {
                all.put(line.group(1), line.group(2));
            }
            return all;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void bothLanguagesSayTheSame() {
        assertEquals(new TreeSet<>(SPANISH.keySet()), new TreeSet<>(ENGLISH.keySet()));
        for (String key : SPANISH.keySet()) {
            assertEquals(blanks(SPANISH.get(key)), blanks(ENGLISH.get(key)), key);
        }
    }

    /** Los huecos de un texto, en cualquier orden. */
    private static List<String> blanks(String text) {
        return Stream.of(text.split("(?=%)")).filter(part -> part.matches("(?s)%(\\d\\$)?s.*"))
                .map(part -> part.startsWith("%s") ? "%s" : part.substring(0, 4)).sorted().toList();
    }

    @Test
    void everyPageIsWritten() {
        List<String> keys = new ArrayList<>();
        for (Topic topic : Topic.values()) {
            keys.addAll(List.of("topic." + topic.id(), "topic." + topic.id() + ".text"));
        }
        for (Tip tip : Tip.values()) {
            keys.add("tip." + tip.id());
        }
        for (UnitType type : UnitType.values()) {
            boolean common = Stream.of(Project.values()).anyMatch(project -> !project.isPeculiar() && project.unit(Faction.SIROCCO) == type);
            keys.addAll(List.of("unit." + type.id(), (common ? "project." : "unit.") + type.id() + ".desc"));
        }
        for (Project project : Project.values()) {
            if (!project.isPeculiar()) {
                keys.add("project." + project.id() + ".desc");
            }
            if (project.kind != Project.Kind.UNIT) {
                keys.add("project." + project.id());
            }
        }
        for (Technology technology : Technology.values()) {
            keys.addAll(List.of("technology." + technology.id(), "technology." + technology.id() + ".desc"));
        }
        for (Idea idea : Idea.values()) {
            keys.addAll(List.of("idea." + idea.id(), "idea." + idea.id() + ".desc"));
        }
        for (Government government : Government.values()) {
            keys.addAll(List.of("government." + government.id(), "government." + government.id() + ".desc"));
        }
        for (Policy policy : Policy.values()) {
            keys.addAll(List.of("policy." + policy.id(), "policy." + policy.id() + ".desc", "policy." + policy.id() + ".short"));
        }
        for (Improvement.Kind kind : Improvement.Kind.values()) {
            keys.addAll(List.of("improvement." + kind.id(), "improvement." + kind.id() + ".desc"));
        }
        for (Terrain terrain : Terrain.values()) {
            keys.add("terrain." + terrain.id());
            if (terrain.water || terrain == Terrain.POLAR_ICE) {
                keys.add("terrain." + terrain.id() + ".desc");
            }
        }
        for (Feature feature : Feature.values()) {
            if (feature != Feature.NONE && feature != Feature.VOID) {
                keys.addAll(List.of("feature." + feature.id(), "feature." + feature.id() + ".desc"));
            }
        }
        for (Relief relief : List.of(Relief.HILLS, Relief.MOUNTAIN)) {
            keys.addAll(List.of("relief." + relief.id(), "relief." + relief.id() + ".desc"));
        }
        for (Resource resource : Resource.values()) {
            if (resource != Resource.NONE) {
                keys.add("resource." + resource.id());
            }
        }
        for (Faction faction : Faction.PLAYABLE) {
            for (String part : List.of("", ".short", ".leader", ".ability", ".ability.desc", ".homeland")) {
                keys.add("faction." + faction.id() + part);
            }
            keys.addAll(List.of("agenda." + faction.id() + ".likes", "agenda." + faction.id() + ".dislikes"));
        }
        for (CityState city : CityState.values()) {
            keys.addAll(List.of("city_state." + city.id(), "trade." + city.trade.id(), "trade." + city.trade.id() + ".desc", "trade." + city.trade.id() + ".friend", "trade." + city.trade.id() + ".ward"));
        }
        for (Errand.Kind kind : Errand.Kind.values()) {
            keys.add("errand." + kind.id());
        }
        for (CityState.Share share : CityState.Share.values()) {
            keys.add("city_states." + share.id());
        }
        for (Opinion.Motive motive : Opinion.Motive.values()) {
            keys.add("opinion." + motive.id());
        }
        for (Article.Kind kind : Article.Kind.values()) {
            keys.add("deal." + kind.id() + ".any");
        }
        for (Bond.Kind kind : Bond.Kind.values()) {
            keys.addAll(List.of("bond." + kind.id(), "bond." + kind.id() + ".short", "bond." + kind.id() + ".desc"));
        }
        for (Opinion.Mood mood : Opinion.Mood.values()) {
            keys.add("mood." + mood.id());
        }
        assertEquals(List.of(), keys.stream().filter(key -> !SPANISH.containsKey("civicraft." + key)).toList());
    }

    /** Un texto propio de un mundo sustituye a otro que vale para todos. */
    @Test
    void worldTextsReplaceAnother() {
        for (World world : World.values()) {
            for (String key : SPANISH.keySet()) {
                if (key.endsWith("." + world.id()) && !key.equals("civicraft.world." + world.id())) {
                    assertTrue(SPANISH.containsKey(key.substring(0, key.length() - world.id().length() - 1)), key);
                }
            }
        }
    }
}
