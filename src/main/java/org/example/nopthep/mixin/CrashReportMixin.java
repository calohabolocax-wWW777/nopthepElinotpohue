package org.example.nopthep.mixin;

import net.minecraft.util.crash.CrashReport;
import org.example.nopthep.CompanionCrashGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrashReport.class)
public class CrashReportMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void nopthep$captureCrash(String message, Throwable cause, CallbackInfo ci) {
		CompanionCrashGuard.capture(cause, message);
	}
}
