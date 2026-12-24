package io.github.kikomola.civicraft.core;

/** Partida lista para usar: configuracion, mapa generado y su relieve en bloques. */
public record Board(GameSetup setup, BoardMap map, TerrainShape shape) {
    public static Board of(GameSetup setup) {
        BoardMap map = MapGenerator.generate(setup.world(), setup.size(), setup.shape(), setup.seed());
        return new Board(setup, map, new TerrainShape(map));
    }

    public HexGrid grid() {
        return map.grid();
    }
}
