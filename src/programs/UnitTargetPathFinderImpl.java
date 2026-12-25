package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final int CELL_COUNT = WIDTH * HEIGHT;
    private static final int UNVISITED = -1;

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        if (attackUnit == null || targetUnit == null) {
            return List.of();
        }

        int startX = attackUnit.getxCoordinate();
        int startY = attackUnit.getyCoordinate();
        int targetX = targetUnit.getxCoordinate();
        int targetY = targetUnit.getyCoordinate();
        if (!isOnBoard(startX, startY) || !isOnBoard(targetX, targetY)) {
            return List.of();
        }

        int start = cellIndex(startX, startY);
        int target = cellIndex(targetX, targetY);
        boolean[] occupied = new boolean[CELL_COUNT];
        if (existingUnitList != null) {
            for (Unit unit : existingUnitList) {
                if (unit == null || !unit.isAlive()) {
                    continue;
                }
                int x = unit.getxCoordinate();
                int y = unit.getyCoordinate();
                if (isOnBoard(x, y)) {
                    occupied[cellIndex(x, y)] = true;
                }
            }
        }
        occupied[start] = false;
        occupied[target] = false;

        List<Edge> direct = directPath(startX, startY, targetX, targetY, occupied);
        if (!direct.isEmpty()) {
            return direct;
        }

        return shortestDetour(start, target, occupied);
    }

    private static List<Edge> directPath(int x, int y, int targetX, int targetY, boolean[] occupied) {
        // Moving along both axes whenever possible attains the Chebyshev lower bound.
        List<Edge> path = new ArrayList<>();
        path.add(new Edge(x, y));
        while (x != targetX || y != targetY) {
            x += Integer.compare(targetX, x);
            y += Integer.compare(targetY, y);
            if (occupied[cellIndex(x, y)]) {
                return List.of();
            }
            path.add(new Edge(x, y));
        }
        return path;
    }

    private static List<Edge> shortestDetour(int start, int target, boolean[] occupied) {
        int[] previous = new int[CELL_COUNT];
        Arrays.fill(previous, UNVISITED);
        previous[start] = start;

        int[] queue = new int[CELL_COUNT];
        int tail = 0;
        queue[tail++] = start;
        for (int head = 0; head < tail; head++) {
            int current = queue[head];
            int x = current / HEIGHT;
            int y = current % HEIGHT;

            for (int nextX = Math.max(0, x - 1); nextX <= Math.min(WIDTH - 1, x + 1); nextX++) {
                for (int nextY = Math.max(0, y - 1); nextY <= Math.min(HEIGHT - 1, y + 1); nextY++) {
                    int next = cellIndex(nextX, nextY);
                    if (occupied[next] || previous[next] != UNVISITED) {
                        continue;
                    }
                    previous[next] = current;
                    if (next == target) {
                        return restorePath(start, target, previous);
                    }
                    queue[tail++] = next;
                }
            }
        }
        return List.of();
    }

    private static List<Edge> restorePath(int start, int target, int[] previous) {
        List<Edge> path = new ArrayList<>();
        int current = target;
        path.add(new Edge(current / HEIGHT, current % HEIGHT));
        while (current != start) {
            current = previous[current];
            path.add(new Edge(current / HEIGHT, current % HEIGHT));
        }
        Collections.reverse(path);
        return path;
    }

    private static boolean isOnBoard(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }

    private static int cellIndex(int x, int y) {
        return x * HEIGHT + y;
    }
}
