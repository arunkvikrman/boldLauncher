package com.spiderlauncher.gameplay

import android.content.Context
import com.spiderlauncher.model.LauncherApp
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local, single-document persistence for MVP game state.
 *
 * All related game fields are encoded into one JSON value and committed with
 * one SharedPreferences editor update. A Room migration can replace this store
 * without changing the domain models or the Compose screens.
 */
class GameStore(context: Context) {
    private val preferences = context.getSharedPreferences("spider_game_state", Context.MODE_PRIVATE)

    @Synchronized
    fun load(): GameState = decode(preferences.getString(KEY_GAME_STATE, null))

    @Synchronized
    fun setMischiefPaused(paused: Boolean): GameState =
        update { it.copy(profile = it.profile.copy(mischiefPaused = paused)) }

    @Synchronized
    fun setChaosPreference(value: Int): GameState =
        update { it.copy(profile = it.profile.copy(chaosPreference = value.coerceIn(1, 5))) }

    @Synchronized
    fun toggleProtected(packageName: String): GameState {
        val normalized = packageName.trim()
        if (normalized.isBlank() || normalized in TheftPolicy.defaultProtectedPackages) return load()
        return update { current ->
            val updated = current.protectedPackages.toMutableSet()
            if (!updated.add(normalized)) updated.remove(normalized)
            current.copy(protectedPackages = updated)
        }
    }

    @Synchronized
    fun startHunt(
        target: LauncherApp,
        distractors: List<LauncherApp>,
        workspacePosition: Int,
        nowEpochMillis: Long,
        practice: Boolean = false,
        fromAppDrawer: Boolean = false,
        originalPage: Int = 0
    ): GameState? {
        val current = load()
        if (current.profile.mischiefPaused || current.activeHiddenApps.isNotEmpty()) return null

        val criticalByLabel = isCriticalLabel(target.label)
        val eligibility = TheftPolicy.evaluate(
            AppTheftCandidate(
                packageName = target.packageName,
                hasLauncherEntry = true,
                isCriticalSystemFunction = criticalByLabel
            ),
            current.protectedPackages
        )
        if (!eligibility.eligible) return null

        val alternatives = distractors
            .asSequence()
            .filter { it.stableId != target.stableId }
            .filterNot { it.packageName in current.protectedPackages }
            .filterNot { isCriticalLabel(it.label) }
            .distinctBy { it.stableId }
            .shuffled()
            .take(2)
            .map { it.stableId }
            .toList()

        val choices = (alternatives + target.stableId).shuffled()
        val record = HiddenAppRecord(
            packageName = target.packageName,
            activityClassName = target.className,
            appLabel = target.label,
            originalPage = originalPage.coerceAtLeast(0),
            originalPosition = workspacePosition.coerceAtLeast(0),
            currentPage = 1,
            currentPosition = 0,
            hidingType = if (fromAppDrawer) HidingType.TEMPORARILY_REMOVED_FROM_APP_DRAWER
                else HidingType.TEMPORARILY_REMOVED_FROM_WORKSPACE,
            hiddenAtEpochMillis = nowEpochMillis
        )

        return update { latest ->
            latest.copy(
                profile = latest.profile.copy(
                    lastEncounterAtEpochMillis = nowEpochMillis,
                    lastTheftAtEpochMillis = nowEpochMillis
                ),
                hiddenApps = latest.hiddenApps + record,
                activeHuntTargetId = target.stableId,
                huntChoiceIds = choices,
                clueRevealed = false,
                lastMessage = when {
                    practice && fromAppDrawer -> "Practice hunt: the spider snatched an icon from the app drawer."
                    practice -> "Practice hunt: the spider snatched an icon from your Home screen."
                    fromAppDrawer -> "The spider snatched an app-drawer icon. Track it down!"
                    else -> "The spider snatched a Home-screen icon. Track it down!"
                }
            )
        }
    }

    @Synchronized
    fun revealClue(): GameState = update { current ->
        current.copy(
            clueRevealed = true,
            lastMessage = "A clue has been revealed. Choose the app the spider took."
        )
    }

    @Synchronized
    fun resolveHunt(selectedStableId: String, nowEpochMillis: Long): HuntResult {
        var result = HuntResult.INACTIVE
        update { current ->
            val targetId = current.activeHuntTargetId
            if (targetId == null || current.activeHiddenApps.isEmpty()) {
                result = HuntResult.INACTIVE
                current
            } else if (selectedStableId == targetId) {
                val record = current.activeHiddenApps.first()
                result = HuntResult.CAUGHT
                current.copy(
                    profile = current.profile.copy(
                        experience = current.profile.experience + Progression.HUNT_XP_REWARD,
                        coins = current.profile.coins + Progression.HUNT_COIN_REWARD,
                        successfulHunts = current.profile.successfulHunts + 1,
                        consecutiveSuccessfulHunts = current.profile.consecutiveSuccessfulHunts + 1,
                        consecutiveFailedHunts = 0
                    ),
                    hiddenApps = current.hiddenApps.map {
                        if (it.packageName == record.packageName &&
                            it.activityClassName == record.activityClassName &&
                            !it.isRecovered
                        ) it.markRecovered(nowEpochMillis) else it
                    },
                    activeHuntTargetId = null,
                    huntChoiceIds = emptyList(),
                    clueRevealed = false,
                    lastMessage = "Spider caught! +${Progression.HUNT_XP_REWARD} XP and +${Progression.HUNT_COIN_REWARD} coins."
                )
            } else {
                result = HuntResult.MISSED
                current.copy(
                    profile = current.profile.copy(failedHunts = current.profile.failedHunts + 1,
                        consecutiveFailedHunts = current.profile.consecutiveFailedHunts + 1,
                        consecutiveSuccessfulHunts = 0),
                    lastMessage = "The spider escaped your guess. Try again or recover the app from Apps."
                )
            }
        }
        return result
    }

    @Synchronized
    fun recoverFromAppDrawer(stableId: String, nowEpochMillis: Long): GameState =
        update { current ->
            val record = current.activeHiddenApps.firstOrNull { stableId(it) == stableId }
                ?: return@update current
            current.copy(
                profile = current.profile.copy(
                    ignoredEncounters = current.profile.ignoredEncounters + 1
                ),
                hiddenApps = current.hiddenApps.map {
                    if (it.packageName == record.packageName &&
                        it.activityClassName == record.activityClassName &&
                        !it.isRecovered
                    ) it.markRecovered(maxOf(nowEpochMillis, it.hiddenAtEpochMillis)) else it
                },
                activeHuntTargetId = null,
                huntChoiceIds = emptyList(),
                clueRevealed = false,
                lastMessage = "${record.appLabel} recovered safely from the app drawer."
            )
        }

    @Synchronized
    fun restoreAllHiddenApps(nowEpochMillis: Long): GameState =
        update { current ->
            current.copy(
                hiddenApps = current.hiddenApps.map { record ->
                    if (record.isRecovered) record else record.markRecovered(maxOf(nowEpochMillis, record.hiddenAtEpochMillis))
                },
                activeHuntTargetId = null,
                huntChoiceIds = emptyList(),
                clueRevealed = false,
                lastMessage = "All hidden apps have been restored to their original workspace positions."
            )
        }

    @Synchronized
    private fun update(transform: (GameState) -> GameState): GameState {
        val updated = transform(load())
        preferences.edit().putString(KEY_GAME_STATE, encode(updated)).apply()
        return updated
    }

    private fun encode(state: GameState): String {
        val profile = state.profile
        val json = JSONObject()
            .put("schemaVersion", 1)
            .put("profile", JSONObject()
                .put("experience", profile.experience)
                .put("coins", profile.coins)
                .put("successfulHunts", profile.successfulHunts)
                .put("failedHunts", profile.failedHunts)
                .put("consecutiveSuccessfulHunts", profile.consecutiveSuccessfulHunts)
                .put("consecutiveFailedHunts", profile.consecutiveFailedHunts)
                .put("ignoredEncounters", profile.ignoredEncounters)
                .put("lastEncounterAt", profile.lastEncounterAtEpochMillis)
                .put("lastTheftAt", profile.lastTheftAtEpochMillis)
                .put("mischiefPaused", profile.mischiefPaused)
                .put("chaosPreference", profile.chaosPreference))
            .put("protectedPackages", JSONArray(state.protectedPackages.toList()))
            .put("hiddenApps", JSONArray().apply {
                state.hiddenApps.forEach { record ->
                    put(JSONObject()
                        .put("packageName", record.packageName)
                        .put("activityClassName", record.activityClassName)
                        .put("appLabel", record.appLabel)
                        .put("originalPage", record.originalPage)
                        .put("originalPosition", record.originalPosition)
                        .put("currentPage", record.currentPage)
                        .put("currentPosition", record.currentPosition)
                        .put("hidingType", record.hidingType.name)
                        .put("hiddenAt", record.hiddenAtEpochMillis)
                        .put("recoveredAt", record.recoveredAtEpochMillis ?: JSONObject.NULL))
                }
            })
            .put("activeHuntTargetId", state.activeHuntTargetId ?: JSONObject.NULL)
            .put("huntChoiceIds", JSONArray(state.huntChoiceIds))
            .put("clueRevealed", state.clueRevealed)
            .put("lastMessage", state.lastMessage)
        return json.toString()
    }

    private fun decode(raw: String?): GameState {
        if (raw.isNullOrBlank()) return GameState()
        return runCatching {
            val json = JSONObject(raw)
            val profileJson = json.optJSONObject("profile") ?: JSONObject()
            val profile = GameProfile(
                experience = profileJson.optInt("experience", 0).coerceAtLeast(0),
                coins = profileJson.optInt("coins", 0).coerceAtLeast(0),
                successfulHunts = profileJson.optInt("successfulHunts", 0).coerceAtLeast(0),
                failedHunts = profileJson.optInt("failedHunts", 0).coerceAtLeast(0),
                consecutiveSuccessfulHunts = profileJson.optInt("consecutiveSuccessfulHunts", 0).coerceAtLeast(0),
                consecutiveFailedHunts = profileJson.optInt("consecutiveFailedHunts", 0).coerceAtLeast(0),
                ignoredEncounters = profileJson.optInt("ignoredEncounters", 0).coerceAtLeast(0),
                lastEncounterAtEpochMillis = profileJson.optLong("lastEncounterAt", 0L).coerceAtLeast(0L),
                lastTheftAtEpochMillis = profileJson.optLong("lastTheftAt", 0L).coerceAtLeast(0L),
                mischiefPaused = profileJson.optBoolean("mischiefPaused", false),
                chaosPreference = profileJson.optInt("chaosPreference", 3).coerceIn(1, 5)
            )

            val protections = mutableSetOf<String>()
            val protectedArray = json.optJSONArray("protectedPackages") ?: JSONArray()
            for (index in 0 until protectedArray.length()) {
                protectedArray.optString(index).takeIf { it.isNotBlank() }?.let(protections::add)
            }
            protections.addAll(TheftPolicy.defaultProtectedPackages)

            val hidden = mutableListOf<HiddenAppRecord>()
            val hiddenArray = json.optJSONArray("hiddenApps") ?: JSONArray()
            for (index in 0 until hiddenArray.length()) {
                val item = hiddenArray.optJSONObject(index) ?: continue
                val type = runCatching {
                    HidingType.valueOf(item.optString("hidingType"))
                }.getOrDefault(HidingType.TEMPORARILY_REMOVED_FROM_WORKSPACE)
                val recoveredAt = if (item.isNull("recoveredAt")) null else item.optLong("recoveredAt")
                runCatching {
                    HiddenAppRecord(
                        packageName = item.optString("packageName"),
                        activityClassName = item.optString("activityClassName"),
                        appLabel = item.optString("appLabel"),
                        originalPage = item.optInt("originalPage", 0),
                        originalPosition = item.optInt("originalPosition", 0),
                        currentPage = item.optInt("currentPage", 1),
                        currentPosition = item.optInt("currentPosition", 0),
                        hidingType = type,
                        hiddenAtEpochMillis = item.optLong("hiddenAt", 0L),
                        recoveredAtEpochMillis = recoveredAt
                    )
                }.getOrNull()?.let(hidden::add)
            }

            val target = if (json.isNull("activeHuntTargetId")) null else json.optString("activeHuntTargetId")
            val choiceArray = json.optJSONArray("huntChoiceIds") ?: JSONArray()
            val choices = buildList {
                for (index in 0 until choiceArray.length()) {
                    choiceArray.optString(index).takeIf { it.isNotBlank() }?.let(::add)
                }
            }

            GameState(
                profile = profile,
                hiddenApps = hidden,
                protectedPackages = protections,
                activeHuntTargetId = target,
                huntChoiceIds = choices,
                clueRevealed = json.optBoolean("clueRevealed", false),
                lastMessage = json.optString("lastMessage", "Your spider is resting.")
            )
        }.getOrElse { GameState() }
    }

    private fun stableId(record: HiddenAppRecord): String =
        "${record.packageName}/${record.activityClassName}"

    private fun isCriticalLabel(label: String): Boolean {
        val normalized = label.lowercase()
        return listOf("emergency", "sos", "system ui", "phone", "dialer").any(normalized::contains)
    }

    companion object {
        private const val KEY_GAME_STATE = "game_state_v1"
    }
}

enum class HuntResult {
    CAUGHT,
    MISSED,
    INACTIVE
}
