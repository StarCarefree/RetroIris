package cn.star.retroiris.sodium.sort;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;

import java.util.ArrayDeque;

// 使用线程局部栈保存当前 Pass 的相机 Section 坐标，保障阴影 Pass 与重入场景安全
public final class SortCameraContext {
    private static final ThreadLocal<ArrayDeque<SectionPos>> CAMERA_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

    private SortCameraContext() {
    }

    public static void pushCamera(Camera camera) {
        if (camera != null) {
            CAMERA_STACK.get().push(SectionPos.of(camera.getBlockPosition()));
        }
    }

    public static void popCamera() {
        ArrayDeque<SectionPos> stack = CAMERA_STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
    }

    public static SectionPos currentCameraSection() {
        ArrayDeque<SectionPos> stack = CAMERA_STACK.get();
        if (!stack.isEmpty()) {
            return stack.peek();
        }
        Camera mainCamera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return SectionPos.of(mainCamera.getBlockPosition());
    }
}
