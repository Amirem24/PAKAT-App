package com.pakat.core.data.personal

import com.pakat.core.data.aicore.ModelRepository
import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.PersonalProfileWeightEntity
import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.FtrlProfile
import com.pakat.core.domain.aicore.PersonalizationLimits
import com.pakat.core.domain.repository.PersonalProfileRepository
import com.pakat.core.domain.repository.PersonalProfileStats
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * The Personal AI Profile store (spec 02 §6): FTRL accumulators in
 * the encrypted DB (DB v15), meta (schema versions + example
 * counts) in app_settings. The profile is loaded lazily, cached,
 * and every update is persisted whole — the profile only ever
 * holds features the user gave feedback on, so it stays small.
 *
 * Compatibility (§6.4): when the stored feature schema differs
 * from the running one, or falls outside the active package's
 * compatibility window, the profile is FROZEN — preserved in the
 * DB, but neither applied nor trained — never silently discarded.
 *
 * Everything here is fail-soft: personalisation must never break
 * analysis or feedback, so failures read as "no profile".
 */
class PersonalProfileRepositoryImpl(
    private val dbSession: DbSession,
    private val modelRepository: ModelRepository,
) : PersonalProfileRepository {

    private val mutex = Mutex()
    private var cached: FtrlProfile? = null
    private var cachedFrozen: Boolean = false

    override suspend fun deltaFor(
        sender: String,
        body: String,
        dMax: Double,
    ): Double = runCatching {
        mutex.withLock {
            val profile = loadLocked() ?: return@withLock 0.0
            if (cachedFrozen) return@withLock 0.0
            profile.delta(FeatureExtractor.extract(body, sender), dMax)
        }
    }.getOrDefault(0.0)

    override suspend fun recordFeedback(
        sender: String,
        body: String,
        isSpam: Boolean,
    ) {
        runCatching {
            mutex.withLock {
                val profile = loadLocked() ?: return@withLock
                if (cachedFrozen) return@withLock
                profile.learn(FeatureExtractor.extract(body, sender), isSpam)
                persistLocked(profile)
            }
        }
    }

    override suspend fun stats(): PersonalProfileStats = runCatching {
        mutex.withLock {
            val profile = loadLocked()
            PersonalProfileStats(
                spamExamples = profile?.spamExamples ?: 0,
                hamExamples = profile?.hamExamples ?: 0,
                activeFeatures = profile?.accumulators?.size ?: 0,
                frozen = cachedFrozen,
            )
        }
    }.getOrDefault(PersonalProfileStats(0, 0, 0, frozen = false))

    override suspend fun exportJson(): String? = runCatching {
        mutex.withLock {
            val profile = loadLocked() ?: return@withLock null
            val weights = JSONArray()
            for ((index, acc) in profile.accumulators) {
                weights.put(
                    JSONArray().put(index).put(acc.z).put(acc.n),
                )
            }
            JSONObject()
                .put("formatVersion", FORMAT_VERSION)
                .put("profileSchemaVersion", PROFILE_SCHEMA_VERSION)
                .put(
                    "featureSchemaVersion",
                    FeatureExtractor.SCHEMA_VERSION,
                )
                .put("spamExamples", profile.spamExamples)
                .put("hamExamples", profile.hamExamples)
                .put("weights", weights)
                .toString()
        }
    }.getOrNull()

    override suspend fun importJson(json: String): Boolean = runCatching {
        val obj = JSONObject(json)
        if (obj.optInt("formatVersion") != FORMAT_VERSION) return false
        if (obj.optInt("profileSchemaVersion") !=
            PROFILE_SCHEMA_VERSION
        ) {
            return false
        }
        if (obj.optInt("featureSchemaVersion") !=
            FeatureExtractor.SCHEMA_VERSION
        ) {
            return false
        }
        val array = obj.optJSONArray("weights") ?: return false
        if (array.length() > MAX_WEIGHTS) return false
        val profile = FtrlProfile(
            spamExamples = obj.optInt("spamExamples").coerceAtLeast(0),
            hamExamples = obj.optInt("hamExamples").coerceAtLeast(0),
        )
        for (i in 0 until array.length()) {
            val triple = array.optJSONArray(i) ?: return false
            if (triple.length() != 3) return false
            val index = triple.optInt(0)
            val z = triple.optDouble(1)
            val n = triple.optDouble(2)
            if (index !in 0 until FeatureExtractor.TOTAL_DIM ||
                !z.isFinite() || !n.isFinite() || n < 0.0
            ) {
                return false
            }
            profile.accumulators[index] =
                FtrlProfile.Accumulator(z, n)
        }
        mutex.withLock {
            val db = dbSession.awaitDatabase() ?: return false
            db.personalProfileDao().clear()
            cached = profile
            cachedFrozen = false
            persistLocked(profile)
        }
        true
    }.getOrDefault(false)

    override suspend fun reset() {
        runCatching {
            mutex.withLock {
                val db = dbSession.awaitDatabase() ?: return@withLock
                db.personalProfileDao().clear()
                val settings = db.appSettingsDao()
                settings.put(
                    AppSettingsEntity(KEY_SPAM_COUNT, "0"),
                )
                settings.put(AppSettingsEntity(KEY_HAM_COUNT, "0"))
                settings.put(
                    AppSettingsEntity(
                        KEY_FEATURE_SCHEMA,
                        FeatureExtractor.SCHEMA_VERSION.toString(),
                    ),
                )
                cached = FtrlProfile()
                cachedFrozen = false
            }
        }
    }

    // --- internals (call under mutex) ---

    private suspend fun loadLocked(): FtrlProfile? {
        cached?.let { return it }
        val db = dbSession.awaitDatabase() ?: return null
        val settings = db.appSettingsDao()
        val storedSchema = settings.get(KEY_FEATURE_SCHEMA)?.toIntOrNull()
        val profile = FtrlProfile(
            spamExamples = settings.get(KEY_SPAM_COUNT)
                ?.toIntOrNull() ?: 0,
            hamExamples = settings.get(KEY_HAM_COUNT)
                ?.toIntOrNull() ?: 0,
        )
        for (row in db.personalProfileDao().all()) {
            profile.accumulators[row.featureIndex] =
                FtrlProfile.Accumulator(row.z, row.n)
        }
        val limits = modelRepository.active()?.limits
            ?: PersonalizationLimits.DEFAULT
        cachedFrozen = storedSchema != null &&
            (storedSchema != FeatureExtractor.SCHEMA_VERSION ||
                !limits.profileCompatibleWith(storedSchema))
        cached = profile
        return profile
    }

    private suspend fun persistLocked(profile: FtrlProfile) {
        val db = dbSession.awaitDatabase() ?: return
        db.personalProfileDao().upsertAll(
            profile.accumulators.map { (index, acc) ->
                PersonalProfileWeightEntity(index, acc.z, acc.n)
            },
        )
        val settings = db.appSettingsDao()
        settings.put(
            AppSettingsEntity(
                KEY_SPAM_COUNT,
                profile.spamExamples.toString(),
            ),
        )
        settings.put(
            AppSettingsEntity(
                KEY_HAM_COUNT,
                profile.hamExamples.toString(),
            ),
        )
        settings.put(
            AppSettingsEntity(
                KEY_FEATURE_SCHEMA,
                FeatureExtractor.SCHEMA_VERSION.toString(),
            ),
        )
    }

    companion object {
        const val FORMAT_VERSION = 1
        const val PROFILE_SCHEMA_VERSION = 1
        const val MAX_WEIGHTS = 100_000
        private const val KEY_SPAM_COUNT = "personal_profile.spam_count"
        private const val KEY_HAM_COUNT = "personal_profile.ham_count"
        private const val KEY_FEATURE_SCHEMA =
            "personal_profile.feature_schema"
    }
}
