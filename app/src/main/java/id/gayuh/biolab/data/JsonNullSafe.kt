package id.gayuh.biolab.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToInt

// Total JsonNull-safe accessors for kotlinx.serialization.json (v1.8.1)
val JsonElement?.objOrNull: JsonObject?
    get() = this as? JsonObject

val JsonElement?.arrOrNull: JsonArray?
    get() = this as? JsonArray

val JsonElement?.primOrNull: JsonPrimitive?
    get() = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }

val JsonElement?.strOrNull: String?
    get() = primOrNull?.content

val JsonElement?.intSafeOrNull: Int?
    get() = primOrNull?.intOrNull ?: primOrNull?.doubleOrNull?.roundToInt()

val JsonElement?.longSafeOrNull: Long?
    get() = primOrNull?.longOrNull ?: primOrNull?.doubleOrNull?.toLong()

val JsonElement?.doubleSafeOrNull: Double?
    get() = primOrNull?.doubleOrNull

val JsonElement?.boolSafeOrNull: Boolean?
    get() = primOrNull?.booleanOrNull
