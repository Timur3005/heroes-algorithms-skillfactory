package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        int startX = attackUnit.getxCoordinate();
        int startY = attackUnit.getyCoordinate();
        int targetX = targetUnit.getxCoordinate();
        int targetY = targetUnit.getyCoordinate();
        if (!isInside(startX, startY) || !isInside(targetX, targetY)) {
            return List.of();
        }

        boolean[][] blocked = occupiedCells(existingUnitList);
        blocked[targetX][targetY] = false;

        Edge start = new Edge(startX, startY);
        Edge[][] previous = new Edge[WIDTH][HEIGHT];
        previous[startX][startY] = start;
        Deque<Edge> queue = new ArrayDeque<>();
        queue.addLast(start);

        while (!queue.isEmpty()) {
            Edge current = queue.removeFirst();
            if (current.getX() == targetX && current.getY() == targetY) {
                List<Edge> path = new ArrayList<>();
                for (Edge position = current; position != start;
                     position = previous[position.getX()][position.getY()]) {
                    path.add(position);
                }
                path.add(start);
                Collections.reverse(path);
                return path;
            }

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = current.getX() + dx;
                    int y = current.getY() + dy;
                    if (isInside(x, y) && !blocked[x][y] && previous[x][y] == null) {
                        previous[x][y] = current;
                        queue.addLast(new Edge(x, y));
                    }
                }
            }
        }
        return List.of();
    }

    boolean canReachAny(List<Unit> attackers, List<Unit> targets, List<Unit> existingUnitList) {
        boolean[][] attackerCells = occupiedCells(attackers);
        boolean[][] unavailable = occupiedCells(existingUnitList);
        Deque<Edge> queue = new ArrayDeque<>();

        // Search from every target toward the attackers, stopping at any attacker cell.
        for (Unit target : targets) {
            int x = target.getxCoordinate();
            int y = target.getyCoordinate();
            if (target.isAlive() && isInside(x, y)) {
                if (attackerCells[x][y]) {
                    return true;
                }
                unavailable[x][y] = true;
                queue.addLast(new Edge(x, y));
            }
        }

        while (!queue.isEmpty()) {
            Edge current = queue.removeFirst();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = current.getX() + dx;
                    int y = current.getY() + dy;
                    if (!isInside(x, y)) {
                        continue;
                    }
                    if (attackerCells[x][y]) {
                        return true;
                    }
                    if (!unavailable[x][y]) {
                        unavailable[x][y] = true;
                        queue.addLast(new Edge(x, y));
                    }
                }
            }
        }
        return false;
    }

    private static boolean[][] occupiedCells(List<Unit> units) {
        boolean[][] occupied = new boolean[WIDTH][HEIGHT];
        for (Unit unit : units) {
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            if (unit.isAlive() && isInside(x, y)) {
                occupied[x][y] = true;
            }
        }
        return occupied;
    }

    private static boolean isInside(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }
}
