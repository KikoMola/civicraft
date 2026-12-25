package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;

/** Algo que se aprende dedicandole puntos cada turno: una {@link Technology} o una {@link Idea}. */
public interface Lore<T extends Lore<T>> {
    /** De 1 en adelante: la columna de su arbol. */
    int era();

    /** De 1 en adelante: la fila de su arbol, que es la rama a la que pertenece. */
    int row();

    /** Puntos que cuesta. */
    int cost();

    /** Lo que hay que conocer antes. */
    List<T> requires();

    String id();

    /** Lo que permite un proyecto, venga de donde venga, o {@code null} si se sabe hacer desde el principio. */
    static Lore<?> of(Project project) {
        Technology technology = Technology.of(project);
        return technology != null ? technology : Idea.of(project);
    }

    /** Todo lo que hay que conocer antes, en un orden en el que se puede aprender, y al final esto mismo. */
    @SuppressWarnings("unchecked")
    default List<T> lineage() {
        List<T> all = new ArrayList<>();
        for (T topic : requires()) {
            topic.lineage().stream().filter(t -> !all.contains(t)).forEach(all::add);
        }
        all.add((T) this);
        return all;
    }
}
