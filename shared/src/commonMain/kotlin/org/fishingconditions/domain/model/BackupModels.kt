package org.fishingconditions.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AppBackupBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val preferences: UserPreferences = UserPreferences(),
    val spots: List<FishingSpot>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

enum class BackupImportMode {
    MERGE,
    REPLACE_ALL
}

data class ExportedBackup(
    val suggestedFileName: String,
    val jsonContent: String,
    val spotCount: Int
)

data class BackupImportResult(
    val totalImported: Int,
    val addedCount: Int,
    val updatedCount: Int,
    val removedCount: Int
)

sealed interface BackupPreviewResult {
    data class Valid(val bundle: AppBackupBundle) : BackupPreviewResult
    data class Invalid(val message: String) : BackupPreviewResult
}

object BackupCodec {
    private val backupJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(bundle: AppBackupBundle): String = backupJson.encodeToString(bundle)

    fun decodeAndValidate(rawJson: String): Result<AppBackupBundle> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file is empty."))
        }
        val bundle = runCatching {
            backupJson.decodeFromString<AppBackupBundle>(trimmed)
        }.getOrElse { err ->
            return Result.failure(
                IllegalArgumentException("Invalid backup JSON: ${err.message ?: "unable to parse file"}")
            )
        }

        if (bundle.schemaVersion !in 1..AppBackupBundle.CURRENT_SCHEMA_VERSION) {
            return Result.failure(
                IllegalArgumentException(
                    "Unsupported backup schema version ${bundle.schemaVersion} (supported: 1..${AppBackupBundle.CURRENT_SCHEMA_VERSION})."
                )
            )
        }
        if (bundle.spots.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file contains no fishing spots."))
        }

        val seenIds = mutableSetOf<String>()
        bundle.spots.forEachIndexed { index, spot ->
            if (spot.id.isBlank()) {
                return Result.failure(IllegalArgumentException("Spot #${index + 1} is missing an id."))
            }
            if (!seenIds.add(spot.id)) {
                return Result.failure(IllegalArgumentException("Backup contains duplicate spot id '${spot.id}'."))
            }
            if (spot.name.isBlank()) {
                return Result.failure(IllegalArgumentException("Spot '${spot.id}' is missing a name."))
            }
            if (spot.latitude.isNaN() || spot.latitude !in -90.0..90.0) {
                return Result.failure(
                    IllegalArgumentException("Spot '${spot.name}' has invalid latitude ${spot.latitude}.")
                )
            }
            if (spot.longitude.isNaN() || spot.longitude !in -180.0..180.0) {
                return Result.failure(
                    IllegalArgumentException("Spot '${spot.name}' has invalid longitude ${spot.longitude}.")
                )
            }
        }

        return Result.success(bundle)
    }

    fun suggestedFileName(
        epochMs: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): String {
        val d = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(timeZone).date
        val month = d.monthNumber.toString().padStart(2, '0')
        val day = d.dayOfMonth.toString().padStart(2, '0')
        return "fishing-conditions-backup-${d.year}-$month-$day.json"
    }
}
