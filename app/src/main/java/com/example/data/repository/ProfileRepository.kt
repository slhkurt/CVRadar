package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CareerNote
import com.example.data.model.CareerNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSender
import com.example.data.model.CvGenerationResult
import com.example.data.model.CvVersionSummary
import com.example.data.model.EducationItem
import com.example.data.model.EducationItemType
import com.example.data.model.ExperienceItem
import com.example.data.model.ImportedCvData
import com.example.data.model.JobRecommendation
import com.example.data.model.ProjectItem
import com.example.data.model.TextEncodingUtil
import com.example.data.model.UserProfile
import com.example.data.model.WorkPreference
import com.example.util.firebase.OperationType
import com.example.util.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProfileRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val json = Json { ignoreUnknownKeys = true }

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Devam etmek için Google ile giriş yapmalısınız.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Aktif kullanıcı değişti; işlem iptal edildi.")
        }
        return uid
    }

    private fun <T> Flow<T>.handleFirestoreStreamErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.GET, path)
        )
    }

    fun observeExperiences(userId: String): Flow<List<ExperienceItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/experiences"
        emitAll(
            db.collection("users").document(uid).collection("experiences")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExperienceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeProjects(userId: String): Flow<List<ProjectItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeEducations(userId: String): Flow<List<EducationItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/educations"
        emitAll(
            db.collection("users").document(uid).collection("educations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EducationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCvVersions(userId: String): Flow<List<CvVersionSummary>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/cvVersions"
        emitAll(
            db.collection("users").document(uid).collection("cvVersions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CvVersionSummary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCareerNotes(userId: String): Flow<List<CareerNote>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/careerNotes"
        emitAll(
            db.collection("users").document(uid).collection("careerNotes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CareerNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/chatMessages"
        emitAll(
            db.collection("users").document(uid).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureProfileInitialized(
        userId: String,
        defaultName: String,
        defaultEmail: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultName.trim().ifBlank { "CVRadar Kullanıcısı" }.take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to defaultEmail.trim().take(150),
                    "phone" to "",
                    "city" to "",
                    "headline" to "",
                    "workPreference" to WorkPreference.HYBRID.name,
                    "linkedinUrl" to "",
                    "portfolioUrl" to "",
                    "githubUrl" to "",
                    "summaryNote" to "",
                    "skills" to emptyList<String>(),
                    "asciiModeEnabled" to false,
                    "freeAiMessagesUsed" to 0L,
                    "chatUnlockExpiresAtEpochMs" to 0L,
                    "adProgressCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(profile: UserProfile): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId(profile.userId)
            val cleanName = profile.fullName.trim().ifBlank { "CVRadar Kullanıcısı" }.take(100)
            val cleanSkills = profile.skills.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(80)
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "email" to profile.email.trim().take(150),
                    "phone" to profile.phone.trim().take(40),
                    "city" to profile.city.trim().take(80),
                    "headline" to profile.headline.trim().take(120),
                    "workPreference" to WorkPreference.fromCode(profile.workPreference).name,
                    "linkedinUrl" to TextEncodingUtil.normalizeLinkedInUrl(profile.linkedinUrl).take(250),
                    "portfolioUrl" to profile.portfolioUrl.trim().take(250),
                    "githubUrl" to profile.githubUrl.trim().take(250),
                    "summaryNote" to profile.summaryNote.trim().take(1000),
                    "skills" to cleanSkills,
                    "asciiModeEnabled" to profile.asciiModeEnabled,
                    "freeAiMessagesUsed" to profile.freeAiMessagesUsed.coerceIn(0L, 1000L),
                    "chatUnlockExpiresAtEpochMs" to profile.chatUnlockExpiresAtEpochMs.coerceAtLeast(0L),
                    "adProgressCount" to profile.adProgressCount.coerceIn(0L, 2L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "email" to profile.email.trim().take(150),
                        "phone" to profile.phone.trim().take(40),
                        "city" to profile.city.trim().take(80),
                        "headline" to profile.headline.trim().take(120),
                        "workPreference" to WorkPreference.fromCode(profile.workPreference).name,
                        "linkedinUrl" to TextEncodingUtil.normalizeLinkedInUrl(profile.linkedinUrl).take(250),
                        "portfolioUrl" to profile.portfolioUrl.trim().take(250),
                        "githubUrl" to profile.githubUrl.trim().take(250),
                        "summaryNote" to profile.summaryNote.trim().take(1000),
                        "skills" to cleanSkills,
                        "asciiModeEnabled" to profile.asciiModeEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAsciiMode(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "asciiModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChatQuota(
        userId: String,
        freeAiMessagesUsed: Long,
        chatUnlockExpiresAtEpochMs: Long,
        adProgressCount: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "freeAiMessagesUsed" to freeAiMessagesUsed.coerceIn(0L, 1000L),
                    "chatUnlockExpiresAtEpochMs" to chatUnlockExpiresAtEpochMs.coerceAtLeast(0L),
                    "adProgressCount" to adProgressCount.coerceIn(0L, 2L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExperience(userId: String, item: ExperienceItem): Result<Unit> {
        val col = db.collection("users").document(userId).collection("experiences")
        val isNew = item.id.isBlank()
        val docRef = if (isNew) col.document() else col.document(item.id)
        return try {
            val uid = requireUserId(userId)
            val role = item.roleTitle.trim().take(120)
            val company = item.company.trim().take(120)
            require(role.isNotEmpty() && company.isNotEmpty()) {
                "Pozisyon ve kurum adı zorunludur."
            }
            val cleanTools = item.tools.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(40)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "roleTitle" to role,
                        "company" to company,
                        "dateRange" to item.dateRange.trim().take(80),
                        "location" to item.location.trim().take(80),
                        "responsibilities" to item.responsibilities.trim().take(2500),
                        "tools" to cleanTools,
                        "metrics" to item.metrics.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "roleTitle" to role,
                        "company" to company,
                        "dateRange" to item.dateRange.trim().take(80),
                        "location" to item.location.trim().take(80),
                        "responsibilities" to item.responsibilities.trim().take(2500),
                        "tools" to cleanTools,
                        "metrics" to item.metrics.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteExperience(userId: String, id: String): Result<Unit> {
        val path = "users/$userId/experiences/$id"
        return try {
            val uid = requireUserId(userId)
            require(id.isNotBlank()) { "Geçersiz deneyim kimliği." }
            db.collection("users").document(uid).collection("experiences").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProject(userId: String, item: ProjectItem): Result<Unit> {
        val col = db.collection("users").document(userId).collection("projects")
        val isNew = item.id.isBlank()
        val docRef = if (isNew) col.document() else col.document(item.id)
        return try {
            val uid = requireUserId(userId)
            val name = item.name.trim().take(120)
            require(name.isNotEmpty()) { "Proje adı zorunludur." }
            val cleanTech = item.technologies.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(40)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "role" to item.role.trim().take(80),
                        "dateRange" to item.dateRange.trim().take(80),
                        "description" to item.description.trim().take(2000),
                        "technologies" to cleanTech,
                        "impact" to item.impact.trim().take(800),
                        "linkUrl" to item.linkUrl.trim().take(250),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "role" to item.role.trim().take(80),
                        "dateRange" to item.dateRange.trim().take(80),
                        "description" to item.description.trim().take(2000),
                        "technologies" to cleanTech,
                        "impact" to item.impact.trim().take(800),
                        "linkUrl" to item.linkUrl.trim().take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, id: String): Result<Unit> {
        val path = "users/$userId/projects/$id"
        return try {
            val uid = requireUserId(userId)
            require(id.isNotBlank()) { "Geçersiz proje kimliği." }
            db.collection("users").document(uid).collection("projects").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEducation(userId: String, item: EducationItem): Result<Unit> {
        val col = db.collection("users").document(userId).collection("educations")
        val isNew = item.id.isBlank()
        val docRef = if (isNew) col.document() else col.document(item.id)
        return try {
            val uid = requireUserId(userId)
            val inst = item.institution.trim().take(150)
            val degree = item.degreeOrCertificate.trim().take(150)
            require(inst.isNotEmpty() && degree.isNotEmpty()) {
                "Kurum ve derece/sertifika adı zorunludur."
            }
            val type = EducationItemType.fromCode(item.itemType).name
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "institution" to inst,
                        "degreeOrCertificate" to degree,
                        "fieldOfStudy" to item.fieldOfStudy.trim().take(120),
                        "dateRange" to item.dateRange.trim().take(80),
                        "itemType" to type,
                        "details" to item.details.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "institution" to inst,
                        "degreeOrCertificate" to degree,
                        "fieldOfStudy" to item.fieldOfStudy.trim().take(120),
                        "dateRange" to item.dateRange.trim().take(80),
                        "itemType" to type,
                        "details" to item.details.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteEducation(userId: String, id: String): Result<Unit> {
        val path = "users/$userId/educations/$id"
        return try {
            val uid = requireUserId(userId)
            require(id.isNotBlank()) { "Geçersiz eğitim kimliği." }
            db.collection("users").document(uid).collection("educations").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importExtractedDataToPool(
        userId: String,
        currentProfile: UserProfile?,
        imported: ImportedCvData
    ): Result<Unit> {
        return try {
            val uid = requireUserId(userId)
            val base = currentProfile ?: UserProfile(userId = uid)
            val mergedSkills = (base.skills + imported.skills)
                .map { it.trim().take(60) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(80)

            val updatedProfile = base.copy(
                userId = uid,
                fullName = imported.fullName.ifBlank { base.fullName },
                email = imported.email.ifBlank { base.email },
                phone = imported.phone.ifBlank { base.phone },
                city = imported.city.ifBlank { base.city },
                headline = imported.headline.ifBlank { base.headline },
                linkedinUrl = imported.linkedinUrl.ifBlank { base.linkedinUrl },
                portfolioUrl = imported.portfolioUrl.ifBlank { base.portfolioUrl },
                githubUrl = imported.githubUrl.ifBlank { base.githubUrl },
                summaryNote = imported.summaryNote.ifBlank { base.summaryNote },
                skills = mergedSkills
            )
            updateUserProfile(updatedProfile).getOrThrow()

            imported.experiences.forEach { exp ->
                if (exp.roleTitle.isNotBlank() && exp.company.isNotBlank()) {
                    saveExperience(
                        uid,
                        ExperienceItem(
                            userId = uid,
                            roleTitle = exp.roleTitle,
                            company = exp.company,
                            dateRange = exp.dateRange,
                            location = exp.location,
                            responsibilities = exp.responsibilities,
                            tools = exp.tools,
                            metrics = exp.metrics
                        )
                    ).getOrThrow()
                }
            }

            imported.projects.forEach { proj ->
                if (proj.name.isNotBlank()) {
                    saveProject(
                        uid,
                        ProjectItem(
                            userId = uid,
                            name = proj.name,
                            role = proj.role,
                            dateRange = proj.dateRange,
                            description = proj.description,
                            technologies = proj.technologies,
                            impact = proj.impact,
                            linkUrl = proj.linkUrl
                        )
                    ).getOrThrow()
                }
            }

            imported.educations.forEach { edu ->
                if (edu.institution.isNotBlank() && edu.degreeOrCertificate.isNotBlank()) {
                    saveEducation(
                        uid,
                        EducationItem(
                            userId = uid,
                            institution = edu.institution,
                            degreeOrCertificate = edu.degreeOrCertificate,
                            fieldOfStudy = edu.fieldOfStudy,
                            dateRange = edu.dateRange,
                            itemType = edu.itemType.name,
                            details = edu.details
                        )
                    ).getOrThrow()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun saveCvVersion(userId: String, result: CvGenerationResult): Result<String> {
        val col = db.collection("users").document(userId).collection("cvVersions")
        val docRef = if (result.versionId.isBlank()) col.document() else col.document(result.versionId)
        return try {
            val uid = requireUserId(userId)
            val tipsJson = json.encodeToString(result.interviewTips).take(8000)
            val payload = mapOf(
                "userId" to uid,
                "targetRole" to result.targetRole.trim().ifBlank { "Hedef Pozisyon" }.take(120),
                "targetLevel" to result.targetLevel.trim().take(60),
                "languageCode" to result.languageCode.trim().ifBlank { "tr" }.take(30),
                "languageLabel" to result.languageLabel.trim().ifBlank { "Türkçe" }.take(50),
                "focusMode" to result.focusMode.name,
                "atsScore" to result.breakdown.overallScore.coerceIn(0, 100).toLong(),
                "keywordScore" to result.breakdown.keywordMatchScore.coerceIn(0, 100).toLong(),
                "structureScore" to result.breakdown.parsabilityStructureScore.coerceIn(0, 100).toLong(),
                "roleClarityScore" to result.breakdown.roleClarityScore.coerceIn(0, 100).toLong(),
                "completenessScore" to result.breakdown.completenessRecencyScore.coerceIn(0, 100).toLong(),
                "cvText" to result.cvText.trim().take(15000),
                "coverMessage" to result.coverMessage.trim().take(3000),
                "matchedKeywords" to result.matchedKeywords.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(40),
                "missingKeywords" to result.missingKeywords.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(40),
                "improvementTips" to result.improvementTips.map { it.trim().take(250) }.filter { it.isNotEmpty() }.take(20),
                "interviewTipsJson" to tipsJson,
                "jobPostingSnippet" to result.jobPostingSnippet.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCvVersion(userId: String, versionId: String): Result<Unit> {
        val path = "users/$userId/cvVersions/$versionId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("cvVersions").document(versionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCareerNote(userId: String, note: CareerNote): Result<Unit> {
        val col = db.collection("users").document(userId).collection("careerNotes")
        val isNew = note.id.isBlank()
        val docRef = if (isNew) col.document() else col.document(note.id)
        return try {
            val uid = requireUserId(userId)
            val title = note.title.trim().take(120)
            val content = note.content.trim().take(3000)
            require(title.isNotEmpty() && content.isNotEmpty()) {
                "Not başlığı ve içeriği boş bırakılamaz."
            }
            val category = CareerNoteCategory.fromCode(note.category).name
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "content" to content,
                        "category" to category,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to title,
                        "content" to content,
                        "category" to category,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCareerNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/careerNotes/$noteId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("careerNotes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChatMessage(userId: String, sender: ChatSender, text: String): Result<Unit> {
        val col = db.collection("users").document(userId).collection("chatMessages")
        val docRef = col.document()
        return try {
            val uid = requireUserId(userId)
            val cleanText = text.trim().take(12000)
            require(cleanText.isNotEmpty()) { "Boş mesaj kaydedilemez." }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "sender" to sender.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val subCollections = listOf(
                "experiences",
                "projects",
                "educations",
                "cvVersions",
                "careerNotes",
                "chatMessages",
                "recommendedJobs"
            )
            for (sub in subCollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            val currentName = auth.currentUser?.displayName?.ifBlank { "CVRadar Kullanıcısı" } ?: "CVRadar Kullanıcısı"
            val currentEmail = auth.currentUser?.email.orEmpty()
            userDoc.update(
                mapOf(
                    "fullName" to currentName.take(100),
                    "email" to currentEmail.take(150),
                    "phone" to "",
                    "city" to "",
                    "headline" to "",
                    "workPreference" to WorkPreference.HYBRID.name,
                    "linkedinUrl" to "",
                    "portfolioUrl" to "",
                    "githubUrl" to "",
                    "summaryNote" to "",
                    "skills" to emptyList<String>(),
                    "asciiModeEnabled" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
