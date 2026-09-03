package net.minecraft;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import local.plaincraftchunkyautogen.SurfaceBiomeRulePlan;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import net.minecraft.block.BlockState;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.surfacebuilder.MaterialRules;

public final class PlainCraftBiomeFilteredSequenceRule implements MaterialRules.BlockStateRule {
	private static final int TELEMETRY_SAMPLE_MASK = 65535;
	private static final ThreadLocal<ContextBiomeSupplier> CONTEXT_BIOME_SUPPLIER = ThreadLocal.withInitial(ContextBiomeSupplier::new);
	private static volatile Field biomeSupplierField;
	private final List<MaterialRules.BlockStateRule> sourceRules;
	private final SurfaceBiomeRulePlan plan;
	private final Supplier<RegistryEntry<Biome>> biomeSupplier;
	private RegistryEntry<Biome> lastBiome;
	private int[] lastCandidates;
	private MaterialRules.BlockStateRule lastSingleCandidate;
	private int telemetrySampleCounter;

	private PlainCraftBiomeFilteredSequenceRule(List<MaterialRules.BlockStateRule> list, SurfaceBiomeRulePlan surfaceBiomeRulePlan, Supplier<RegistryEntry<Biome>> supplier) {
		this.sourceRules = list;
		this.plan = surfaceBiomeRulePlan;
		this.biomeSupplier = supplier;
	}

	public static Object create(List<?> list, SurfaceBiomeRulePlan surfaceBiomeRulePlan, Object object) {
		try {
			ContextBiomeSupplier contextBiomeSupplier = CONTEXT_BIOME_SUPPLIER.get();
			Supplier<RegistryEntry<Biome>> supplier = contextBiomeSupplier.supplier;
			if (contextBiomeSupplier.context != object || supplier == null) {
				supplier = (Supplier<RegistryEntry<Biome>>) PlainCraftBiomeFilteredSequenceRule.biomeSupplierField(object).get(object);
				contextBiomeSupplier.context = object;
				contextBiomeSupplier.supplier = supplier;
			}
			return new PlainCraftBiomeFilteredSequenceRule(list, surfaceBiomeRulePlan, supplier);
		} catch (ReflectiveOperationException | RuntimeException exception) {
			SurfaceRuleCompileOptimizerTelemetry.onFactoryFailure();
			return null;
		}
	}

	private static Field biomeSupplierField(Object object) throws NoSuchFieldException {
		Field field = biomeSupplierField;
		if (field != null && field.getDeclaringClass().isInstance(object)) {
			return field;
		}
		Class<PlainCraftBiomeFilteredSequenceRule> clazz = PlainCraftBiomeFilteredSequenceRule.class;
		synchronized (PlainCraftBiomeFilteredSequenceRule.class) {
			field = biomeSupplierField;
			if (field == null || !field.getDeclaringClass().isInstance(object)) {
				biomeSupplierField = field = PlainCraftBiomeFilteredSequenceRule.field(object.getClass(), "field_35614");
			}
			return field;
		}
	}

	private static Field field(Class<?> clazz, String string) throws NoSuchFieldException {
		for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
			try {
				Field field = clazz2.getDeclaredField(string);
				field.setAccessible(true);
				return field;
			} catch (NoSuchFieldException noSuchFieldException) {
				continue;
			}
		}
		throw new NoSuchFieldException(string);
	}

	@Override
	public BlockState tryApply(int n, int n2, int n3) {
		boolean bl;
		int n4;
		this.telemetrySampleCounter = n4 = this.telemetrySampleCounter + 1 & 0xFFFF;
		boolean bl2 = n4 == 0;
		long l = bl2 ? System.nanoTime() : 0L;
		RegistryEntry<Biome> registryEntry = this.biomeSupplier.get();
		long l2 = bl2 ? System.nanoTime() : 0L;
		int[] nArray = this.lastCandidates;
		boolean bl3 = bl = registryEntry != this.lastBiome || nArray == null;
		if (bl) {
			this.lastCandidates = nArray = this.plan.candidates(registryEntry);
			this.lastBiome = registryEntry;
			this.lastSingleCandidate = nArray.length == 1 ? this.sourceRules.get(nArray[0]) : null;
		}
		long l3 = bl2 ? System.nanoTime() : 0L;
		int n5 = 0;
		MaterialRules.BlockStateRule blockStateRule = this.lastSingleCandidate;
		if (blockStateRule != null) {
			BlockState blockState = blockStateRule.tryApply(n, n2, n3);
			if (bl2) {
				SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(l2 - l, l3 - l2, System.nanoTime() - l3, bl, 1, 1, blockState != null, true);
			}
			return blockState;
		}
		for (int n6 : nArray) {
			++n5;
			BlockState blockState = this.sourceRules.get(n6).tryApply(n, n2, n3);
			if (blockState == null) continue;
			if (bl2) {
				SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(l2 - l, l3 - l2, System.nanoTime() - l3, bl, nArray.length, n5, true, false);
			}
			return blockState;
		}
		if (bl2) {
			SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(l2 - l, l3 - l2, System.nanoTime() - l3, bl, nArray.length, n5, false, false);
		}
		return null;
	}

	private static final class ContextBiomeSupplier {
		private Object context;
		private Supplier<RegistryEntry<Biome>> supplier;

		private ContextBiomeSupplier() {
		}
	}
}
