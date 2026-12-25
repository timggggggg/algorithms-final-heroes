package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.GeneratePreset;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;
import com.battle.heroes.army.programs.UnitTargetPathFinder;
import com.battle.heroes.army.programs.computer.ComputerArcherProgram;
import com.battle.heroes.army.programs.computer.ComputerSwordsmanProgram;
import com.battle.heroes.army.programs.user.UserArcherProgram;
import com.battle.heroes.util.GameSpeedUtil;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Verifies the packaged algorithms using the loader and models from the official game. */
public final class OfficialGameTest {
    public static void main(String[] args) throws Exception {
        Path plugin = Path.of("jars", "obf.jar").toRealPath();
        Class<?> loader = Class.forName("com.battle.heroes.loader.ClassLoader");

        GeneratePreset preset = load(loader, "getGeneratePreset", GeneratePreset.class, plugin);
        SuitableForAttackUnitsFinder targetFinder = load(
                loader, "getSuitableForAttackUnitsFinder", SuitableForAttackUnitsFinder.class, plugin);
        UnitTargetPathFinder pathFinder = load(
                loader, "getUnitTargetPathFinder", UnitTargetPathFinder.class, plugin);
        SimulateBattle battle = load(loader, "getSimulateBattle", SimulateBattle.class, plugin);

        Unit computerTemplate = archer("Computer", 6, 3, 5, 0, 0);
        Army computer = preset.generate(List.of(computerTemplate), 5);
        check(computer.getUnits().size() == 1 && computer.getPoints() == 5,
                "The loaded preset must spend five points on one archer");
        Unit computerUnit = computer.getUnits().get(0);
        check(computerUnit != computerTemplate, "The preset must create a separate unit");

        Unit rear = archer("Rear", 10, 4, 5, 0, 8);
        Unit front = archer("Front", 10, 4, 5, 2, 8);
        check(targetFinder.getSuitableUnits(List.of(List.of(rear), List.of(), List.of(front)), true)
                        .equals(List.of(front)),
                "Only the exposed left-army unit must be a target");

        Unit start = archer("Start", 10, 4, 5, 0, 0);
        Unit blocked = archer("Obstacle", 10, 4, 5, 1, 0);
        Unit destination = archer("Destination", 10, 4, 5, 2, 0);
        List<Edge> path = pathFinder.getTargetPath(start, destination, List.of(start, blocked, destination));
        check(path.size() == 3 && at(path.get(0), 0, 0) && at(path.get(1), 1, 1) && at(path.get(2), 2, 0),
                "The loaded pathfinder must take a shortest diagonal detour around the obstacle");

        GameSpeedUtil speed = new GameSpeedUtil(0);
        Unit swordsman = new Unit("Swordsman", "Swordsman", 10, 4, 5, "melee", Map.of(), Map.of(), 0, 0);
        Unit meleeTarget = archer("Melee target", 10, 4, 5, 24, 0);
        Army meleeArmy = new Army(List.of(swordsman, blocked));
        Army targetArmy = new Army(List.of(meleeTarget));
        swordsman.setProgram(new ComputerSwordsmanProgram(
                swordsman, meleeArmy, targetArmy, speed, targetFinder, pathFinder));
        check(swordsman.getProgram().attack() == meleeTarget && meleeTarget.getHealth() == 6
                        && swordsman.getxCoordinate() == 0 && swordsman.getyCoordinate() == 0,
                "A game melee program must find the target, go around its ally, attack and return");

        Unit playerUnit = archer("Player", 10, 4, 5, 24, 0);
        Army player = new Army(new ArrayList<>(List.of(playerUnit)));
        playerUnit.setProgram(new UserArcherProgram(playerUnit, player, computer, speed));
        computerUnit.setProgram(new ComputerArcherProgram(computerUnit, computer, player, speed));

        List<Unit> attackers = new ArrayList<>();
        List<Unit> targets = new ArrayList<>();
        PrintBattleLog log = (attacker, target) -> {
            attackers.add(attacker);
            targets.add(target);
        };
        Field logger = battle.getClass().getDeclaredField("printBattleLog");
        logger.setAccessible(true);
        logger.set(battle, log);
        battle.simulate(player, computer);

        check(attackers.equals(List.of(playerUnit, computerUnit, playerUnit))
                        && targets.equals(List.of(computerUnit, playerUnit, computerUnit)),
                "The loaded simulator must alternate the two real game programs and log each attack");
        check(playerUnit.isAlive() && playerUnit.getHealth() == 7 && !computerUnit.isAlive(),
                "The game duel must end after the player's second hit");
        System.out.println("Official Heroes loader: all four packaged algorithms passed");
    }

    private static <T> T load(Class<?> loader, String factory, Class<T> contract, Path expectedJar)
            throws Exception {
        T implementation = contract.cast(loader.getMethod(factory).invoke(null));
        check(implementation != null, "The game cannot load " + contract.getSimpleName());
        Path actualJar = Path.of(implementation.getClass().getProtectionDomain().getCodeSource()
                .getLocation().toURI()).toRealPath();
        check(actualJar.equals(expectedJar), contract.getSimpleName() + " loaded from " + actualJar);
        return implementation;
    }

    private static Unit archer(String name, int health, int attack, int cost, int x, int y) {
        return new Unit(name, "Archer", health, attack, cost, "ranged", Map.of(), Map.of(), x, y);
    }

    private static boolean at(Edge edge, int x, int y) {
        return edge.getX() == x && edge.getY() == y;
    }

    private static void check(boolean passed, String message) {
        if (!passed) {
            throw new AssertionError(message);
        }
    }
}
