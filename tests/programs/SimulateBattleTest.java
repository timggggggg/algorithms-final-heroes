package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SimulateBattleTest {
    public static void main(String[] args) throws Exception {
        alternatesTurnsAndSkipsFallenUnits();
        stopsWhenLastOpponentsFallTogether();
        cannotStartAgainstAnEmptyArmy();
        stopsAfterRoundWithoutProgress();
        continuesAfterMovement();
        reordersIfAttackChangesBeforeTheNextRound();
        propagatesInterruption();
        handlesLargeArmies();
        System.out.println("SimulateBattleTest passed");
    }

    private static void alternatesTurnsAndSkipsFallenUnits() throws Exception {
        Unit first = fighter("first", 5);
        Unit tie = fighter("tie", 5);
        Unit slow = fighter("slow", 1);
        Unit strongest = fighter("strongest", 9);
        Unit reserve = fighter("reserve", 2);
        Unit alreadyDead = fighter("already-dead", 10);
        alreadyDead.setAlive(false);

        setAttack(first, () -> defeat(strongest.isAlive() ? strongest : reserve));
        setAttack(tie, () -> null);
        setAttack(slow, () -> null);
        setAttack(reserve, () -> damage(slow));
        setAttack(strongest, SimulateBattleTest::unexpectedAttack);
        setAttack(alreadyDead, SimulateBattleTest::unexpectedAttack);

        Army players = new Army(List.of(slow, first, alreadyDead, tie));
        List<String> log = new ArrayList<>();
        withTrace(log).simulate(players, new Army(List.of(reserve, strongest)));
        expect(List.of("first:strongest", "reserve:slow", "tie:-", "slow:-", "first:reserve"), log);
        expect(List.of(slow, first, alreadyDead, tie), players.getUnits());
    }

    private static void stopsWhenLastOpponentsFallTogether() throws Exception {
        Unit player = fighter("player", 2);
        Unit computer = fighter("computer", 3);
        setAttack(player, () -> {
            defeat(player);
            return defeat(computer);
        });
        setAttack(computer, SimulateBattleTest::unexpectedAttack);

        List<String> log = new ArrayList<>();
        withTrace(log).simulate(new Army(List.of(player)), new Army(List.of(computer)));
        expect(List.of("player:computer"), log);
        expect(false, player.isAlive());
        expect(false, computer.isAlive());
    }

    private static void cannotStartAgainstAnEmptyArmy() throws InterruptedException {
        Unit computer = fighter("computer", 1);
        setAttack(computer, SimulateBattleTest::unexpectedAttack);
        new SimulateBattleImpl().simulate(new Army(), new Army(List.of(computer)));
    }

    private static void stopsAfterRoundWithoutProgress() throws Exception {
        Unit player = fighter("player", 0);
        Unit computer = fighter("computer", 0);
        setAttack(player, () -> null);
        setAttack(computer, () -> player);

        List<String> log = new ArrayList<>();
        withTrace(log).simulate(new Army(List.of(player)), new Army(List.of(computer)));
        expect(List.of("player:-", "computer:player"), log);
    }

    private static void continuesAfterMovement() throws Exception {
        Unit player = fighter("player", 1);
        Unit computer = fighter("computer", 1);
        setAttack(player, () -> {
            if (player.getxCoordinate() == 0) {
                player.setxCoordinate(1);
                return null;
            }
            return defeat(computer);
        });
        setAttack(computer, () -> null);

        List<String> log = new ArrayList<>();
        withTrace(log).simulate(new Army(List.of(player)), new Army(List.of(computer)));
        expect(List.of("player:-", "computer:-", "player:computer"), log);
    }

    private static void reordersIfAttackChangesBeforeTheNextRound() throws Exception {
        Unit fast = fighter("fast", 2);
        Unit slow = fighter("slow", 1);
        Unit computer = fighter("computer", 1);
        setAttack(fast, () -> {
            slow.setBaseAttack(3);
            return null;
        });
        setAttack(slow, () -> computer.getHealth() == 4 ? damage(computer) : defeat(computer));
        setAttack(computer, () -> null);

        List<String> log = new ArrayList<>();
        withTrace(log).simulate(new Army(List.of(slow, fast)), new Army(List.of(computer)));
        expect(List.of("fast:-", "computer:-", "slow:computer", "slow:computer"), log);
    }

    private static void propagatesInterruption() {
        Unit player = fighter("player", 1);
        Unit computer = fighter("computer", 1);
        setAttack(player, () -> {
            throw new InterruptedException("interrupted by test program");
        });
        setAttack(computer, SimulateBattleTest::unexpectedAttack);

        try {
            new SimulateBattleImpl().simulate(new Army(List.of(player)), new Army(List.of(computer)));
            throw new AssertionError("Expected interruption to reach the caller");
        } catch (InterruptedException exception) {
            expect("interrupted by test program", exception.getMessage());
        }
    }

    private static void handlesLargeArmies() throws Exception {
        int sideSize = 2_000;
        List<Unit> players = new ArrayList<>();
        List<Unit> computers = new ArrayList<>();
        for (int i = 0; i < sideSize; i++) {
            Unit player = fighter("p" + i, sideSize - i);
            Unit computer = fighter("c" + i, sideSize - i);
            computer.setHealth(2);
            setAttack(player, () -> damage(computer));
            setAttack(computer, () -> null);
            players.add(player);
            computers.add(computer);
        }

        int[] turns = {0};
        withLogger((attacker, target) -> turns[0]++).simulate(new Army(players), new Army(computers));
        expect(4 * sideSize - 1, turns[0]);
        expect(0L, computers.stream().filter(Unit::isAlive).count());
    }

    private static SimulateBattleImpl withTrace(List<String> log) throws ReflectiveOperationException {
        return withLogger((attacker, target) ->
                log.add(attacker.getName() + ":" + (target == null ? "-" : target.getName())));
    }

    private static SimulateBattleImpl withLogger(PrintBattleLog logger) throws ReflectiveOperationException {
        SimulateBattleImpl battle = new SimulateBattleImpl();
        Field field = SimulateBattleImpl.class.getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(battle, logger);
        return battle;
    }

    private static Unit fighter(String name, int attack) {
        return new Unit(name, "test", 4, attack, 1, "melee", Map.of(), Map.of(), 0, 0);
    }

    private static void setAttack(Unit unit, Attack action) {
        unit.setProgram(new Program(unit, null, null, null) {
            @Override
            public Unit attack() throws InterruptedException {
                return action.perform();
            }
        });
    }

    private static Unit damage(Unit target) {
        target.setHealth(target.getHealth() - 1);
        if (target.getHealth() == 0) {
            target.setAlive(false);
        }
        return target;
    }

    private static Unit defeat(Unit target) {
        target.setHealth(0);
        target.setAlive(false);
        return target;
    }

    private static Unit unexpectedAttack() {
        throw new AssertionError("A unit acted after being defeated or after the battle ended");
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    @FunctionalInterface
    private interface Attack {
        Unit perform() throws InterruptedException;
    }
}
