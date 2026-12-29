package local.plaincraftchunkyautogen;

import java.util.Arrays;

/** Voxy 的摄取与保存可能在同一工作线程重入，各自按后进先出配对开始和结束。 */
final class VoxyJobTimer {
   // 下标 0 记录栈顶位置，每层存开始时间和本层取到的摄取序号，0 表示尚未出队。
   private static final int INITIAL_LENGTH = 9;
   private final ThreadLocal<long[]> starts = ThreadLocal.withInitial(() -> new long[INITIAL_LENGTH]);

   void start(long now) {
      long[] stack = starts.get();
      int top = (int) stack[0] + 2;
      if (top >= stack.length) {
         stack = Arrays.copyOf(stack, stack.length * 2);
         starts.set(stack);
      }
      stack[0] = top;
      stack[top - 1] = now;
      stack[top] = 0;
   }

   void claimed(long sequence) {
      long[] stack = starts.get();
      int top = (int) stack[0];
      if (top > 0) stack[top] = sequence;
   }

   long sequence() {
      long[] stack = starts.get();
      return stack[(int) stack[0]];
   }

   long discard() {
      long[] stack = starts.get();
      int top = pop(stack);
      return stack[top];
   }

   /** 缺少对应的开始回调时跳过耗时采样，调度器仍照常完成交付。 */
   long finish(long now) {
      long[] stack = starts.get();
      int top = pop(stack);
      return top == 0 ? -1L : now - stack[top - 1];
   }

   private int pop(long[] stack) {
      int top = (int) stack[0];
      if (top == 0) return 0;
      stack[0] = top - 2;
      if (top == 2 && stack.length > INITIAL_LENGTH) starts.remove();
      return top;
   }
}
