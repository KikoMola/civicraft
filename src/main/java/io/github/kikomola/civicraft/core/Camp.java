package io.github.kikomola.civicraft.core;

/**
 * Campamento de los barbaros. Desaparece en cuanto lo pisa una tropa de cualquier jugador.
 *
 * @param age turnos que lleva en pie
 */
public record Camp(int tile, int age) {
    Camp older() {
        return new Camp(tile, age + 1);
    }
}
