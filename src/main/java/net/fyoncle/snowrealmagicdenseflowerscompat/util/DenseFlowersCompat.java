package net.fyoncle.snowrealmagicdenseflowerscompat.util;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

public final class DenseFlowersCompat {

    private static final Logger LOGGER = LoggerFactory.getLogger("SnowRealMagicDenseFlowersCompat/DenseFlowersCompat");
    private static final MethodHandle GET_FLOWER_OFFSETS;
    private static final AtomicBoolean INVOKE_FAILED = new AtomicBoolean(false);

    static {
        MethodHandle offsets = null;
        try {
            Class<?> cls = Class.forName("tobinio.denseflowers.OffsetGenerator", false,
                    DenseFlowersCompat.class.getClassLoader());

            Class<?>[] expected = { BlockState.class, BlockView.class, BlockPos.class };
            Method found = null;

            for (Method m : cls.getMethods()) {
                if (!Modifier.isStatic(m.getModifiers()) || !m.getName().equals("getFlowerOffsets")) {
                    continue;
                }
                if (isCompatible(m, expected)) {
                    found = m;
                    break;
                }
                LOGGER.warn("Dense Flowers getFlowerOffsets candidate rejected, signature mismatch: {} -> {}",
                        Arrays.toString(m.getParameterTypes()), m.getReturnType().getName());
            }

            if (found != null) {
                offsets = MethodHandles.publicLookup().unreflect(found).asType(
                        MethodType.methodType(List.class, BlockState.class, BlockView.class, BlockPos.class));
            }
        } catch (Throwable t) {
            LOGGER.warn("Dense Flowers OffsetGenerator not usable.", t);
        }
        if (offsets == null) {
            LOGGER.warn(
                    "Dense Flowers getFlowerOffsets not found or incompatible; snowlogged flower density disabled.");
        }
        GET_FLOWER_OFFSETS = offsets;
    }

    private static boolean isCompatible(Method m, Class<?>[] expected) {
        Class<?>[] actual = m.getParameterTypes();
        if (actual.length != expected.length) {
            return false;
        }
        for (int i = 0; i < actual.length; i++) {
            if (!actual[i].isAssignableFrom(expected[i])) {
                return false;
            }
        }
        return List.class.isAssignableFrom(m.getReturnType());
    }

    private DenseFlowersCompat() {
    }

    public static boolean isFlower(Block block) {
        return block instanceof FlowerBlock;
    }

    @SuppressWarnings("unchecked")
    public static List<Vec3d> getFlowerOffsets(BlockState state, BlockView world, BlockPos pos) {
        if (GET_FLOWER_OFFSETS == null) {
            return Collections.emptyList();
        }
        try {
            return (List<Vec3d>) (List<?>) GET_FLOWER_OFFSETS.invokeExact(state, world, pos);
        } catch (Throwable t) {
            if (INVOKE_FAILED.compareAndSet(false, true)) {
                LOGGER.warn("Dense Flowers getFlowerOffsets threw; further failures suppressed.", t);
            }
            return Collections.emptyList();
        }
    }
}