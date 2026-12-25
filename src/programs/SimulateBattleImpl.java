package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class SimulateBattleImpl implements SimulateBattle {
    private static final Comparator<Fighter> TURN_ORDER = Comparator
            .comparingInt((Fighter fighter) -> fighter.unit.getBaseAttack()).reversed()
            .thenComparingInt(fighter -> fighter.initialPosition);

    // The game injects this callback by field name.
    private PrintBattleLog printBattleLog;

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        checkInterrupted();
        Lineup player = new Lineup(playerArmy.getUnits());
        Lineup computer = new Lineup(computerArmy.getUnits());

        while (player.hasLivingUnits() && computer.hasLivingUnits()) {
            playRound(player, computer);
            if (!player.hasLivingUnits() || !computer.hasLivingUnits()) {
                return;
            }
            boolean playerChanged = player.prepareNextRound();
            boolean computerChanged = computer.prepareNextRound();
            if (!playerChanged && !computerChanged) {
                return; // A full round left the battle in the same state.
            }
        }
    }

    private void playRound(Lineup player, Lineup computer) throws InterruptedException {
        Iterator<Fighter> playerTurns = player.fighters.iterator();
        Iterator<Fighter> computerTurns = computer.fighters.iterator();

        while (player.hasLivingUnits() && computer.hasLivingUnits()) {
            Unit playerUnit = player.nextLiving(playerTurns);
            if (playerUnit != null) {
                attack(playerUnit, player, computer);
            }
            if (!player.hasLivingUnits() || !computer.hasLivingUnits()) {
                return;
            }

            Unit computerUnit = computer.nextLiving(computerTurns);
            if (computerUnit != null) {
                attack(computerUnit, computer, player);
            }
            if (playerUnit == null && computerUnit == null) {
                return;
            }
        }
    }

    private void attack(Unit unit, Lineup attackers, Lineup defenders) throws InterruptedException {
        checkInterrupted();
        Program program = unit.getProgram();
        if (program == null) {
            return;
        }
        Unit target = program.attack();
        if (printBattleLog != null) {
            printBattleLog.printBattleLog(unit, target);
        }
        attackers.removeIfDead(unit);
        defenders.removeIfDead(target);
    }

    private static void checkInterrupted() throws InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException("Battle interrupted");
        }
    }

    private static final class Lineup {
        private final List<Fighter> fighters = new ArrayList<>();
        private final Set<Unit> living = Collections.newSetFromMap(new IdentityHashMap<>());

        private Lineup(List<Unit> units) {
            for (Unit unit : units) {
                if (unit.isAlive() && living.add(unit)) {
                    fighters.add(new Fighter(unit, fighters.size()));
                }
            }
            fighters.sort(TURN_ORDER);
        }

        private boolean hasLivingUnits() {
            return !living.isEmpty();
        }

        private Unit nextLiving(Iterator<Fighter> turns) {
            while (turns.hasNext()) {
                Unit unit = turns.next().unit;
                if (unit.isAlive()) {
                    return unit;
                }
                living.remove(unit);
            }
            return null;
        }

        private void removeIfDead(Unit unit) {
            if (unit != null && !unit.isAlive()) {
                living.remove(unit);
            }
        }

        private boolean prepareNextRound() {
            int previousCount = fighters.size();
            fighters.removeIf(fighter -> {
                removeIfDead(fighter.unit);
                return !living.contains(fighter.unit);
            });
            boolean changed = fighters.size() != previousCount;
            boolean attackChanged = false;
            for (Fighter fighter : fighters) {
                attackChanged |= fighter.attack != fighter.unit.getBaseAttack();
                changed |= fighter.updateState();
            }
            // Removing a fallen unit preserves the order of the survivors.
            if (attackChanged) {
                fighters.sort(TURN_ORDER);
            }
            return changed;
        }
    }

    private static final class Fighter {
        private final Unit unit;
        private final int initialPosition;
        private int attack;
        private int health;
        private int x;
        private int y;

        private Fighter(Unit unit, int initialPosition) {
            this.unit = unit;
            this.initialPosition = initialPosition;
            updateState();
        }

        private boolean updateState() {
            int currentAttack = unit.getBaseAttack();
            int currentHealth = unit.getHealth();
            int currentX = unit.getxCoordinate();
            int currentY = unit.getyCoordinate();
            boolean changed = currentAttack != attack || currentHealth != health || currentX != x || currentY != y;
            attack = currentAttack;
            health = currentHealth;
            x = currentX;
            y = currentY;
            return changed;
        }
    }
}
