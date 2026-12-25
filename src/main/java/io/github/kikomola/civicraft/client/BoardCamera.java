package io.github.kikomola.civicraft.client;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Camara cenital inclinada que mira al norte. Mueve al jugador (espectador) para que el servidor cargue
 * los chunks que hacen falta. En X no tiene limites: el mundo se repite. En Z la frenan los polos.
 */
public final class BoardCamera {
    public static final double FOV = 40;
    /** Lo que se considera borde, en tanto por uno del ancho y del alto. */
    private static final double EDGE = 0.1;
    private static final double PITCH = 62;
    private static final double MIN_DISTANCE = 45;
    private static final double OVERVIEW = 150;

    private final Board board;
    private final SurfaceCache surface;
    private final FogLayer fog;
    private double x;
    private double z;
    private double distance = 110;
    private double targetX;
    private double targetZ;
    private double targetDistance = distance;

    BoardCamera(Board board, SurfaceCache surface, FogLayer fog) {
        this.fog = fog;
        this.board = board;
        this.surface = surface;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double distance() {
        return distance;
    }

    /** Coloca la camara de golpe sobre una casilla. */
    void jumpTo(int tile) {
        lookAt(tile);
        x = targetX;
        z = targetZ;
    }

    /** Coloca la camara de golpe sobre un punto. */
    void jumpTo(double worldX, double worldZ, double from) {
        targetX = x = worldX;
        targetZ = z = clampZ(worldZ);
        targetDistance = distance = Math.min(from, maxDistance());
    }

    /** Se coloca igual que otra. */
    void copy(BoardCamera other) {
        x = other.x;
        z = other.z;
        distance = other.distance;
        targetX = other.targetX;
        targetZ = other.targetZ;
        targetDistance = other.targetDistance;
    }

    /** Desliza la camara hasta una casilla por el lado mas corto. */
    public void lookAt(int tile) {
        int col = board.grid().col(tile);
        int row = board.grid().row(tile);
        lookAt(HexGrid.centerX(col, row), HexGrid.centerZ(row));
    }

    public void lookAt(double worldX, double worldZ) {
        targetX = board.grid().nearestCopyX(worldX, x);
        targetZ = clampZ(worldZ);
    }

    /** Se desliza hasta el punto medio entre dos casillas. */
    void lookBetween(int one, int other) {
        HexGrid grid = board.grid();
        double from = HexGrid.centerX(grid.col(one), grid.row(one));
        double to = grid.nearestCopyX(HexGrid.centerX(grid.col(other), grid.row(other)), from);
        lookAt((from + to) / 2, (HexGrid.centerZ(grid.row(one)) + HexGrid.centerZ(grid.row(other))) / 2);
    }

    /** Adonde se dirige. */
    Vec3 target() {
        return new Vec3(targetX, 0, targetZ);
    }

    public void pan(double dx, double dz) {
        targetX += dx;
        targetZ = clampZ(targetZ + dz);
    }

    public void zoom(double steps) {
        targetDistance = Mth.clamp(targetDistance * Math.pow(0.88, steps), MIN_DISTANCE, maxDistance());
    }

    /** Se aparta, si esta mas cerca, hasta que quepan entre los paneles una ciudad y lo que tenga a tiro. */
    void standBack() {
        targetDistance = Math.max(targetDistance, Math.min(OVERVIEW, maxDistance()));
    }

    private double clampZ(double value) {
        return Mth.clamp(value, HexGrid.ROW_SPACING * 2.5, board.grid().depthInBlocks() - HexGrid.ROW_SPACING * 1.5);
    }

    /** No alejarse mas de lo que alcanza la distancia de renderizado. */
    private static double maxDistance() {
        return Mth.clamp(Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 / 1.35, 70, 190);
    }

    void update(double seconds) {
        targetDistance = Math.min(targetDistance, maxDistance());
        double t = 1 - Math.exp(-seconds * 10);
        x += (targetX - x) * t;
        z += (targetZ - z) * t;
        distance += (targetDistance - distance) * t;
    }

    public Vec3 position() {
        double pitch = Math.toRadians(PITCH);
        return new Vec3(x, TerrainShape.LAND_Y + 1 + Math.sin(pitch) * distance, z + Math.cos(pitch) * distance);
    }

    public float pitch() {
        return (float) PITCH;
    }

    /** El giro de la camara, para poner de cara a ella lo que es plano. */
    public Quaternionf rotation() {
        return new Quaternionf().rotationX((float) -Math.toRadians(PITCH));
    }

    /** Direccion del rayo que pasa por un punto de la pantalla (0 a 1 en cada eje). */
    private static Vec3 ray(double screenX, double screenY, double aspect) {
        double pitch = Math.toRadians(PITCH);
        double tan = Math.tan(Math.toRadians(FOV) / 2);
        double right = (screenX * 2 - 1) * tan * aspect;
        double up = (1 - screenY * 2) * tan;
        return new Vec3(right, -Math.sin(pitch) + up * Math.cos(pitch), -Math.cos(pitch) - up * Math.sin(pitch));
    }

    /** Punto de la pantalla (0 a 1 en cada eje) en el que se ve un punto del mundo. */
    public Vec2 project(Vec3 point, double aspect) {
        double pitch = Math.toRadians(PITCH);
        double tan = Math.tan(Math.toRadians(FOV) / 2);
        Vec3 d = point.subtract(position());
        double depth = -d.y * Math.sin(pitch) - d.z * Math.cos(pitch);
        double up = d.y * Math.cos(pitch) - d.z * Math.sin(pitch);
        return new Vec2((float) ((d.x / depth / (tan * aspect) + 1) / 2), (float) ((1 - up / depth / tan) / 2));
    }

    /** Si una casilla se ve, sin contar los bordes de la pantalla. */
    boolean shows(int tile) {
        var window = Minecraft.getInstance().getWindow();
        int row = board.grid().row(tile);
        Vec2 at = project(new Vec3(board.grid().nearestCopyX(HexGrid.centerX(board.grid().col(tile), row), x), TerrainShape.LAND_Y,
                HexGrid.centerZ(row)), (double) window.getWidth() / window.getHeight());
        return at.x > EDGE && at.x < 1 - EDGE && at.y > EDGE && at.y < 1 - EDGE;
    }

    /** Punto del plano del suelo bajo un punto de la pantalla. */
    public Vec3 groundAt(double screenX, double screenY, double aspect) {
        Vec3 eye = position();
        Vec3 ray = ray(screenX, screenY, aspect);
        return eye.add(ray.scale((TerrainShape.LAND_Y + 1 - eye.y) / ray.y));
    }

    /** Casilla bajo un punto de la pantalla teniendo en cuenta el relieve, o {@code null} fuera del mapa. */
    @Nullable
    public HexGrid.Cell cellAt(double screenX, double screenY, double aspect) {
        Vec3 eye = position();
        Vec3 ray = ray(screenX, screenY, aspect);
        Vec3 point = eye.add(ray.scale((TerrainShape.LAND_Y + 30 - eye.y) / ray.y));
        Vec3 step = ray.scale(-0.4 / ray.y);
        while (point.y > TerrainShape.WATER_Y) {
            HexGrid.Cell cell = HexGrid.cellAt(Math.floor(point.x) + 0.5, Math.floor(point.z) + 0.5);
            // Lo inexplorado se ve como un papel liso, y el raton no debe notar lo que hay debajo.
            boolean covered = board.grid().validRow(cell.row()) && !fog.isUncovered(board.grid().index(cell.col(), cell.row()));
            if (point.y <= (covered ? TerrainShape.LAND_Y + 1 : surface.at(point.x, point.z))) {
                return board.grid().validRow(cell.row()) ? cell : null;
            }
            point = point.add(step);
        }
        return null;
    }
}
