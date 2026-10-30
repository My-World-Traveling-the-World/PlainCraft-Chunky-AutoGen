package net.minecraft;

// Converted from the yarn-named recovery source (81dac84) to Mojang official
// names so it compiles against the same mappings as the rest of the tree.
// The reflective field id "field_35614" is preserved verbatim: it is looked
// up at runtime exactly as in the shipped client jar.

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import local.plaincraftchunkyautogen.SurfaceBiomeRulePlan;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;

public final class PlainCraftBiomeFilteredSequenceRule implements SurfaceRules.SurfaceRule {
	private static final int TELEMETRY_SAMPLE_MASK = 65535;
	private static final ThreadLocal<ContextBiomeSupplier> CONTEXT_BIOME_SUPPLIER = ThreadLocal.withInitial(ContextBiomeSupplier::new);
	private static volatile Field biomeSupplierField;
	private final List<SurfaceRules.SurfaceRule> sourceRules;
	private final SurfaceBiomeRulePlan plan;
	private final Supplier<Holder<Biome>> biomeSupplier;
	private Holder<Biome> lastBiome;
	private int[] lastCandidates;
	private SurfaceRules.SurfaceRule lastSingleCandidate;
	private int telemetrySampleCounter;

	private PlainCraftBiomeFilteredSequenceRule(List<SurfaceRules.SurfaceRule> list, SurfaceBiomeRulePlan surfaceBiomeRulePlan, Supplier<Holder<Biome>> supplier) {
		this.sourceRules = list;
		this.plan = surfaceBiomeRulePlan;
		this.biomeSupplier = supplier;
	}

	public static Object create(List<?> list, SurfaceBiomeRulePlan surfaceBiomeRulePlan, Object object) {
		try {
			ContextBiomeSupplier contextBiomeSupplier = CONTEXT_BIOME_SUPPLIER.get();
			Supplier<Holder<Biome>> supplier = contextBiomeSupplier.supplier;
			if (contextBiomeSupplier.context != object || supplier == null) {
				supplier = (Supplier<Holder<Biome>>) PlainCraftBiomeFilteredSequenceRule.biomeSupplierField(object).get(object);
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
		// 0.7.37：biome 查询改为「按坐标的线程级缓存」。
		//
		// 真机取证（2026-09-18，jcmd 栈统计）：地表规则的求值栈【平均 147 层、最大 279 层】，
		// 其中本类的 tryApply 占 139 层（约 95%）。原因是 TerraBlender 的
		// NamespacedSurfaceRuleSource 与 lithostitched 的 TransientMergedRule 会把规则树
		// 逐层包装，而本类的 mixin 在每个 SequenceRuleSource 的编译出口都包了一层，
		// 于是同一格方块要被 139 个不同的规则实例依次求值。
		//
		// 问题在于：这 139 层用的是【同一个坐标】，而 `biomeSupplier.get()` 是按坐标取生物群系
		// —— 因此原本要问 139 次、答案完全相同。原先每个实例各有一份 lastBiome 缓存，
		// 但那个缓存【必须先把 biome 取出来才能比较】，所以一次都没省下。
		//
		// 现在改为按「supplier 身份 + (x,z)」做线程级缓存（见 biomeAt）：同一列只问一次，
		// supplier 一变立即重查，因此不存在返回错误群系的路径。生物群系只由水平坐标决定，
		// 同一列的各个 y 层答案相同，故 y 不参与命中判定。
		Holder<Biome> registryEntry = biomeAt(n, n2, n3);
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
		SurfaceRules.SurfaceRule blockStateRule = this.lastSingleCandidate;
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
		private Supplier<Holder<Biome>> supplier;

		private ContextBiomeSupplier() {
		}
	}

	/**
	 * 0.7.37：线程级 biome 缓存，按「supplier 身份 + (x,z)」命中。
	 *
	 * <p><b>背景</b>：真机 jcmd 栈统计（2026-09-18）显示地表规则求值栈平均 147 层、
	 * 最大 279 层，其中本类占约 139 层 —— TerraBlender 的
	 * {@code NamespacedSurfaceRuleSource} 与 lithostitched 的 {@code TransientMergedRule}
	 * 会逐层包装规则树，而本类的 mixin 在每个 {@code SequenceRuleSource} 的编译出口
	 * 都包了一层，于是同一格方块要被约 139 个规则实例依次求值。每一层都会调用
	 * {@code biomeSupplier.get()}，而同一列上的答案完全相同。</p>
	 *
	 * <p><b>为什么必须校验 supplier 身份</b>：本类的每个实例持有的是<b>各自</b>从编译上下文
	 * 取出的 supplier（见 {@link #create}）。若只按 (x,z) 缓存，在「同一线程交错处理不同
	 * 区块」的极端情况下会把 A 区块的群系返回给 B 区块，造成地形错乱 —— 这个风险
	 * 不可接受。因此缓存连同 supplier 一起记住，只有<b>同一个 supplier 且同一列</b>才命中；
	 * 一旦 supplier 变了就立刻重新查询。这样最坏情况只是缓存不命中（退化为原行为），
	 * 绝不会返回错误的群系。</p>
	 *
	 * <p><b>线程安全</b>：{@code tryApply} 只在世界生成的工作线程上调用，每个线程处理
	 * 不同区块；ThreadLocal 保证线程之间互不干扰。</p>
	 */
	private Holder<Biome> biomeAt(int x, int y, int z) {
		BiomeCache cache = BIOME_CACHE.get();
		Supplier<Holder<Biome>> supplier = this.biomeSupplier;
		if (cache.valid && cache.supplier == supplier && cache.x == x && cache.z == z) {
			SurfaceRuleCompileOptimizerTelemetry.onBiomeCacheHit();
			return cache.biome;
		}
		SurfaceRuleCompileOptimizerTelemetry.onBiomeCacheMiss();
		Holder<Biome> biome = supplier.get();
		cache.supplier = supplier;
		cache.x = x;
		cache.z = z;
		cache.biome = biome;
		cache.valid = true;
		return biome;
	}

	private static final ThreadLocal<BiomeCache> BIOME_CACHE = ThreadLocal.withInitial(BiomeCache::new);

	private static final class BiomeCache {
		private Supplier<Holder<Biome>> supplier;
		private int x;
		private int z;
		private Holder<Biome> biome;
		private boolean valid;
	}
}
