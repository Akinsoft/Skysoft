package com.skysoft.data.skyblock

import com.skysoft.data.skyblock.CatalogJson.canonicalItemId
import com.skysoft.data.skyblock.CatalogJson.doubleOrNull
import com.skysoft.data.skyblock.CatalogJson.intOrNull
import com.skysoft.data.skyblock.CatalogJson.readableName
import com.skysoft.data.skyblock.CatalogJson.string
import com.skysoft.data.skyblock.CatalogJson.long
import com.skysoft.data.skyblock.CatalogJson.array
import com.google.gson.JsonObject
import com.skysoft.utils.TextUtilities.removeColor
import com.skysoft.utils.TextUtilities.titleCaseWords
import net.minecraft.world.item.ItemStack

internal object SkyBlockEntityCatalog {
    fun addTo(
        entities: Map<String, SkyBlockEntityInfo>,
        entries: MutableList<ItemListEntry>,
        providers: MutableMap<ItemListEntryKey, () -> ItemStack>,
    ) {
        entities.values.filter(SkyBlockEntityInfo::isMob).forEach { entity ->
            val key = entityItemKey(entity.id)
            val classifications = listOfNotNull(
                PEST_TAG.takeIf { entity.isPest() },
                MYTHOLOGICAL_CREATURE_TAG.takeIf { entity.isMythologicalCreature() },
            )
            entries += ItemListEntry(
                key = key,
                displayName = entity.name,
                source = CatalogSources.SKYBLOCK,
                searchableText = itemListSearchableText(
                    entity.name,
                    entity.id,
                    entity.details + entity.type + classifications + entity.location.orEmpty() + "mob",
                ),
                tags = setOf("mob", entity.type) + classifications,
            )
            providers[key] = { requireNotNull(SkyBlockEntityStacks.stack(entity)) }
        }
    }

    fun parseLootTables(entityId: String, entityName: String, json: JsonObject): List<SkyBlockEntityLootTable> =
        json.array("lootTables")?.map { table -> parseLootTable(entityId, entityName, table.asJsonObject) }.orEmpty()

    private fun parseLootTable(
        entityId: String,
        entityName: String,
        json: JsonObject,
    ): SkyBlockEntityLootTable = SkyBlockEntityLootTable(
        name = json.string("name").removeColor().ifBlank { entityName },
        mobLevel = json.positiveInt("mobLevel"),
        xp = json.positiveInt("xp"),
        combatXp = json.positiveInt("combatXp"),
        drops = json.array("drops")?.map { element -> parseDrop(entityId, element.asJsonObject) }.orEmpty(),
    )

    private fun parseDrop(entityId: String, json: JsonObject): SkyBlockEntityDrop {
        val type = json.string("type").ifBlank { "item" }
        val chance = json.doubleOrNull("chance")
        require(chance == null || chance.isFinite() && chance in 0.0..MAXIMUM_DROP_CHANCE) {
            "Item List entity $entityId has an invalid drop chance"
        }
        val minimum = json.long("minAmount")
        val maximum = json.long("maxAmount")
        require(minimum >= 0L && maximum >= minimum) { "Item List entity $entityId has an invalid drop amount" }
        val details = json.array("extraLore")?.map { detail ->
            detail.asString.removeColor().trim()
        }.orEmpty().filter(String::isNotBlank)
        require(details.all { it.length <= MAXIMUM_DROP_DETAIL_LENGTH }) {
            "Item List entity $entityId has an invalid drop detail"
        }
        return SkyBlockEntityDrop(
            itemId = json.dropItemId(type),
            displayName = json.dropDisplayName(type),
            currency = json.string("currency").takeIf(String::isNotBlank),
            chance = chance,
            minAmount = minimum,
            maxAmount = maximum,
            details = details,
        )
    }

    private fun JsonObject.dropItemId(type: String): String? = when (type) {
        "currency" -> null
        "enchantment" -> enchantmentItemId(
            string("id"),
            intOrNull("level") ?: return null,
        )
        "attribute" -> canonicalItemId()?.let { "ATTRIBUTE_SHARD_$it;1" }
        "pet" -> petItemKey("${string("pet")};${string("tier")}")?.id
        "potion" -> canonicalItemId()?.let { "$it;${get("level")?.asInt ?: 1}" }
        "rune" -> canonicalItemId()?.let { "${it}_RUNE;${get("tier")?.asInt ?: 1}" }
        else -> canonicalItemId()
    }

    private fun JsonObject.dropDisplayName(type: String): String = when (type) {
        "currency" -> string("currency").readableName()
        "pet" -> "${string("tier").readableName()} ${string("pet").readableName()} Pet"
        "enchantment" -> "${string("id").readableName()} ${get("level")?.asInt ?: 1}"
        "attribute" -> "${string("id").readableName()} Attribute Shard"
        "rune" -> "${string("id").readableName()} Rune ${get("tier")?.asInt ?: 1}"
        else -> string("id").readableName()
    }

    private fun JsonObject.positiveInt(name: String): Int? = intOrNull(name)?.takeIf { it > 0 }

    private const val MAXIMUM_DROP_DETAIL_LENGTH = 160
    private const val MAXIMUM_DROP_CHANCE = 100.0
}

internal fun entityItemKey(id: String): ItemListEntryKey = ItemListEntryKey(ItemListEntryKind.ENTITY, id)

internal fun String.isNpcEntityType(): Boolean =
    contains("NPC", ignoreCase = true) || contains("Mayor", ignoreCase = true)

internal fun SkyBlockEntityInfo.isMob(): Boolean = !type.isNpcEntityType()

internal fun SkyBlockEntityInfo.isSeaCreature(): Boolean = type.endsWith(SEA_CREATURE_TYPE, ignoreCase = true)

internal fun SkyBlockEntityInfo.isPest(): Boolean = details.hasBestiaryCategory(PEST_BESTIARY_CATEGORY)

internal fun SkyBlockEntityInfo.isMythologicalCreature(): Boolean =
    details.hasBestiaryCategory(MYTHOLOGICAL_CREATURE_BESTIARY_CATEGORY)

internal fun List<String>.hasBestiaryCategory(category: String): Boolean =
    any { context -> context.substringBefore(BESTIARY_CONTEXT_SEPARATOR) == category }

internal fun JsonObject.normalizeEntityType(id: String) {
    val suffix = ENTITY_TYPE_SUFFIX_PATTERN.matchEntire(string("name"))
    require(has("type") != (suffix != null)) { "Item List entity $id must have exactly one type source" }
    if (suffix == null) return
    addProperty("name", suffix.groupValues[1])
    addProperty("type", suffix.groupValues[2].removeColor().titleCaseWords())
}

internal const val MYTHOLOGICAL_CREATURE_BESTIARY_CATEGORY = "Mythological Creatures"
private const val PEST_BESTIARY_CATEGORY = "Garden"
private const val BESTIARY_CONTEXT_SEPARATOR = " >"
private const val SEA_CREATURE_TYPE = "Sea Creature"
private const val PEST_TAG = "Pest"
private const val MYTHOLOGICAL_CREATURE_TAG = "Mythological Creature"
private val ENTITY_TYPE_SUFFIX_PATTERN = Regex("(.*?)(?:\\s|§r)*§7\\((.+?)(?:§r)?§7\\)")
