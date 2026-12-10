package com.example.database

import com.example.core.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object ChronicleMappers {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    fun encodeStringList(list: List<String>): String =
        runCatching { stringListAdapter.toJson(list) }.getOrDefault("[]")

    fun decodeStringList(json: String): List<String> =
        runCatching { stringListAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())

    fun SessionEntity.toDomain(): Session = Session(
        id = id,
        title = title,
        worldName = worldName,
        worldSummary = worldSummary,
        openingSituation = openingSituation,
        status = runCatching { SessionStatus.valueOf(status) }.getOrDefault(SessionStatus.ACTIVE),
        activeBranchId = activeBranchId,
        branchName = branchName,
        lastMessagePreview = lastMessagePreview,
        draftInput = draftInput,
        totalPlayTimeMinutes = totalPlayTimeMinutes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        generationConfig = GenerationConfig(
            providerId = providerId,
            modelId = modelId,
            temperature = temperature,
            topP = topP,
            maxOutputTokens = maxOutputTokens,
            useStructuredJson = useStructuredJson,
            streamingEnabled = streamingEnabled,
            responseLength = runCatching { ResponseLength.valueOf(responseLength) }
                .getOrDefault(ResponseLength.ADAPTIVE),
            contextTokenLimit = contextTokenLimit
        )
    )

    fun Session.toEntity(): SessionEntity = SessionEntity(
        id = id,
        title = title,
        worldName = worldName,
        worldSummary = worldSummary,
        openingSituation = openingSituation,
        status = status.name,
        activeBranchId = activeBranchId,
        branchName = branchName,
        lastMessagePreview = lastMessagePreview,
        draftInput = draftInput,
        totalPlayTimeMinutes = totalPlayTimeMinutes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        providerId = generationConfig.providerId,
        modelId = generationConfig.modelId,
        temperature = generationConfig.temperature,
        topP = generationConfig.topP,
        maxOutputTokens = generationConfig.maxOutputTokens,
        useStructuredJson = generationConfig.useStructuredJson,
        streamingEnabled = generationConfig.streamingEnabled,
        responseLength = generationConfig.responseLength.name,
        contextTokenLimit = generationConfig.contextTokenLimit
    )

    fun CharacterEntity.toDomain(): CharacterProfile = CharacterProfile(
        id = id,
        sessionId = sessionId,
        name = name,
        age = age,
        appearance = appearance,
        origin = origin,
        biography = biography,
        avatarUri = avatarUri,
        traits = traits,
        temperament = temperament,
        psychology = psychology,
        behavior = behavior,
        emotionalTraits = emotionalTraits,
        speechStyle = speechStyle,
        attitudeToUser = attitudeToUser,
        trustSummary = trustSummary,
        affectionSummary = affectionSummary,
        conflicts = conflicts,
        npcRelationsSummary = npcRelationsSummary,
        abilities = abilities,
        skills = skills,
        strengths = strengths,
        extraInstructions = extraInstructions,
        behaviorRules = behaviorRules,
        restrictions = restrictions
    )

    fun CharacterProfile.toEntity(): CharacterEntity = CharacterEntity(
        id = id,
        sessionId = sessionId,
        name = name,
        age = age,
        appearance = appearance,
        origin = origin,
        biography = biography,
        avatarUri = avatarUri,
        traits = traits,
        temperament = temperament,
        psychology = psychology,
        behavior = behavior,
        emotionalTraits = emotionalTraits,
        speechStyle = speechStyle,
        attitudeToUser = attitudeToUser,
        trustSummary = trustSummary,
        affectionSummary = affectionSummary,
        conflicts = conflicts,
        npcRelationsSummary = npcRelationsSummary,
        abilities = abilities,
        skills = skills,
        strengths = strengths,
        extraInstructions = extraInstructions,
        behaviorRules = behaviorRules,
        restrictions = restrictions
    )

    fun CustomStatEntity.toDomain(): CustomStat = CustomStat(id, sessionId, name, value, min, max)
    fun CustomStat.toEntity(): CustomStatEntity = CustomStatEntity(id, sessionId, name, value, min, max)

    fun MessageEntity.toDomain(): Message = Message(
        id = id,
        sessionId = sessionId,
        branchId = branchId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.MODEL),
        content = content,
        sequenceOrder = sequenceOrder,
        worldChangeRecordId = worldChangeRecordId,
        tokenEstimate = tokenEstimate,
        isEdited = isEdited,
        createdAt = createdAt
    )

    fun Message.toEntity(): MessageEntity = MessageEntity(
        id = id,
        sessionId = sessionId,
        branchId = branchId,
        role = role.name,
        content = content,
        sequenceOrder = sequenceOrder,
        worldChangeRecordId = worldChangeRecordId,
        tokenEstimate = tokenEstimate,
        isEdited = isEdited,
        createdAt = createdAt
    )

    fun WorldStateEntity.toDomain(): WorldState = WorldState(
        sessionId = sessionId,
        worldName = worldName,
        overview = overview,
        worldTime = worldTime,
        atmosphere = atmosphere,
        activePlotSummary = activePlotSummary,
        compressedHistorySummary = compressedHistorySummary,
        updatedAt = updatedAt
    )

    fun WorldState.toEntity(): WorldStateEntity = WorldStateEntity(
        sessionId = sessionId,
        worldName = worldName,
        overview = overview,
        worldTime = worldTime,
        atmosphere = atmosphere,
        activePlotSummary = activePlotSummary,
        compressedHistorySummary = compressedHistorySummary,
        updatedAt = updatedAt
    )

    fun WorldEventEntity.toDomain(): WorldEvent = WorldEvent(
        id = id,
        sessionId = sessionId,
        worldDate = worldDate,
        type = runCatching { WorldEventType.valueOf(type) }.getOrDefault(WorldEventType.CONFIRMED),
        title = title,
        description = description,
        source = source,
        relatedEntities = decodeStringList(relatedEntitiesJson),
        isResolved = isResolved,
        createdAt = createdAt
    )

    fun WorldEvent.toEntity(): WorldEventEntity = WorldEventEntity(
        id = id,
        sessionId = sessionId,
        worldDate = worldDate,
        type = type.name,
        title = title,
        description = description,
        source = source,
        relatedEntitiesJson = encodeStringList(relatedEntities),
        isResolved = isResolved,
        createdAt = createdAt
    )

    fun NpcEntity.toDomain(): Npc = Npc(
        id = id,
        sessionId = sessionId,
        name = name,
        role = role,
        status = status,
        relationshipToUser = relationshipToUser,
        relationshipToHero = relationshipToHero,
        notes = notes,
        trustLevel = trustLevel,
        updatedAt = updatedAt
    )

    fun Npc.toEntity(): NpcEntity = NpcEntity(
        id = id,
        sessionId = sessionId,
        name = name,
        role = role,
        status = status,
        relationshipToUser = relationshipToUser,
        relationshipToHero = relationshipToHero,
        notes = notes,
        trustLevel = trustLevel,
        updatedAt = updatedAt
    )

    fun LocationEntity.toDomain(): LocationInfo = LocationInfo(
        id = id,
        sessionId = sessionId,
        name = name,
        description = description,
        currentState = currentState,
        activeEventsNote = activeEventsNote,
        isCurrent = isCurrent,
        updatedAt = updatedAt
    )

    fun LocationInfo.toEntity(): LocationEntity = LocationEntity(
        id = id,
        sessionId = sessionId,
        name = name,
        description = description,
        currentState = currentState,
        activeEventsNote = activeEventsNote,
        isCurrent = isCurrent,
        updatedAt = updatedAt
    )

    fun TimelineEntryEntity.toDomain(): TimelineEntry = TimelineEntry(
        id = id,
        sessionId = sessionId,
        worldDate = worldDate,
        title = title,
        summary = summary,
        orderIndex = orderIndex,
        relatedEntities = decodeStringList(relatedEntitiesJson),
        createdAt = createdAt
    )

    fun TimelineEntry.toEntity(): TimelineEntryEntity = TimelineEntryEntity(
        id = id,
        sessionId = sessionId,
        worldDate = worldDate,
        title = title,
        summary = summary,
        orderIndex = orderIndex,
        relatedEntitiesJson = encodeStringList(relatedEntities),
        createdAt = createdAt
    )

    fun MemoryFactEntity.toDomain(): MemoryFact = MemoryFact(
        id = id,
        sessionId = sessionId,
        category = category,
        fact = fact,
        importance = importance,
        isPinned = isPinned,
        keywords = decodeStringList(keywordsJson),
        sourceMessageId = sourceMessageId,
        createdAt = createdAt
    )

    fun MemoryFact.toEntity(): MemoryFactEntity = MemoryFactEntity(
        id = id,
        sessionId = sessionId,
        category = category,
        fact = fact,
        importance = importance,
        isPinned = isPinned,
        keywordsJson = encodeStringList(keywords),
        sourceMessageId = sourceMessageId,
        createdAt = createdAt
    )

    fun WorldChangeRecordEntity.toDomain(): WorldChangeRecord = WorldChangeRecord(
        id = id,
        sessionId = sessionId,
        messageId = messageId,
        worldDate = worldDate,
        changeType = changeType,
        description = description,
        source = source,
        relatedEntities = decodeStringList(relatedEntitiesJson),
        previousStateJson = previousStateJson,
        appliedPatchJson = appliedPatchJson,
        isReverted = isReverted,
        createdAt = createdAt
    )

    fun WorldChangeRecord.toEntity(): WorldChangeRecordEntity = WorldChangeRecordEntity(
        id = id,
        sessionId = sessionId,
        messageId = messageId,
        worldDate = worldDate,
        changeType = changeType,
        description = description,
        source = source,
        relatedEntitiesJson = encodeStringList(relatedEntities),
        previousStateJson = previousStateJson,
        appliedPatchJson = appliedPatchJson,
        isReverted = isReverted,
        createdAt = createdAt
    )

    fun SessionSnapshotEntity.toDomain(): SessionSnapshot = SessionSnapshot(
        id = id,
        sessionId = sessionId,
        name = name,
        branchId = branchId,
        description = description,
        messageCount = messageCount,
        worldTime = worldTime,
        payloadJson = payloadJson,
        createdAt = createdAt
    )

    fun SessionSnapshot.toEntity(): SessionSnapshotEntity = SessionSnapshotEntity(
        id = id,
        sessionId = sessionId,
        name = name,
        branchId = branchId,
        description = description,
        messageCount = messageCount,
        worldTime = worldTime,
        payloadJson = payloadJson,
        createdAt = createdAt
    )
}
