package local.plaincraftchunkyautogen;

final class HugeTreeRegionPrewarmer$Track {
   private int regionX;
   private int regionZ;
   private int directionX;
   private int directionZ;
   private int confidence;
   private boolean initialized;

   private HugeTreeRegionPrewarmer$Track() {
   }

   private synchronized HugeTreeRegionPrewarmer$Direction update(int var1, int var2) {
      if (!this.initialized) {
         this.initialized = true;
         this.regionX = var1;
         this.regionZ = var2;
         return HugeTreeRegionPrewarmer$Direction.NONE;
      } else {
         int var3 = Integer.compare(var1, this.regionX);
         int var4 = Integer.compare(var2, this.regionZ);
         if (var1 == this.regionX && var2 == this.regionZ) {
            return HugeTreeRegionPrewarmer$Direction.NONE;
         } else {
            this.regionX = var1;
            this.regionZ = var2;
            if (var3 == this.directionX && var4 == this.directionZ) {
               this.confidence++;
            } else {
               this.directionX = var3;
               this.directionZ = var4;
               this.confidence = 1;
            }

            return this.confidence >= 2 ? new HugeTreeRegionPrewarmer$Direction(var3, var4) : HugeTreeRegionPrewarmer$Direction.NONE;
         }
      }
   }
}
