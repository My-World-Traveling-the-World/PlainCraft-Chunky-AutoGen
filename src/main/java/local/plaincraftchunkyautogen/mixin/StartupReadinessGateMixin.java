package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.StartupReadinessGate;
import local.plaincraftchunkyautogen.StartupTaskScheduleState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.popcraft.chunky.Chunky;
import org.popcraft.chunky.ChunkyProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class StartupReadinessGateMixin {
   @Shadow
   private long ticksSinceStart;
   @Shadow
   private long nextRunTick;
   @Shadow
   private boolean startupTaskPending;
   @Unique
   private boolean plaincraft$existingTaskWarningLogged;
   @Unique
   private boolean plaincraft$taskInspectionWarningLogged;
   @Unique
   private boolean plaincraft$steadySuppressionLogged;
   @Unique
   private boolean plaincraft$playerInspectionWarningLogged;

   @Inject(
      method = {"onEndServerTick"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void plaincraft$waitForStartupReadiness(MinecraftServer var1, CallbackInfo var2) {
      if (!this.startupTaskPending) {
         StartupReadinessGate.shouldDelay(false, false);
      } else {
         this.plaincraft$steadySuppressionLogged = false;
         boolean var3 = this.plaincraft$hasPlayer(var1);
         if (StartupReadinessGate.shouldDelay(true, var3)) {
            var2.cancel();
         } else {
            if (var3) {
               this.nextRunTick = this.ticksSinceStart + 1L;
            }
         }
      }
   }

   @Unique
   private boolean plaincraft$hasPlayer(MinecraftServer var1) {
      try {
         boolean var2 = var1 != null && var1.getPlayerList() != null && !var1.getPlayerList().getPlayers().isEmpty();
         this.plaincraft$playerInspectionWarningLogged = false;
         return var2;
      } catch (Throwable var3) {
         if (!this.plaincraft$playerInspectionWarningLogged) {
            this.plaincraft$playerInspectionWarningLogged = true;
            System.err.println("[PlainCraft Chunky AutoGen] Could not inspect online players; startup wall-clock timer remains paused: " + var3);
         }

         return false;
      }
   }

   @Inject(
      method = {"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 1
   )
   private void plaincraft$preserveExistingChunkyTask(
      MinecraftServer var1, ServerLevel var2, String var3, double var4, double var6, String var8, int var9, int var10, CallbackInfo var11
   ) {
      if ("steady".equals(var8) && !this.startupTaskPending) {
         if (!this.plaincraft$steadySuppressionLogged) {
            this.plaincraft$steadySuppressionLogged = true;
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Startup Chunky is already complete; automatic steady Chunky scheduling is disabled. Manual /chunky commands and normal player chunk loading remain available."
               );
         }

         var11.cancel();
      } else {
         boolean var12;
         boolean var13;
         try {
            Chunky var14 = ChunkyProvider.get();
            var12 = !var14.getGenerationTasks().isEmpty();
            var13 = !var12 && var14.getTaskLoader().loadTasks().stream().anyMatch(var0 -> !var0.isCancelled());
            this.plaincraft$taskInspectionWarningLogged = false;
         } catch (Throwable var15) {
            if (!this.plaincraft$taskInspectionWarningLogged) {
               this.plaincraft$taskInspectionWarningLogged = true;
               System.err
                  .println(
                     "[PlainCraft Chunky AutoGen] Could not verify Chunky task ownership; the requested task was skipped to avoid cancelling player work: "
                        + var15
                  );
            }

            var11.cancel();
            return;
         }

         if (!var12) {
            this.plaincraft$existingTaskWarningLogged = false;
            if (var13) {
               System.out.println("[PlainCraft Chunky AutoGen] Ignoring an inactive resumable Chunky task; the requested " + var8 + " task will replace it.");
            }
         } else {
            if ("startup".equals(var8)) {
               StartupTaskScheduleState.deferStartup(this);
            }

            if (!this.plaincraft$existingTaskWarningLogged) {
               this.plaincraft$existingTaskWarningLogged = true;
               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Existing Chunky task detected; requested phase="
                        + var8
                        + ", world="
                        + var3
                        + ", radiusBlocks="
                        + Math.max(1, var9) * 16
                        + " skipped without cancellation. active="
                        + var12
                        + ", resumable="
                        + var13
                        + "."
                  );
            }

            var11.cancel();
         }
      }
   }
}
