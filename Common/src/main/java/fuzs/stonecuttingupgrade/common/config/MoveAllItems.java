package fuzs.stonecuttingupgrade.common.config;

import net.minecraft.client.input.InputWithModifiers;

import java.util.function.Predicate;

public enum MoveAllItems implements Predicate<InputWithModifiers> {
    NEVER {
        @Override
        public boolean test(InputWithModifiers input) {
            return false;
        }
    },
    HOLDING_SHIFT {
        @Override
        public boolean test(InputWithModifiers input) {
            return input.hasShiftDown();
        }
    },
    ALWAYS {
        @Override
        public boolean test(InputWithModifiers input) {
            return true;
        }
    };
}
