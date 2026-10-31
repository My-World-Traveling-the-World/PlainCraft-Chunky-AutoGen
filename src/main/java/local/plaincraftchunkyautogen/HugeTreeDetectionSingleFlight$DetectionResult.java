package local.plaincraftchunkyautogen;

public final class HugeTreeDetectionSingleFlight$DetectionResult {
   private static final HugeTreeDetectionSingleFlight$DetectionResult REJECTED = new HugeTreeDetectionSingleFlight$DetectionResult(
      false, "", "", "", null, new int[0], 0, 0
   );
   private final boolean accepted;
   private final String id;
   private final String location;
   private final String settings;
   private final Object center;
   private final int[] rotationMirrored;
   private final int deadTreeLevel;
   private final int fallenDirection;

   private HugeTreeDetectionSingleFlight$DetectionResult(boolean var1, String var2, String var3, String var4, Object var5, int[] var6, int var7, int var8) {
      this.accepted = var1;
      this.id = var2;
      this.location = var3;
      this.settings = var4;
      this.center = var5;
      this.rotationMirrored = (int[])var6.clone();
      this.deadTreeLevel = var7;
      this.fallenDirection = var8;
   }

   private static HugeTreeDetectionSingleFlight$DetectionResult accepted(String var0, String var1, String var2, Object var3, int[] var4, int var5, int var6) {
      return new HugeTreeDetectionSingleFlight$DetectionResult(true, var0, var1, var2, var3, var4, var5, var6);
   }

   public boolean accepted() {
      return this.accepted;
   }
}
