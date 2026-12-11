package dev.bloom.autoterms.terminal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class TerminalSolve {

    public record Click(int slot, ContainerInput input, int button) {

        public static Click forward(int slot) {
            return new Click(slot, ContainerInput.CLONE, 0);
        }

        static Click reverse(int slot) {
            return new Click(slot, ContainerInput.PICKUP, 1);
        }
    }

    private static final List<Item> RUBIX_CYCLE = List.of(
            Items.STAINED_GLASS_PANE.red(),
            Items.STAINED_GLASS_PANE.orange(),
            Items.STAINED_GLASS_PANE.yellow(),
            Items.STAINED_GLASS_PANE.green(),
            Items.STAINED_GLASS_PANE.blue());

    private static final Map<String, String> COLOR_ALIASES = new LinkedHashMap<>();

    static {
        COLOR_ALIASES.put("light gray", "silver");
        COLOR_ALIASES.put("wool", "white");
        COLOR_ALIASES.put("bone", "white");
        COLOR_ALIASES.put("ink", "black");
        COLOR_ALIASES.put("lapis", "blue");
        COLOR_ALIASES.put("cocoa", "brown");
        COLOR_ALIASES.put("dandelion", "yellow");
        COLOR_ALIASES.put("rose", "red");
        COLOR_ALIASES.put("poppy", "red");
        COLOR_ALIASES.put("cactus", "green");
    }

    private TerminalSolve() {}

    public static List<Click> solve(TerminalType type, ItemStack[] board, String capture, Set<Integer> pending) {
        return solve(type, board, capture, pending, -1);
    }

    public static List<Click> solve(
            TerminalType type, ItemStack[] board, String capture, Set<Integer> pending, int rubixTarget) {
        if (type == null || board == null) {
            return List.of();
        }
        return switch (type) {
            case NUMBERS -> numbers(board, pending);
            case PANES -> panes(board, pending);
            case RUBIX -> rubix(board, pending, rubixTarget);
            case STARTS_WITH -> startsWith(board, capture, pending);
            case SELECT_ALL -> selectAll(board, capture, pending);
            case MELODY -> List.of();
        };
    }

    private static List<Click> numbers(ItemStack[] board, Set<Integer> pending) {
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < board.length; slot++) {
            if (isRed(board[slot]) && !isPending(pending, slot)) {
                slots.add(slot);
            }
        }
        slots.sort((a, b) -> Integer.compare(board[a].getCount(), board[b].getCount()));
        return clicks(slots);
    }

    private static List<Click> panes(ItemStack[] board, Set<Integer> pending) {
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < board.length; slot++) {
            if (isRed(board[slot]) && !isPending(pending, slot)) {
                slots.add(slot);
            }
        }
        Collections.shuffle(slots);
        return clicks(slots);
    }

    private static List<Click> rubix(ItemStack[] board, Set<Integer> pending, int fixedTarget) {
        List<Integer> slots = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (int slot = 0; slot < board.length; slot++) {
            ItemStack stack = board[slot];
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int color = RUBIX_CYCLE.indexOf(stack.getItem());
            if (color >= 0) {
                slots.add(slot);
                colors.add(color);
            }
        }
        if (slots.isEmpty()) {
            return List.of();
        }

        int size = RUBIX_CYCLE.size();
        int best = fixedTarget >= 0 && fixedTarget < size ? fixedTarget : cheapestTarget(colors, size);

        List<Click> solution = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            int slot = slots.get(i);
            if (isPending(pending, slot)) {
                continue;
            }
            int color = colors.get(i);
            int clockwise = forwardSteps(color, best, size);
            int counter = forwardSteps(best, color, size);
            if (clockwise <= counter) {
                for (int step = 0; step < clockwise; step++) {
                    solution.add(Click.forward(slot));
                }
            } else {
                for (int step = 0; step < counter; step++) {
                    solution.add(Click.reverse(slot));
                }
            }
        }
        return solution;
    }

    public static int rubixTarget(ItemStack[] board) {
        List<Integer> colors = new ArrayList<>();
        for (ItemStack stack : board) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int color = RUBIX_CYCLE.indexOf(stack.getItem());
            if (color >= 0) {
                colors.add(color);
            }
        }
        return colors.isEmpty() ? -1 : cheapestTarget(colors, RUBIX_CYCLE.size());
    }

    private static int cheapestTarget(List<Integer> colors, int size) {
        int best = 0;
        int bestCost = Integer.MAX_VALUE;
        for (int target = 0; target < size; target++) {
            int cost = 0;
            for (int color : colors) {
                cost += Math.min(forwardSteps(color, target, size), forwardSteps(target, color, size));
            }
            if (cost < bestCost) {
                bestCost = cost;
                best = target;
            }
        }
        return best;
    }

    private static int forwardSteps(int from, int to, int size) {
        return ((to - from) % size + size) % size;
    }

    private static List<Click> startsWith(ItemStack[] board, String letter, Set<Integer> pending) {
        if (letter == null || letter.isEmpty()) {
            return List.of();
        }
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < board.length; slot++) {
            String name = plainName(board[slot]);
            if (name != null && name.startsWith(letter) && !done(board[slot], pending, slot)) {
                slots.add(slot);
            }
        }
        Collections.shuffle(slots);
        return clicks(slots);
    }

    private static List<Click> selectAll(ItemStack[] board, String color, Set<Integer> pending) {
        if (color == null || color.isEmpty()) {
            return List.of();
        }
        String wanted = alias(color);
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < board.length; slot++) {
            String name = plainName(board[slot]);
            if (name != null && alias(name).startsWith(wanted) && !done(board[slot], pending, slot)) {
                slots.add(slot);
            }
        }
        Collections.shuffle(slots);
        return clicks(slots);
    }

    public static int[] melody(ItemStack[] board, boolean skipEdges) {
        if (board == null || board.length < 54) {
            return new int[0];
        }
        int cursor = columnOf(board, 0, Items.STAINED_GLASS_PANE.magenta());
        int row = activeRow(board);
        if (cursor < 0 || row < 0) {
            return new int[0];
        }
        int target = columnOf(board, row, Items.STAINED_GLASS_PANE.lime());
        if (target < 0 || target != cursor) {
            return new int[0];
        }

        int last = lastRow(board, row);
        boolean edge = cursor == 1 || cursor == 5;
        if (!skipEdges || !edge || row == last || (row == 1 && cursor == 1)) {
            return new int[] {index(row, 7)};
        }
        int[] burst = new int[last + 1 - row];
        for (int i = 0; i < burst.length; i++) {
            burst[i] = index(row + i, 7);
        }
        return burst;
    }

    public static int remaining(TerminalType type, ItemStack[] board, String capture, int rubixTarget) {
        if (type != TerminalType.MELODY) {
            return type == null || board == null
                    ? -1
                    : solve(type, board, capture, Set.of(), rubixTarget).size();
        }
        if (board == null || board.length < 54) {
            return -1;
        }
        int row = activeRow(board);
        return row < 0 ? -1 : lastRow(board, row) + 1 - row;
    }

    private static int lastRow(ItemStack[] board, int live) {
        for (int row = 4; row > live; row--) {
            ItemStack stack = board[index(row, 7)];
            if (stack != null
                    && (stack.getItem() == Items.DYED_TERRACOTTA.red()
                            || stack.getItem() == Items.DYED_TERRACOTTA.lime())) {
                return row;
            }
        }
        return live;
    }

    private static int activeRow(ItemStack[] board) {
        for (int row = 4; row >= 1; row--) {
            ItemStack stack = board[index(row, 7)];
            if (stack != null && stack.getItem() == Items.DYED_TERRACOTTA.lime()) {
                return row;
            }
        }
        return -1;
    }

    private static int columnOf(ItemStack[] board, int row, Item item) {
        for (int column = 1; column <= 5; column++) {
            ItemStack stack = board[index(row, column)];
            if (stack != null && stack.getItem() == item) {
                return column;
            }
        }
        return -1;
    }

    public static int index(int row, int column) {
        return row * 9 + column;
    }

    private static List<Click> clicks(List<Integer> slots) {
        List<Click> solution = new ArrayList<>(slots.size());
        for (int slot : slots) {
            solution.add(Click.forward(slot));
        }
        return solution;
    }

    private static boolean isRed(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() == Items.STAINED_GLASS_PANE.red();
    }

    private static boolean done(ItemStack stack, Set<Integer> pending, int slot) {
        return stack.hasFoil() || isPending(pending, slot);
    }

    private static boolean isPending(Set<Integer> pending, int slot) {
        return pending != null && pending.contains(slot);
    }

    private static String plainName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return TerminalType.strip(stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
    }

    static String alias(String name) {
        for (Map.Entry<String, String> entry : COLOR_ALIASES.entrySet()) {
            if (name.startsWith(entry.getKey())) {
                return entry.getValue() + name.substring(entry.getKey().length());
            }
        }
        return name;
    }
}
