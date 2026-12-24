package io.github.kikomola.civicraft.core;

/** Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno. */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft);
    }

    public Unit refreshed() {
        return new Unit(id, type, owner, tile, type.movement);
    }
}
