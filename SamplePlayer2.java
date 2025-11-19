import java.util.Random;
import game.mario.Direction;
import game.mario.MarioGame;
import game.mario.MarioPlayer;
import game.mario.utils.MarioState;

public class SamplePlayer2 extends MarioPlayer {
    int RIGHT = MarioGame.RIGHT;
    int UP    = MarioGame.UP;
    int LEFT  = MarioGame.LEFT;

    // Config
    private static final int MAX_PIT_WIDTH = 2;   // only jump for pits <= this width
    private static final int STUCK_LIMIT = 6;     // ticks on same tile before recovery
    private static final int JUMP_COOLDOWN_TICKS = 3;

    // State
    int jumpCooldown = 0;
    boolean justDodged = false;
    int retreatSteps = 0;
    boolean pendingJump = false;

    // stuck-detection
    int lastMy = -1, lastMx = -1;
    int samePosTicks = 0;

    public SamplePlayer2(int color, Random random, MarioState state) {
        super(color, random, state);
    }

    @Override
    public Direction getDirection(long remainingTime) {
        int my = (int) state.mario.i;
        int mx = (int) state.mario.j;
        boolean isInAir = state.isInAir;

        // cooldown tick
        if (jumpCooldown > 0) jumpCooldown--;

        // simple stuck detection
        if (my == lastMy && mx == lastMx) {
            samePosTicks++;
        } else {
            samePosTicks = 0;
            lastMy = my;
            lastMx = mx;
        }

        // 0) Try collectible action first (keeps your pseudocode behavior)
        Direction coinAction = actionTowardsNearestCollectible(my, mx);
        if (coinAction != null) {
            state.apply(coinAction);
            return coinAction;
        }

        // 1) Continue retreating (LEFT) if we are in a retreat sequence
        if (retreatSteps > 0) {
            // only retreat if the left cell is free; otherwise cancel retreat
            if (inBounds(my, mx - 1) && isEmpty(my, mx - 1)) {
                retreatSteps--;
                Direction a = new Direction(LEFT);
                state.apply(a);
                return a;
            } else {
                // can't retreat safely -> cancel and try jump if pending
                retreatSteps = 0;
            }
        }

        // 2) After finishing retreat, do pending jump if possible
        if (pendingJump) {
            pendingJump = false;
            if (canJump(my) && jumpCooldown == 0) {
                jumpCooldown = JUMP_COOLDOWN_TICKS;
                Direction a = new Direction(UP);
                state.apply(a);
                return a;
            }
        }

        // 3) justDodged (in-air dodge) follow-up jump
        if (canJump(my) && justDodged) {
            justDodged = false;
            jumpCooldown = JUMP_COOLDOWN_TICKS;
            Direction a = new Direction(UP);
            state.apply(a);
            return a;
        }

        // 4) in-air hole dodge (keeps your hole-check behavior but guarded)
        if (isInAir) {
            boolean rightHole = inBounds(12, mx + 4) && isEmpty(12, mx + 4);
            boolean leftHole  = inBounds(12, mx - 4) && isEmpty(12, mx - 4);

            if (rightHole && !justDodged) {
                justDodged = true;
                Direction a = new Direction(LEFT);
                state.apply(a);
                return a;
            }
            if (leftHole && !justDodged) {
                justDodged = true;
                Direction a = new Direction(RIGHT);
                state.apply(a);
                return a;
            }
        }

        // 5) Obstacle-in-front + "something above the front cell" (check up to 4 tiles above front cell)
        if (inBounds(my, mx + 1) && isSolid(my, mx + 1)) {
            boolean anyAboveFront = false;
            for (int k = 1; k <= 4; k++) {
                int r = my - k;
                int c = mx + 1;
                if (!inBounds(r, c)) continue;
                if (!isEmpty(r, c)) {
                    anyAboveFront = true;
                    break;
                }
            }
            if (anyAboveFront) {
                // ensure left cell is free before retreating
                if (inBounds(my, mx - 1) && isEmpty(my, mx - 1)) {
                    // start a 2-step retreat then jump
                    retreatSteps = 2;
                    pendingJump = true;
                    // perform immediate first retreat step
                    retreatSteps--;
                    Direction a = new Direction(LEFT);
                    state.apply(a);
                    return a;
                } else {
                    // can't retreat -> try to jump over if small and safe
                    if (jumpCooldown == 0 && canJump(my) && isSafeToJumpOver(my,mx)) {
                        jumpCooldown = JUMP_COOLDOWN_TICKS;
                        Direction a = new Direction(UP);
                        state.apply(a);
                        return a;
                    }
                }
            } else {
                // if front is block but nothing above front, try normal jump if small obstacle
                if (jumpCooldown == 0 && canJump(my) && isSafeToJumpOver(my,mx)) {
                    jumpCooldown = JUMP_COOLDOWN_TICKS;
                    Direction a = new Direction(UP);
                    state.apply(a);
                    return a;
                }
            }
        }

        // 6) If immediate cell ahead is empty (small pit) -> consider jumping only if pit is small
        if (inBounds(my + 1, mx + 1) && isEmpty(my + 1, mx + 1)) {
            int pit = pitWidthAhead(my, mx);
            if (pit <= MAX_PIT_WIDTH && jumpCooldown == 0 && canJump(my)) {
                jumpCooldown = JUMP_COOLDOWN_TICKS;
                Direction a = new Direction(UP);
                state.apply(a);
                return a;
            } else {
                // pit too large — try to avoid falling: if able, retreat; else move right cautiously
                if (inBounds(my, mx - 1) && isEmpty(my, mx - 1)) {
                    Direction a = new Direction(LEFT);
                    state.apply(a);
                    return a;
                }
            }
        }

        // 7) Normal forward movement if ground ahead or we're high enough
        boolean groundAhead = inBounds(my + 1, mx + 1) && isSolid(my + 1, mx + 1);
        if (groundAhead || my < 11) {
            // if we're stuck for many ticks, try a recovery: small jump if possible
            if (samePosTicks >= STUCK_LIMIT) {
                samePosTicks = 0;
                if (canJump(my) && jumpCooldown == 0) {
                    jumpCooldown = JUMP_COOLDOWN_TICKS;
                    Direction a = new Direction(UP);
                    state.apply(a);
                    return a;
                } else if (inBounds(my, mx - 1) && isEmpty(my, mx - 1)) {
                    Direction a = new Direction(LEFT);
                    state.apply(a);
                    return a;
                }
            }

            jumpCooldown = 0;
            Direction a = new Direction(RIGHT);
            state.apply(a);
            return a;
        }

        // fallback: if stuck try simple recovery else do nothing
        if (samePosTicks >= STUCK_LIMIT) {
            samePosTicks = 0;
            if (canJump(my) && jumpCooldown == 0) {
                jumpCooldown = JUMP_COOLDOWN_TICKS;
                Direction a = new Direction(UP);
                state.apply(a);
                return a;
            } else if (inBounds(my, mx - 1) && isEmpty(my, mx - 1)) {
                Direction a = new Direction(LEFT);
                state.apply(a);
                return a;
            }
        }

        return null;
    }

    // ---------- Helpers ----------

    // safe bounds check that works with ragged rows
    private boolean inBounds(int r, int c) {
        if (r < 0) return false;
        if (r >= state.map.length) return false;
        if (state.map[r] == null) return false;
        if (c < 0) return false;
        if (c >= state.map[r].length) return false;
        return true;
    }

    private boolean isEmpty(int r, int c) {
        return inBounds(r, c) && state.map[r][c] == MarioGame.EMPTY;
    }

    private boolean isSolid(int r, int c) {
        if (!inBounds(r, c)) return false;
        int t = state.map[r][c];
        return t == MarioGame.WALL || t == MarioGame.PIPE;
    }

    // count contiguous empty tiles ahead at row (my+1) starting from mx+1
    private int pitWidthAhead(int my, int mx) {
        int width = 0;
        int r = my + 1;
        int c = mx + 1;
        while (inBounds(r, c) && isEmpty(r, c) && width <= 20) { // safety cap
            width++;
            c++;
        }
        return width;
    }

    // Rough check: is it reasonable to jump over the block ahead?
    // We consider jump "safe" if the landing tile (one or two to the right) is solid or not empty.
    private boolean isSafeToJumpOver(int my, int mx) {
        // check landing at mx+2 or mx+3 (conservative)
        if (inBounds(my + 1, mx + 2) && isSolid(my + 1, mx + 2)) return true;
        if (inBounds(my + 1, mx + 3) && isSolid(my + 1, mx + 3)) return true;
        // if not solid, prefer not to risk it
        return false;
    }

    // Your collectible seeker (keeps your pseudocode logic, safe)
    private Direction actionTowardsNearestCollectible(int my, int mx) {
        java.util.List<int[]> collectibles = new java.util.ArrayList<>();
        for (int r = 0; r < state.map.length; r++) {
            if (state.map[r] == null) continue;
            for (int c = 0; c < state.map[r].length; c++) {
                int tile = state.map[r][c];
                if (tile == MarioGame.COIN || tile == MarioGame.SURPRISE) {
                    collectibles.add(new int[] { r, c });
                }
            }
        }

        int[] bestTarget = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int[] t : collectibles) {
            int tr = t[0], tc = t[1];
            if (!inBounds(tr, tc)) continue;
            int dist = Math.abs(tr - my) + Math.abs(tc - mx);
            if (dist < bestDistance) {
                bestDistance = dist;
                bestTarget = new int[] { tr, tc };
            }
        }

        if (bestTarget == null) return null;
        int targetRow = bestTarget[0];
        int targetCol = bestTarget[1];

        // If target is above and we can jump, prefer jump.
        if (targetRow < my && canJump(my)) return new Direction(UP);

        if (targetCol > mx) return new Direction(RIGHT);
        if (targetCol < mx) return new Direction(LEFT);
        return null;
    }

    // your canJump check (keeps original semantics)
    public boolean canJump(int my) {
        return (my - 4) >= 0;
    }
}