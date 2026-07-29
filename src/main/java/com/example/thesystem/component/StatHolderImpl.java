package com.example.thesystem.component;

import com.example.thesystem.stat.AttributeEffectFormula;
import com.example.thesystem.stat.DerivedStatDefinition;
import com.example.thesystem.stat.DerivedStatFormula;
import com.example.thesystem.stat.DerivedStatRegistry;
import com.example.thesystem.stat.PrimaryStat;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Default {@link StatHolder} implementation. Derived stats are recomputed and cached inline
 * inside the setters that can affect them (primary stats, level) rather than on a per-tick loop —
 * this is a deliberate perf choice, not an oversight (a per-tick recompute+sync would be wasteful
 * and would also break the luck-bypass roll-caching requirement's spirit of "state changes only
 * when something real happens"). {@link AutoSyncedComponent}'s default sync implementation
 * round-trips the same {@link #writeToNbt}/{@link #readFromNbt} used for persistence, which is
 * plenty for this component's small, infrequently-changing data.
 */
public class StatHolderImpl implements StatHolder, AutoSyncedComponent {
	/**
	 * Primary stats that map onto a real vanilla combat attribute. LUCK is deliberately absent —
	 * {@link AttributeEffectFormula#bonusFor} throws for it — so iterating this map's entries is
	 * always a safe way to call that method.
	 */
	private static final Map<PrimaryStat, Attribute> ATTRIBUTE_STATS = Map.of(
			PrimaryStat.VITALITY, Attributes.MAX_HEALTH,
			PrimaryStat.STRENGTH, Attributes.ATTACK_DAMAGE,
			PrimaryStat.DEFENSE, Attributes.ARMOR,
			PrimaryStat.DEXTERITY, Attributes.ATTACK_SPEED
	);

	private final LivingEntity entity;

	private final EnumMap<PrimaryStat, Double> primaryStats = new EnumMap<>(PrimaryStat.class);
	private final Map<String, Double> derivedCache = new HashMap<>();

	private int level = 1;
	private int xp = 0;
	private int unspentPoints = 0;
	private boolean hasChosenClass = false;

	public StatHolderImpl(LivingEntity entity) {
		this.entity = entity;
		for (PrimaryStat stat : PrimaryStat.values()) {
			primaryStats.put(stat, 0.0);
		}
		updateNonPlayerNameTag();
	}

	@Override
	public double getStat(PrimaryStat stat) {
		return primaryStats.get(stat);
	}

	@Override
	public void setStat(PrimaryStat stat, double value) {
		primaryStats.put(stat, value);
		recomputeDerivedStats();
		applyAttributeEffects();
		sync();
	}

	@Override
	public int getLevel() {
		return level;
	}

	@Override
	public void setLevel(int level) {
		this.level = level;
		updateNonPlayerNameTag();
		recomputeDerivedStats();
		sync();
	}

	@Override
	public int getXp() {
		return xp;
	}

	@Override
	public void setXp(int xp) {
		this.xp = xp;
		sync();
	}

	@Override
	public int getUnspentPoints() {
		return unspentPoints;
	}

	@Override
	public void setUnspentPoints(int points) {
		this.unspentPoints = points;
		sync();
	}

	@Override
	public double getDerivedStat(String id) {
		return derivedCache.getOrDefault(id, 0.0);
	}

	@Override
	public boolean hasChosenClass() {
		return hasChosenClass;
	}

	@Override
	public void setHasChosenClass(boolean hasChosenClass) {
		this.hasChosenClass = hasChosenClass;
		sync();
	}

	private void recomputeDerivedStats() {
		for (DerivedStatDefinition definition : DerivedStatRegistry.all()) {
			double value = DerivedStatFormula.evaluate(primaryStats, definition);
			derivedCache.put(definition.id(), value);
		}
	}

	/**
	 * Applies each combat-mapped primary stat's bonus as a permanent {@link AttributeModifier} on
	 * the entity's real vanilla attribute, replacing any previous modifier from this mod so
	 * re-applying after a stat change doesn't stack. Client-side is skipped since the client never
	 * has authoritative primary stats to compute a bonus from until they're synced down anyway, and
	 * attribute modifiers are entity server state.
	 *
	 * <p>Not every {@link LivingEntity} subclass registers every attribute in
	 * {@link #ATTRIBUTE_STATS} (vanilla {@code Zombie}, for example, has no
	 * {@code Attributes.ATTACK_SPEED}), so {@link LivingEntity#getAttribute} is null-checked per
	 * attribute and skipped gracefully rather than assumed present.
	 *
	 * <p><b>Never call this from {@link StatHolderImpl}'s constructor.</b> Cardinal Components'
	 * {@code MixinEntity} attaches components at the end of {@code Entity}'s own constructor, which
	 * runs — and returns — before {@code LivingEntity}'s constructor goes on to assign its
	 * {@code attributes} field (`this.attributes = new AttributeMap(...)`, confirmed by
	 * decompiling the mapped jar). So during {@code StatHolderImpl}'s own constructor,
	 * {@code entity.getAttribute(...)} would run against a {@code LivingEntity} whose
	 * {@code AttributeMap} doesn't exist yet — a guaranteed NPE for every entity in the game.
	 * Callers must only invoke this after construction has fully completed (currently: {@link
	 * #setStat}, {@link #setLevel}, {@link #readFromNbt}).
	 */
	private void applyAttributeEffects() {
		if (entity.level().isClientSide()) {
			return;
		}
		for (Map.Entry<PrimaryStat, Attribute> mapping : ATTRIBUTE_STATS.entrySet()) {
			AttributeInstance instance = entity.getAttribute(mapping.getValue());
			if (instance == null) {
				continue;
			}
			PrimaryStat stat = mapping.getKey();
			UUID modifierId = UUID.nameUUIDFromBytes(("thesystem:" + stat.key()).getBytes(StandardCharsets.UTF_8));
			// AttributeInstance#removeModifier(UUID) already null-checks internally, so no need to
			// guard with getModifier(...) != null first.
			instance.removeModifier(modifierId);
			double bonus = AttributeEffectFormula.bonusFor(stat, primaryStats.get(stat));
			if (bonus == 0.0) {
				// Skip adding a zero-value modifier: merely calling getAttribute(...) above already
				// lazily instantiated this AttributeInstance (AttributeMap#getInstance uses
				// computeIfAbsent), which is unavoidable and harmless, but actually adding a 0.0
				// modifier would make AttributeMap#save() persist a useless extra NBT entry forever
				// and trigger an empty ClientboundUpdateAttributesPacket on every load.
				continue;
			}
			instance.addPermanentModifier(new AttributeModifier(modifierId, "thesystem:" + stat.key() + "_bonus", bonus, AttributeModifier.Operation.ADDITION));
		}
	}

	private void sync() {
		ModComponents.STATS.sync(entity);
	}

	/**
	 * Regenerates the generic "<EntityType description> Lv.<level>" nametag — but only when it's
	 * safe to overwrite. Excludes {@link net.minecraft.world.entity.player.Player} (players have
	 * their own name) and {@link net.minecraft.world.entity.decoration.ArmorStand} (decorative/
	 * marker stands shouldn't get a permanently-visible level label). For everything else, this is
	 * also called from {@link #readFromNbt} on every load — unconditionally overwriting there would
	 * destroy a real player-given custom name (nametag item, spawner, {@code /summon}, another mod)
	 * every time the entity reloads. So it only (re)sets the name when the entity currently has no
	 * custom name, or its current custom name matches exactly what this method would itself
	 * generate (i.e. a stale label from a previous level, safe to refresh).
	 */
	private void updateNonPlayerNameTag() {
		if (entity instanceof net.minecraft.world.entity.player.Player
				|| entity instanceof net.minecraft.world.entity.decoration.ArmorStand) {
			return;
		}
		net.minecraft.network.chat.Component label = net.minecraft.network.chat.Component.empty()
				.append(entity.getType().getDescription())
				.append(" Lv." + level);

		net.minecraft.network.chat.Component currentName = entity.getCustomName();
		if (currentName != null && !isGeneratedNameTag(currentName)) {
			// A real, player-given custom name is present — leave it alone.
			return;
		}

		entity.setCustomName(label);
		entity.setCustomNameVisible(true);
	}

	/**
	 * True if {@code name} matches the "<EntityType description> Lv.<any level>" pattern this
	 * system generates, for any level value — used to tell a stale self-generated label (safe to
	 * refresh on level change) apart from a genuine player-given custom name (never overwritten).
	 */
	private boolean isGeneratedNameTag(net.minecraft.network.chat.Component name) {
		String plain = name.getString();
		String prefix = entity.getType().getDescription().getString() + " Lv.";
		if (!plain.startsWith(prefix)) {
			return false;
		}
		String suffix = plain.substring(prefix.length());
		try {
			Integer.parseInt(suffix);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	@Override
	public void readFromNbt(CompoundTag tag) {
		CompoundTag primaryTag = tag.getCompound("primary_stats");
		for (PrimaryStat stat : PrimaryStat.values()) {
			if (primaryTag.contains(stat.key())) {
				primaryStats.put(stat, primaryTag.getDouble(stat.key()));
			}
		}

		level = tag.getInt("level");
		if (level < 1) {
			level = 1;
		}
		xp = tag.getInt("xp");
		unspentPoints = tag.getInt("unspent_points");
		hasChosenClass = tag.getBoolean("has_chosen_class");

		// Read the server-computed cache directly (needed on the client, where
		// DerivedStatRegistry is never populated — recomputeDerivedStats() below is then a
		// harmless no-op there and this read-in data survives). On the server this gets
		// immediately overwritten with freshly computed values from the current registry state,
		// so it's never stale there.
		derivedCache.clear();
		CompoundTag derivedTag = tag.getCompound("derived_stats");
		for (String key : derivedTag.getAllKeys()) {
			derivedCache.put(key, derivedTag.getDouble(key));
		}

		recomputeDerivedStats();
		applyAttributeEffects();
		updateNonPlayerNameTag();
	}

	@Override
	public void writeToNbt(CompoundTag tag) {
		CompoundTag primaryTag = new CompoundTag();
		for (PrimaryStat stat : PrimaryStat.values()) {
			primaryTag.putDouble(stat.key(), primaryStats.get(stat));
		}
		tag.put("primary_stats", primaryTag);

		tag.putInt("level", level);
		tag.putInt("xp", xp);
		tag.putInt("unspent_points", unspentPoints);
		tag.putBoolean("has_chosen_class", hasChosenClass);

		// Derived stats are cached, not authoritative state — recomputable from primary stats
		// plus whatever DerivedStatRegistry currently holds, but synced/persisted anyway so a
		// client always has an immediately displayable value without waiting on a datapack
		// reload round-trip.
		CompoundTag derivedTag = new CompoundTag();
		for (Map.Entry<String, Double> entry : derivedCache.entrySet()) {
			derivedTag.putDouble(entry.getKey(), entry.getValue());
		}
		tag.put("derived_stats", derivedTag);
	}
}
