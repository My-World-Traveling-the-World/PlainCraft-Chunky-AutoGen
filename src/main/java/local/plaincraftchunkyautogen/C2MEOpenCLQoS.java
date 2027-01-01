package local.plaincraftchunkyautogen;

/** 每个 OpenCL 设备持有独立的队列容量，借用操作由 C2ME 的设备锁串行化。 */
public final class C2MEOpenCLQoS {
   private int capacity;

   public int filterAvailablePermits(int available) {
      // 第一次借用在扣减前读到设备的实际容量，包含驱动兼容折减。
      // 本轮启动期间 AutoTune 写到磁盘的数值供下次启动使用。
      capacity = Math.max(capacity, available);
      if (AdaptiveChunkController.hasActiveTasks()) {
         DynamicPipelineWindow.observeOpenClPermits(available, capacity);
      }
      return AdaptiveChunkController.filterOpenClAvailablePermits(available, capacity);
   }
}
