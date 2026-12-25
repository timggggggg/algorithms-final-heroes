package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class UnitTargetPathFinderTest {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final UnitTargetPathFinderImpl FINDER = new UnitTargetPathFinderImpl();

    public static void main(String[] args) {
        verifiesExampleAndCorners();
        goesAroundOccupiedCells();
        detectsAnUnreachableTarget();
        ignoresFallenUnits();
        comparesWithReferenceSearch();
        System.out.println("UnitTargetPathFinderTest: OK (560 reference boards and boundary cases)");
    }

    private static void verifiesExampleAndCorners() {
        Unit start = unit(1, 2);
        Unit target = unit(0, 0);
        List<Edge> path = FINDER.getTargetPath(start, target, List.of(start, target));
        check(path.size() == 3, "The example needs two moves");
        check(cellEquals(path.get(0), 1, 2), "Missing start");
        check(cellEquals(path.get(1), 0, 1), "Expected a diagonal step in the example");
        check(cellEquals(path.get(2), 0, 0), "Missing target");

        Unit corner = unit(WIDTH - 1, HEIGHT - 1);
        List<Edge> sameCell = FINDER.getTargetPath(corner, corner, List.of(corner));
        check(sameCell.size() == 1 && cellEquals(sameCell.get(0), WIDTH - 1, HEIGHT - 1), "Same cell");
        check(FINDER.getTargetPath(corner, unit(WIDTH, 0), List.of()).isEmpty(), "Off-board target");
        check(FINDER.getTargetPath(unit(-1, 0), corner, List.of()).isEmpty(), "Off-board source");

        // A diagonal move into a free cell is allowed even if the orthogonal neighbors are occupied.
        List<Edge> diagonal = FINDER.getTargetPath(target, unit(1, 1), List.of(unit(0, 1), unit(1, 0)));
        check(diagonal.size() == 2, "Allowed diagonal between obstacles");
    }

    private static void goesAroundOccupiedCells() {
        Unit start = unit(0, 0);
        Unit target = unit(3, 0);
        List<Unit> units = List.of(start, target, unit(1, 0), unit(1, 1));
        boolean[][] occupied = new boolean[WIDTH][HEIGHT];
        occupied[1][0] = true;
        occupied[1][1] = true;
        List<Edge> path = FINDER.getTargetPath(start, target, units);
        verifyPath(path, start, target, occupied, 4, "forced detour");
    }

    private static void detectsAnUnreachableTarget() {
        Unit start = unit(10, 10);
        Unit target = unit(0, 0);
        List<Unit> units = List.of(start, target, unit(0, 1), unit(1, 0), unit(1, 1));
        check(FINDER.getTargetPath(start, target, units).isEmpty(), "A surrounded target is unreachable");
        check(FINDER.getTargetPath(target, start, units).isEmpty(), "A surrounded source cannot move");
    }

    private static void ignoresFallenUnits() {
        Unit corpse = unit(1, 1);
        corpse.setAlive(false);
        List<Edge> path = FINDER.getTargetPath(unit(0, 0), unit(2, 2), List.of(corpse));
        check(path.size() == 3 && cellEquals(path.get(1), 1, 1), "Fallen unit must not block traversal");
    }

    private static void comparesWithReferenceSearch() {
        Random random = new Random(2026);
        for (int iteration = 0; iteration < 560; iteration++) {
            Unit start = randomUnit(random);
            Unit target = randomUnit(random);
            List<Unit> units = new ArrayList<>(List.of(start, target));
            boolean[][] occupied = new boolean[WIDTH][HEIGHT];
            double density = 0.1 * (iteration % 8);
            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (random.nextDouble() < density && !cellEquals(start, x, y) && !cellEquals(target, x, y)) {
                        units.add(unit(x, y));
                        occupied[x][y] = true;
                    }
                }
            }
            int expected = referenceDistance(start, target, occupied);
            verifyPath(FINDER.getTargetPath(start, target, units), start, target, occupied, expected,
                    "random board " + iteration);
        }
    }

    private static int referenceDistance(Unit start, Unit target, boolean[][] occupied) {
        ArrayDeque<int[]> open = new ArrayDeque<>();
        boolean[][] seen = new boolean[WIDTH][HEIGHT];
        open.add(new int[]{start.getxCoordinate(), start.getyCoordinate(), 0});
        seen[start.getxCoordinate()][start.getyCoordinate()] = true;
        while (!open.isEmpty()) {
            int[] cell = open.remove();
            if (cellEquals(target, cell[0], cell[1])) {
                return cell[2];
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = cell[0] + dx;
                    int y = cell[1] + dy;
                    if (x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT && !seen[x][y] && !occupied[x][y]) {
                        seen[x][y] = true;
                        open.add(new int[]{x, y, cell[2] + 1});
                    }
                }
            }
        }
        return -1;
    }

    private static void verifyPath(List<Edge> path, Unit start, Unit target, boolean[][] occupied,
                                   int expected, String description) {
        check(path.size() == expected + 1, description + " has incorrect length");
        if (expected < 0) {
            return;
        }
        check(cellEquals(path.get(0), start.getxCoordinate(), start.getyCoordinate()), description + " source");
        check(cellEquals(path.get(expected), target.getxCoordinate(), target.getyCoordinate()), description + " target");
        for (int index = 1; index < path.size(); index++) {
            Edge previous = path.get(index - 1);
            Edge next = path.get(index);
            int dx = Math.abs(previous.getX() - next.getX());
            int dy = Math.abs(previous.getY() - next.getY());
            check(Math.max(dx, dy) == 1, description + " contains a jump or zero-length move");
            check(!occupied[next.getX()][next.getY()], description + " crosses an occupied cell");
        }
    }

    private static Unit randomUnit(Random random) {
        return unit(random.nextInt(WIDTH), random.nextInt(HEIGHT));
    }

    private static Unit unit(int x, int y) {
        Unit unit = new Unit("Test", "archer", 10, 5, 5, "range", Map.of(), Map.of(), x, y);
        unit.setxCoordinate(x);
        unit.setyCoordinate(y);
        unit.setAlive(true);
        return unit;
    }

    private static boolean cellEquals(Unit unit, int x, int y) {
        return unit.getxCoordinate() == x && unit.getyCoordinate() == y;
    }

    private static boolean cellEquals(Edge cell, int x, int y) {
        return cell.getX() == x && cell.getY() == y;
    }

    private static void check(boolean passed, String message) {
        if (!passed) {
            throw new AssertionError(message);
        }
    }
}
