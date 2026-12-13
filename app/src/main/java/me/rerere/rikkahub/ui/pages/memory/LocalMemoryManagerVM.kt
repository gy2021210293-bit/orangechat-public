/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.memory.v1.ManualConsolidationState
import me.rerere.rikkahub.data.memory.v1.ManualMemoryConsolidation
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.MemoryDateUtils
import me.rerere.rikkahub.data.memory.v1.MemoryEmbeddingService
import me.rerere.rikkahub.data.memory.v1.MemoryRepositoryV1
import me.rerere.rikkahub.data.memory.v1.ProfileDraftMetadataJson
import me.rerere.rikkahub.data.memory.v1.RevisionConflictException
import me.rerere.rikkahub.data.memory.v1.isOrphanExperienceSuggestion
import me.rerere.rikkahub.data.memory.v1.db.MemoryUserProfileEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryCardEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryDailyNoteEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryConsolidationRunEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryEProposalEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryExperienceCoordinateEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryFactAuditEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryMaintenanceTaskEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryProposalEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryRelationEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryRevisionEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryTimelineEntity
import me.rerere.rikkahub.data.model.MemoryMode

@OptIn(ExperimentalCoroutinesApi::class)
class LocalMemoryManagerVM(
    val ownerType: String,
    val ownerId: String,
    private val repository: MemoryRepositoryV1,
    private val settingsStore: SettingsStore? = null,
    private val embeddingService: MemoryEmbeddingService? = null,
    private val manualConsolidation: ManualMemoryConsolidation? = null,
    private val currentSettingsProvider: (() -> Settings?)? = null,
    coroutineScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope = coroutineScope ?: viewModelScope

    val searchQuery = MutableStateFlow("")
    val selectedStatus = MutableStateFlow<String?>(null)

    val selfOnly = MutableStateFlow(false)

    private val _revisions = MutableStateFlow<List<MemoryRevisionEntity>>(emptyList())
    val revisions: StateFlow<List<MemoryRevisionEntity>> = _revisions.asStateFlow()

    private val _activeCardForHistory = MutableStateFlow<MemoryCardEntity?>(null)
    val activeCardForHistory: StateFlow<MemoryCardEntity?> = _activeCardForHistory.asStateFlow()

    val dailyNotes: StateFlow<List<MemoryDailyNoteEntity>> = repository.getDailyNotesFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val failedConsolidationRuns: StateFlow<List<MemoryConsolidationRunEntity>> =
        repository.getFailedConsolidationRunsFlow(ownerType, ownerId)
            .flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    val pendingProposals: StateFlow<List<MemoryProposalEntity>> = repository.getPendingProposalsFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val pendingFactAudits: StateFlow<List<MemoryFactAuditEntity>> = repository.getPendingFactAuditsFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val pendingMaintenanceTasks: StateFlow<List<MemoryMaintenanceTaskEntity>> = repository.getPendingMaintenanceTasksFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val pendingRelations: StateFlow<List<MemoryRelationEntity>> = repository.getPendingRelationsFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val pendingEProposals: StateFlow<List<MemoryEProposalEntity>> = repository.getPendingEProposalsFlow(ownerType, ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    // 以提议目标卡 id 为键，解析其当前有效版本（被取代时沿 supersededBy 链转投）；解析失败时保留原卡供 UI 标记失效
    val pendingEProposalCards: StateFlow<Map<String, MemoryCardEntity?>> = pendingEProposals
        .mapLatest { proposals ->
            val ids = proposals.map { it.memoryCardId }.filter { it.isNotBlank() }.distinct()
            if (ids.isEmpty()) {
                emptyMap<String, MemoryCardEntity?>()
            } else {
                ids.associateWith { id -> repository.resolveCurrentCard(id) ?: repository.getCardById(id) }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    val pendingProposalCards: StateFlow<Map<String, MemoryCardEntity>> = pendingProposals
        .mapLatest { proposals ->
            val ids = proposals.mapNotNull { it.targetId }.filter { it.isNotBlank() }.distinct()
            ids
        }
        .flatMapLatest { ids ->
            repository.getCardsByIdsFlow(ids).mapLatest { cards -> cards.associateBy { it.id } }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    @OptIn(ExperimentalCoroutinesApi::class)
    val pendingRelationCards: StateFlow<Map<String, MemoryCardEntity>> = pendingRelations
        .mapLatest { rels ->
            val ids = rels.flatMap { listOf(it.sourceCardId, it.targetCardId) }.distinct()
            if (ids.isEmpty()) {
                emptyMap()
            } else {
                repository.getCardsByIds(ids).associateBy { it.id }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    val pendingFactAuditCards: StateFlow<Map<String, MemoryCardEntity>> = pendingFactAudits
        .mapLatest { audits ->
            val ids = audits.flatMap { listOfNotNull(it.existingCardId, it.candidateCardId) }.distinct()
            ids
        }
        .flatMapLatest { ids ->
            repository.getCardsByIdsFlow(ids).mapLatest { cards -> cards.associateBy { it.id } }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    val maintenanceTargets: StateFlow<Map<String, String>> = pendingMaintenanceTasks
        .mapLatest { tasks ->
            tasks.associate { task ->
                val description = when (task.targetType) {
                    "CARD" -> repository.getCardById(task.targetId)?.content
                    "EXPERIENCE" -> if (task.isOrphanExperienceSuggestion) {
                        repository.getExperiencesByCardId(task.targetId)
                            .filter {
                                it.ownerType == ownerType && it.ownerId == ownerId &&
                                    it.status == MemoryExperienceCoordinateEntity.STATUS_CURRENT
                            }
                            .joinToString("\n\n") { it.meaning }
                            .ifBlank { "没有活跃经验" }
                    } else {
                        repository.getCardById(task.targetId)?.content
                    }
                    "PROPOSAL" -> repository.getPendingProposals(ownerType, ownerId)
                        .firstOrNull { it.id == task.targetId }?.let { "${it.title}\n${it.content}" }
                    "TIMELINE" -> repository.getTimeline(task.targetId)?.let { "${it.title}\n${it.summary}" }
                    "FACT_KEY" -> "事实键：${task.targetId}"
                    else -> null
                }
                task.id to (description ?: "目标已移除或未找到（${task.targetType}：${task.targetId}）")
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    private val localConsolidationState = MutableStateFlow(ManualConsolidationState())
    private val assistantConsolidation = manualConsolidation.takeIf { ownerType == MemoryConstants.OWNER_TYPE_ASSISTANT }
    val consolidationState = assistantConsolidation?.observe(ownerId) ?: localConsolidationState.asStateFlow()

    val cards: StateFlow<List<MemoryCardEntity>> = combine(
        searchQuery,
        selectedStatus,
        selfOnly,
    ) { query, status, self ->
        Triple(query.trim(), status, self)
    }.flatMapLatest { (query, status, self) ->
        val results = if (query.isEmpty()) {
            repository.getCardsFlow(ownerType, ownerId, status)
        } else {
            flow { emit(repository.search(query, ownerType, ownerId, status?.let { listOf(it) })) }
        }
        if (self) results.map { cards -> cards.filter { it.category == MemoryConstants.CATEGORY_SELF } }
        else results
    }.flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val userProfile: StateFlow<MemoryUserProfileEntity?> = repository.getUserProfileFlow(ownerId)
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, null)

    fun saveUserProfile(content: String, expectedRevision: Int) {
        if (ownerType != MemoryConstants.OWNER_TYPE_ASSISTANT) return
        scope.launch(Dispatchers.IO) {
            repository.saveUserProfile(ownerId, expectedRevision, content, MemoryConstants.ACTOR_MANUAL)
        }
    }

    fun reviewUserProfile(expectedRevision: Int, approve: Boolean) {
        if (ownerType != MemoryConstants.OWNER_TYPE_ASSISTANT) return
        scope.launch(Dispatchers.IO) {
            repository.reviewUserProfile(ownerId, expectedRevision, approve)
        }
    }

    val profileDraftSaveFailure: StateFlow<MemoryMaintenanceTaskEntity?> = repository
        .getPendingMaintenanceTasksFlow(ownerType, ownerId)
        .map { tasks ->
            tasks.firstOrNull { it.taskType == "PROFILE_DRAFT_SAVE_FAILED" && it.targetType == "USER_PROFILE" && it.targetId == ownerId }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, null)

    fun retrySaveUserProfileDraft(task: MemoryMaintenanceTaskEntity) {
        if (ownerType != MemoryConstants.OWNER_TYPE_ASSISTANT) return
        scope.launch(Dispatchers.IO) {
            try {
                val current = repository.getUserProfile(ownerId)
                val expectedRevision = current?.revision ?: 0
                val metadata = ProfileDraftMetadataJson.parse(task.metadata)
                val success = repository.proposeUserProfile(
                    ownerId = ownerId,
                    expectedRevision = expectedRevision,
                    content = task.suggestion,
                    sourceMessageIds = emptyList(),
                    sourceCardIds = emptyList(),
                    sourceMessageRefsJson = metadata.sourceMessageRefsJson,
                    sourceCardRefsJson = metadata.sourceCardRefsJson,
                )
                if (success) {
                    repository.resolveMaintenanceTask(task.id, "RESOLVED", MemoryConstants.ACTOR_USER)
                }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    fun dismissProfileDraftSaveFailure(taskId: String) {
        scope.launch(Dispatchers.IO) {
            repository.resolveMaintenanceTask(taskId, "DISMISSED", MemoryConstants.ACTOR_USER)
        }
    }

    val alwaysInjectSelfCards: StateFlow<List<MemoryCardEntity>> = repository
        .getCardsFlow(ownerType, ownerId, MemoryConstants.STATUS_ACTIVE)
        .mapLatest { activeCards ->
            activeCards.filter {
                it.category == MemoryConstants.CATEGORY_SELF && it.alwaysInject
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val cardExperiences: StateFlow<Map<String, MemoryExperienceCoordinateEntity>> = cards
        .mapLatest { cardList ->
            if (cardList.isEmpty()) {
                emptyMap()
            } else {
                repository.getCurrentExperiencesForCards(cardList.map { it.id }).associateBy { it.memoryCardId }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    private fun triggerSyncEmbedding(card: MemoryCardEntity) {
        val service = embeddingService ?: return
        val settings = currentSettingsProvider?.invoke() ?: settingsStore?.settingsFlow?.value ?: return
        if (ownerType == MemoryConstants.OWNER_TYPE_ASSISTANT) {
            val assistant = settings.assistants.firstOrNull { it.id.toString() == ownerId }
            val modelId = assistant?.memoryEmbeddingModelId ?: return
            service.enqueueSyncCard(card, modelId, settings)
        } else if (ownerType == MemoryConstants.OWNER_TYPE_GLOBAL) {
            val modelIds = settings.assistants
                .filter { it.effectiveMemoryMode == MemoryMode.LOCAL_V1 && it.useGlobalMemory && it.memoryEmbeddingModelId != null }
                .mapNotNull { it.memoryEmbeddingModelId }
                .distinct()
            modelIds.forEach { modelId ->
                service.enqueueSyncCard(card, modelId, settings)
            }
        }
    }

    fun createCard(
        content: String,
        category: String,
        factKey: String?,
        alwaysInject: Boolean = false,
    ) {
        scope.launch(Dispatchers.IO) {
            val card = repository.createCard(
                ownerType = ownerType,
                ownerId = ownerId,
                content = content,
                category = category,
                factKey = factKey,
                alwaysInject = alwaysInject,
                actor = MemoryConstants.ACTOR_MANUAL,
                reason = "手动创建",
            )
            triggerSyncEmbedding(card)
        }
    }

    fun updateCard(
        id: String,
        expectedRevision: Int,
        content: String,
        category: String,
        factKey: String?,
        alwaysInject: Boolean? = null,
    ) {
        scope.launch(Dispatchers.IO) {
            val updated = repository.updateCard(
                id = id,
                expectedRevision = expectedRevision,
                content = content,
                category = category,
                factKey = factKey,
                actor = MemoryConstants.ACTOR_MANUAL,
                reason = "手动编辑",
            )
            val finalCard = if (alwaysInject != null && updated.category == MemoryConstants.CATEGORY_SELF && updated.status == MemoryConstants.STATUS_ACTIVE && updated.alwaysInject != alwaysInject) {
                repository.setSelfAlwaysInject(id, alwaysInject)
            } else {
                updated
            }
            triggerSyncEmbedding(finalCard)
        }
    }

    fun setSelfAlwaysInject(cardId: String, enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.setSelfAlwaysInject(cardId, enabled)
            }
        }
    }

    fun approveReviewCard(cardId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val approved = repository.approveReviewCard(cardId, actor = MemoryConstants.ACTOR_USER)
                triggerSyncEmbedding(approved)
            }
        }
    }

    fun archiveCard(id: String, expectedRevision: Int) {
        scope.launch(Dispatchers.IO) {
            try {
                repository.archiveCard(
                    id = id,
                    expectedRevision = expectedRevision,
                    actor = MemoryConstants.ACTOR_MANUAL,
                    reason = "手动归档",
                )
            } catch (_: RevisionConflictException) {
                val latest = repository.getCardById(id) ?: return@launch
                try {
                    repository.archiveCard(
                        id = id,
                        expectedRevision = latest.revision,
                        actor = MemoryConstants.ACTOR_MANUAL,
                        reason = "手动归档",
                    )
                } catch (_: RevisionConflictException) {
                    return@launch
                }
            }
            embeddingService?.cancelSyncJob(id)
        }
    }

    fun restoreCard(id: String, expectedRevision: Int) {
        scope.launch(Dispatchers.IO) {
            val restored = repository.restoreCard(
                id = id,
                expectedRevision = expectedRevision,
                actor = MemoryConstants.ACTOR_MANUAL,
                reason = "手动恢复",
            )
            triggerSyncEmbedding(restored)
        }
    }

    fun deletePermanently(id: String) {
        scope.launch(Dispatchers.IO) {
            repository.deletePermanently(id)
            embeddingService?.cancelSyncJob(id)
        }
    }

    fun showHistory(card: MemoryCardEntity) {
        _activeCardForHistory.value = card
        scope.launch(Dispatchers.IO) {
            _revisions.value = repository.getRevisions(card.id)
        }
    }

    fun dismissHistory() {
        _activeCardForHistory.value = null
        _revisions.value = emptyList()
    }

    fun consolidateDate(
        date: String = MemoryDateUtils.getYesterdayMemoryDate(),
        force: Boolean = true,
    ) {
        if (ownerType != MemoryConstants.OWNER_TYPE_ASSISTANT) {
            localConsolidationState.value = ManualConsolidationState(message = "每日整理仅支持助手专属记忆")
            return
        }
        assistantConsolidation?.start(ownerId, date, force)
    }

    fun deleteDailyNote(memoryDate: String) {
        scope.launch(Dispatchers.IO) {
            repository.deleteDailyNote(ownerId, memoryDate)
        }
    }

    fun approveProposal(proposalId: String) {
        scope.launch(Dispatchers.IO) {
            val card = repository.approveProposal(proposalId, actor = MemoryConstants.ACTOR_USER)
            if (card != null) {
                triggerSyncEmbedding(card)
            }
        }
    }

    fun rejectProposal(proposalId: String, reason: String? = null) {
        scope.launch(Dispatchers.IO) {
            repository.rejectProposal(proposalId, reason ?: "用户手动忽略")
        }
    }

    fun resolveFactAudit(auditId: String, resolution: String) {
        scope.launch(Dispatchers.IO) {
            repository.resolveFactAudit(auditId, resolution, resolvedBy = MemoryConstants.ACTOR_USER)
        }
    }

    fun resolveMaintenanceTask(taskId: String, status: String = "RESOLVED") {
        scope.launch(Dispatchers.IO) {
            repository.resolveMaintenanceTask(taskId, status, resolvedBy = MemoryConstants.ACTOR_USER)
        }
    }

    fun observeActiveMemoryCards() = repository.getCardsFlow(ownerType, ownerId, MemoryConstants.STATUS_ACTIVE)

    fun addExistingMemoryToEmptyTimeline(task: MemoryMaintenanceTaskEntity, cardId: String, onResult: (String?) -> Unit) {
        runMaintenanceAction(onResult) {
            repository.addExistingMemoryToEmptyTimeline(task, cardId)
            null
        }
    }

    fun splitOversizedTimeline(task: MemoryMaintenanceTaskEntity, onResult: (String?) -> Unit) {
        runMaintenanceAction(onResult) {
            val count = repository.splitOversizedTimeline(task)
            loadMemoryMapData()
            "已拆分为 ${count} 条时间线"
        }
    }

    fun saveEmptyTimelineAsMemory(
        task: MemoryMaintenanceTaskEntity,
        content: String,
        category: String,
        factKey: String?,
        alwaysInject: Boolean,
        onResult: (String?) -> Unit,
    ) {
        runMaintenanceAction(onResult) {
            val card = repository.saveEmptyTimelineAsMemory(task, content, category, factKey, alwaysInject)
            triggerSyncEmbedding(card)
            null
        }
    }

    fun archiveOrphanExperiences(task: MemoryMaintenanceTaskEntity, onResult: (String?) -> Unit) {
        runMaintenanceAction(onResult) {
            repository.archiveOrphanExperiences(task)
            null
        }
    }

    private fun runMaintenanceAction(onResult: (String?) -> Unit, action: suspend () -> String?) {
        scope.launch(Dispatchers.IO) {
            val message = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                e.message ?: "整理操作未完成"
            } catch (_: Exception) {
                "整理操作失败，请重试"
            }
            withContext(Dispatchers.Main) { onResult(message) }
        }
    }

    fun approveRelation(id: String) {
        scope.launch(Dispatchers.IO) {
            repository.approveRelation(id)
        }
    }

    fun rejectRelation(id: String) {
        scope.launch(Dispatchers.IO) {
            repository.rejectRelation(id)
        }
    }

    suspend fun getCardRelations(cardId: String): List<MemoryRelationEntity> = withContext(Dispatchers.IO) {
        repository.getCardRelations(cardId)
    }

    suspend fun getCardsByIds(ids: List<String>): List<MemoryCardEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList() else repository.getCardsByIds(ids)
    }

    fun clearConsolidationMessage() {
        assistantConsolidation?.clearMessage(ownerId)
        localConsolidationState.value = ManualConsolidationState()
    }

    suspend fun getActiveTimelines(): List<MemoryTimelineEntity> = withContext(Dispatchers.IO) {
        repository.getActiveTimelines(ownerType, ownerId)
    }

    suspend fun getCardTimeline(cardId: String): MemoryTimelineEntity? = withContext(Dispatchers.IO) {
        val members = repository.getCardRelations(cardId) // check timeline members
        val tlMember = repository.getActiveTimelines(ownerType, ownerId).firstOrNull { tl ->
            repository.getTimelineCards(tl.id).any { it.id == cardId }
        }
        tlMember
    }

    fun createTimeline(title: String, summary: String = "", onCreated: ((MemoryTimelineEntity) -> Unit)? = null) {
        if (title.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val existing = repository.getTimelineByTitle(ownerType, ownerId, title.trim())
            val tl = existing ?: repository.createTimeline(
                ownerType = ownerType,
                ownerId = ownerId,
                title = title.trim(),
                summary = summary.trim(),
            )
            withContext(Dispatchers.Main) {
                onCreated?.invoke(tl)
            }
        }
    }

    fun assignCardToTimeline(timelineId: String, cardId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.addCardToTimeline(timelineId, cardId)
            }
        }
    }

    fun removeCardFromTimeline(timelineId: String, cardId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.removeCardFromTimeline(timelineId, cardId)
            }
        }
    }

    fun acceptEProposal(proposalId: Long, priority: Int? = null, meaning: String? = null) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.acceptEProposal(proposalId, eInitialPriority = priority, meaning = meaning)
            }
        }
    }

    fun rejectEProposal(proposalId: Long) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.rejectEProposal(proposalId)
            }
        }
    }

    private val _mapUiState = MutableStateFlow(MemoryMapUiState())
    val mapUiState: StateFlow<MemoryMapUiState> = _mapUiState.asStateFlow()

    private var cachedMapCards: List<MemoryCardEntity> = emptyList()
    private var cachedMapRelations: List<MemoryRelationEntity> = emptyList()

    fun loadMemoryMapData() {
        scope.launch(Dispatchers.IO) {
            _mapUiState.update { it.copy(isLoading = true) }
            try {
                val allCards = repository.getAllCards(ownerType, ownerId)
                    .filter { it.ownerType == ownerType && it.ownerId == ownerId }
                val cardMap = allCards.associateBy { it.id }

                val activeTimelines = repository.getActiveTimelines(ownerType, ownerId)
                    .filter { it.ownerType == ownerType && it.ownerId == ownerId && it.status == MemoryConstants.STATUS_ACTIVE }

                val timelinesWithCards = activeTimelines.map { tl ->
                    val rawCards = repository.getTimelineCards(tl.id)
                    val validCards = rawCards.filter { card ->
                        card.ownerType == ownerType && card.ownerId == ownerId && cardMap.containsKey(card.id)
                    }.sortedBy { it.validFrom ?: it.createdAt }
                    MemoryTimelineWithCards(timeline = tl, cards = validCards)
                }

                val rawRelations = repository.getAllRelations(ownerType, ownerId)
                val validRelations = rawRelations.filter { rel ->
                    rel.ownerType == ownerType && rel.ownerId == ownerId &&
                        (rel.status == MemoryConstants.RELATION_STATUS_ACTIVE || rel.status == MemoryConstants.RELATION_STATUS_REVIEW) &&
                        cardMap.containsKey(rel.sourceCardId) && cardMap.containsKey(rel.targetCardId)
                }

                cachedMapCards = allCards
                cachedMapRelations = validRelations

                val currentCenterId = _mapUiState.value.selectedCenterCardId
                val effectiveCenterCard = when {
                    currentCenterId != null && cardMap.containsKey(currentCenterId) -> cardMap[currentCenterId]
                    allCards.isNotEmpty() -> allCards.first()
                    else -> null
                }
                val effectiveCenterId = effectiveCenterCard?.id

                val oneHopRels = computeOneHopRelations(effectiveCenterId, cardMap, validRelations)

                val factCards = allCards.filter { !it.factKey.isNullOrBlank() }
                val evolutionChains = factCards.groupBy { it.factKey!!.trim() }
                    .map { (factKey, groupCards) ->
                        val historyCards = groupCards.filter {
                            it.status == MemoryConstants.STATUS_SUPERSEDED ||
                                it.status == MemoryConstants.STATUS_ARCHIVED ||
                                it.status == "EXPIRED"
                        }.sortedBy { it.validFrom ?: it.createdAt }

                        val currentCards = groupCards.filter {
                            it.status == MemoryConstants.STATUS_ACTIVE
                        }.sortedBy { it.validFrom ?: it.createdAt }

                        val pendingCards = groupCards.filter {
                            it.status == MemoryConstants.STATUS_REVIEW ||
                                it.status == "PENDING"
                        }.sortedBy { it.validFrom ?: it.createdAt }

                        MemoryFactEvolutionChain(
                            factKey = factKey,
                            historyCards = historyCards,
                            currentCards = currentCards,
                            pendingCards = pendingCards,
                        )
                    }.sortedBy { it.factKey }

                _mapUiState.update {
                    it.copy(
                        isLoading = false,
                        timelines = timelinesWithCards,
                        allCards = allCards,
                        selectedCenterCardId = effectiveCenterId,
                        selectedCenterCard = effectiveCenterCard,
                        oneHopRelations = oneHopRels,
                        factEvolutionChains = evolutionChains,
                    )
                }
            } catch (e: Exception) {
                _mapUiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun selectCenterCard(cardId: String?) {
        val cardMap = cachedMapCards.associateBy { it.id }
        val centerCard = cardId?.let { cardMap[it] }
        val effectiveId = centerCard?.id
        val oneHop = computeOneHopRelations(effectiveId, cardMap, cachedMapRelations)
        _mapUiState.update {
            it.copy(
                selectedCenterCardId = effectiveId,
                selectedCenterCard = centerCard,
                oneHopRelations = oneHop,
            )
        }
    }

    private fun computeOneHopRelations(
        centerCardId: String?,
        cardMap: Map<String, MemoryCardEntity>,
        relations: List<MemoryRelationEntity>,
    ): List<MemoryOneHopRelation> {
        if (centerCardId == null) return emptyList()
        val centerCard = cardMap[centerCardId] ?: return emptyList()

        return relations.mapNotNull { rel ->
            if (rel.sourceCardId == centerCardId) {
                val target = cardMap[rel.targetCardId] ?: return@mapNotNull null
                MemoryOneHopRelation(
                    relation = rel,
                    sourceCard = centerCard,
                    targetCard = target,
                    isOutgoing = true,
                )
            } else if (rel.targetCardId == centerCardId) {
                val source = cardMap[rel.sourceCardId] ?: return@mapNotNull null
                MemoryOneHopRelation(
                    relation = rel,
                    sourceCard = source,
                    targetCard = centerCard,
                    isOutgoing = false,
                )
            } else null
        }
    }
}

data class MemoryTimelineWithCards(
    val timeline: MemoryTimelineEntity,
    val cards: List<MemoryCardEntity>,
)

data class MemoryOneHopRelation(
    val relation: MemoryRelationEntity,
    val sourceCard: MemoryCardEntity,
    val targetCard: MemoryCardEntity,
    val isOutgoing: Boolean,
)

data class MemoryFactEvolutionChain(
    val factKey: String,
    val historyCards: List<MemoryCardEntity>,
    val currentCards: List<MemoryCardEntity>,
    val pendingCards: List<MemoryCardEntity>,
)

data class MemoryMapUiState(
    val isLoading: Boolean = false,
    val timelines: List<MemoryTimelineWithCards> = emptyList(),
    val allCards: List<MemoryCardEntity> = emptyList(),
    val selectedCenterCardId: String? = null,
    val selectedCenterCard: MemoryCardEntity? = null,
    val oneHopRelations: List<MemoryOneHopRelation> = emptyList(),
    val factEvolutionChains: List<MemoryFactEvolutionChain> = emptyList(),
)
