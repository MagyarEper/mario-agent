import java.util.Random;
import game.mario.Direction;
import game.mario.MarioGame;
import game.mario.MarioPlayer;
import game.mario.utils.MarioState;

public class SamplePlayer extends MarioPlayer {
    int RIGHT = MarioGame.RIGHT;
    int UP    = MarioGame.UP;
    int LEFT  = MarioGame.LEFT;
    int jumpCooldown = 0;
    
    boolean justDodged = false;
    
    int isRetreating = 0;
    boolean pendingJump = false;



    public SamplePlayer(int color, Random random, MarioState state) {
        super(color, random, state);
    }

        @Override
        public Direction getDirection(long remainingTime) {
            int my = (int) state.mario.i;
            int mx = (int) state.mario.j;

            Direction coinAction = findCollectible(my, mx);
                if (coinAction != null) { state.apply(coinAction); return coinAction; }
            boolean isInAir = state.isInAir;
            
            

            if (isRetreating > 0){
                isRetreating--;
                Direction action = new Direction(LEFT);
                state.apply(action);
                return action;
            }

            if (pendingJump){
                pendingJump = false;
                Direction action = new Direction(UP);
                state.apply(action);
                return action;
            }

            if (canJump(my) && state.map[my - 4][mx] == MarioGame.COIN || canJump(my) && state.map[my - 4][mx] == MarioGame.SURPRISE ){
                Direction action = new Direction(UP);
                state.apply(action);
                return action;
            }

            if (canJump(my) && justDodged) {
                justDodged = false;
                jumpCooldown = 1;   
                Direction action = new Direction(UP);
                return action;
            }
            if (isInAir) {
                boolean rightHole = state.map[12][mx + 4] == MarioGame.EMPTY;
                boolean leftHole = state.map[12][mx - 4] == MarioGame.EMPTY;

                if (rightHole && !justDodged) {
                    justDodged = true;
                    Direction action = new Direction(LEFT);
                    state.apply(action);
                    return action;
                }
                if (leftHole && !justDodged) {
                    justDodged = true;
                    Direction action = new Direction(RIGHT);
                    state.apply(action);
                    return action;
                }
            }
            /* Akadályok átugrása, ha nem az ugrás volt az előző akció */
            if (jumpCooldown == 0 && (state.map[my][mx + 1] == MarioGame.WALL || state.map[my][mx + 1] == MarioGame.PIPE)){
                for (int i = 1; i <= 4; i++){
                    if (state.map[my - i][mx] == MarioGame.WALL){
                        /* Ha az akadály túl magas, hátráljon */
                        isRetreating += 2;
                        pendingJump = true;
                        Direction action = new Direction(LEFT);
                        state.apply(action);
                        return action;
                }
            }
                jumpCooldown += 1;
                Direction action = new Direction(UP);
                state.apply(action);
                return action;
            }
            /* Ha a közvetlen Mario előtt lévő mező üres, ugrás. */
            if (jumpCooldown == 0 && state.map[my + 1][mx + 1] == MarioGame.EMPTY) {
                jumpCooldown += 1;
                Direction action = new Direction(UP);
                state.apply(action);
                return action;
            }

            /* Ha Mario lába előtt talaj van, vagy elég magasan van ahhoz hogy ne gödörbe essen akkor haladjon jobbra */
            if (state.map[my +1 ][mx + 1] == MarioGame.WALL | my < 11){
                jumpCooldown = 0;
                Direction action = new Direction(RIGHT);
                state.apply(action);
                return action;
            }

            jumpCooldown = 0;
            return null;
        }

        public boolean canJump(int my){
        if (my - 4 < 0){
            return false;
            }
            else{ return true;}
        }
        private boolean inBounds(int r, int c) {
            if (r < 0) return false;
            if (r >= state.map.length -1) return false;
            if (c < 0) return false;
            if (c >= state.map[r - 1].length -1) return false;
            return true;
}


    private Direction findCollectible(int my, int mx) {
        int searchRadius = 10;
        for (int r = my - searchRadius; r <= my + searchRadius; r++) {
            for (int c = mx - searchRadius; c <= mx + searchRadius; c++) {
                if (inBounds(r, c)) {
                    if (state.map[r][c] == MarioGame.COIN || state.map[r][c] == MarioGame.SURPRISE) {
                        if (c < mx) {
                            return new Direction(LEFT);
                        } else if (c > mx) {
                            return new Direction(RIGHT);
                        } else if (r < my && canJump(my)) {
                            return new Direction(UP);
                        }
                    }
                }
            }
        }
        return null;
    }
}