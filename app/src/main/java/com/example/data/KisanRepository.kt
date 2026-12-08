package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.FarmerChat
import com.example.model.FarmerPrivate
import com.example.model.FarmingType
import com.example.model.KisanPost
import com.example.model.MandiRate
import com.example.model.PostCategory
import com.example.model.PostComment
import com.example.model.PublicFarmer
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MobileAlreadyRegisteredException : IllegalStateException("Mobile number already registered")

class KisanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.guardFirestoreErrors(
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeMyProfile(uid: String): Flow<PublicFarmer?> {
        if (uid.isBlank()) return flow { emit(null) }
        val path = "publicFarmers/$uid"
        return db.collection("publicFarmers").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(PublicFarmer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .guardFirestoreErrors(OperationType.GET, path, uid)
    }

    fun observeMyPrivateInfo(uid: String): Flow<FarmerPrivate?> {
        if (uid.isBlank()) return flow { emit(null) }
        val path = "farmerPrivate/$uid"
        return db.collection("farmerPrivate").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(FarmerPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .guardFirestoreErrors(OperationType.GET, path, uid)
    }

    fun observePublicFarmers(uid: String): Flow<List<PublicFarmer>> {
        if (uid.isBlank()) return flow { emit(emptyList()) }
        val path = "publicFarmers"
        return db.collection(path)
            .whereEqualTo("accountStatus", "active")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PublicFarmer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    fun observePosts(uid: String): Flow<List<KisanPost>> {
        if (uid.isBlank()) return flow { emit(emptyList()) }
        val path = "posts"
        return db.collection(path)
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(KisanPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    fun observeComments(postId: String, uid: String): Flow<List<PostComment>> {
        if (uid.isBlank() || postId.isBlank()) return flow { emit(emptyList()) }
        val path = "posts/$postId/comments"
        return db.collection("posts").document(postId).collection("comments")
            .whereEqualTo("postVisibility", "community")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    fun observeMyChats(uid: String): Flow<List<FarmerChat>> {
        if (uid.isBlank()) return flow { emit(emptyList()) }
        val path = "chats"
        return db.collection(path)
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FarmerChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    fun observeChatMessages(chatId: String, uid: String): Flow<List<ChatMessage>> {
        if (uid.isBlank() || chatId.isBlank()) return flow { emit(emptyList()) }
        val path = "chats/$chatId/messages"
        return db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    fun observeMandiRates(uid: String): Flow<List<MandiRate>> {
        if (uid.isBlank()) return flow { emit(emptyList()) }
        val path = "mandiRates"
        return db.collection(path)
            .whereEqualTo("visibility", "public")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MandiRate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(OperationType.LIST, path, uid)
    }

    suspend fun completeFarmerOnboarding(
        displayName: String,
        digits10: String,
        state: String,
        district: String,
        village: String,
        crops: List<String>,
        farmSizeAcres: Double,
        farmingType: FarmingType,
        preferredLanguage: String,
        bio: String?
    ): Result<Unit> {
        var docPath = "publicFarmers"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            val cleanState = state.trim()
            val cleanDistrict = district.trim()
            val cleanVillage = village.trim()
            val cleanCrops = crops.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
            require(cleanName.length in 2..60) { "Name must be 2-60 characters" }
            require(digits10.matches(Regex("^[6-9][0-9]{9}$"))) { "Invalid 10-digit Indian mobile number" }
            require(cleanState.length in 2..50 && cleanDistrict.length in 2..50 && cleanVillage.length in 2..60) {
                "Invalid location details"
            }
            require(cleanCrops.isNotEmpty()) { "Select at least one crop" }
            require(farmSizeAcres > 0.0 && farmSizeAcres <= 10000.0) { "Invalid farm size" }

            val mobileKey = "91$digits10"
            val formattedPhone = "+91$digits10"
            val registryRef = db.collection("mobileRegistry").document(mobileKey)
            docPath = registryRef.path
            val existingRegistry = registryRef.get().await()
            if (existingRegistry.exists() && existingRegistry.getString("ownerUid") != uid) {
                throw MobileAlreadyRegisteredException()
            }

            val privateRef = db.collection("farmerPrivate").document(uid)
            val publicRef = db.collection("publicFarmers").document(uid)
            docPath = publicRef.path

            val cleanEmail = auth.currentUser?.email?.trim()?.take(120)?.takeIf { it.isNotBlank() }
            val cleanBio = bio?.trim()?.take(240)?.takeIf { it.isNotBlank() }

            val batch = db.batch()
            if (!existingRegistry.exists()) {
                batch.set(
                    registryRef,
                    mapOf(
                        "ownerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val privatePayload = mapOf(
                "userId" to uid,
                "mobileNumber" to formattedPhone,
                "email" to cleanEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(privateRef, privatePayload)

            val publicPayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "state" to cleanState,
                "district" to cleanDistrict,
                "village" to cleanVillage,
                "crops" to cleanCrops,
                "farmSizeAcres" to farmSizeAcres,
                "farmingType" to farmingType.name,
                "preferredLanguage" to preferredLanguage,
                "accountStatus" to "active",
                "mobileVerified" to true,
                "bio" to cleanBio,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(publicRef, publicPayload)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFarmerProfile(
        displayName: String,
        state: String,
        district: String,
        village: String,
        crops: List<String>,
        farmSizeAcres: Double,
        farmingType: FarmingType,
        preferredLanguage: String,
        bio: String?
    ): Result<Unit> {
        var docPath = "publicFarmers"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            val cleanCrops = crops.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
            require(cleanName.length in 2..60) { "Name must be 2-60 characters" }
            require(cleanCrops.isNotEmpty()) { "Select at least one crop" }
            require(farmSizeAcres > 0.0 && farmSizeAcres <= 10000.0) { "Invalid farm size" }

            val publicRef = db.collection("publicFarmers").document(uid)
            docPath = publicRef.path
            val updates = mapOf(
                "displayName" to cleanName,
                "state" to state.trim().take(50),
                "district" to district.trim().take(50),
                "village" to village.trim().take(60),
                "crops" to cleanCrops,
                "farmSizeAcres" to farmSizeAcres,
                "farmingType" to farmingType.name,
                "preferredLanguage" to preferredLanguage,
                "bio" to (bio?.trim()?.take(240) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            publicRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(languageCode: String): Result<Unit> {
        var docPath = "publicFarmers"
        return try {
            val uid = requireUserId()
            val publicRef = db.collection("publicFarmers").document(uid)
            docPath = publicRef.path
            val snap = publicRef.get().await()
            if (snap.exists()) {
                publicRef.update(
                    mapOf(
                        "preferredLanguage" to languageCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createPost(
        authorProfile: PublicFarmer,
        category: PostCategory,
        cropTag: String,
        content: String,
        imageBase64: String?
    ): Result<Unit> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            require(authorProfile.userId == uid) { "Author mismatch" }
            val cleanCrop = cropTag.trim().take(40)
            val cleanContent = content.trim().take(1500)
            require(cleanCrop.isNotEmpty()) { "Crop tag is required" }
            require(cleanContent.length >= 3) { "Post content is too short" }

            val postRef = db.collection("posts").document()
            docPath = postRef.path
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorProfile.displayName.take(60),
                "authorLocation" to authorProfile.locationLabel.take(80).ifBlank { "India" },
                "category" to category.name,
                "cropTag" to cleanCrop,
                "content" to cleanContent,
                "imageBase64" to imageBase64?.takeIf { it.isNotBlank() && it.length <= 150000 },
                "visibility" to "community",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            postRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        var docPath = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            val postRef = db.collection("posts").document(postId)
            docPath = postRef.path
            postRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun isPostLikedByMe(postId: String): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: return false
            val snap = db.collection("posts").document(postId)
                .collection("likes").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "posts/$postId/likes")
            false
        }
    }

    suspend fun togglePostLike(postId: String): Result<Boolean> {
        val docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(postId)
            val likeRef = postRef.collection("likes").document(uid)
            val likeSnap = likeRef.get().await()
            val postSnap = postRef.get().await()
            val currentLikes = postSnap.getLong("likesCount") ?: 0L
            val batch = db.batch()
            val nowLiked: Boolean
            if (likeSnap.exists()) {
                batch.delete(likeRef)
                if (currentLikes > 0L) {
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                nowLiked = false
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "postVisibility" to "community",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nowLiked = true
            }
            batch.commit().await()
            Result.success(nowLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(postId: String, authorProfile: PublicFarmer, text: String): Result<Unit> {
        val docPath = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to postId,
                    "postVisibility" to "community",
                    "authorId" to uid,
                    "authorName" to authorProfile.displayName.take(60),
                    "authorLocation" to authorProfile.locationLabel.take(80).ifBlank { "India" },
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateChat(myProfile: PublicFarmer, peerFarmer: PublicFarmer): Result<FarmerChat> {
        var docPath = "chats"
        return try {
            val uid = requireUserId()
            require(uid == myProfile.userId && uid != peerFarmer.userId)
            val sortedUids = listOf(myProfile.userId, peerFarmer.userId).sorted()
            val chatId = "${sortedUids[0]}_${sortedUids[1]}"
            val chatRef = db.collection("chats").document(chatId)
            docPath = chatRef.path
            val existing = chatRef.get().await()
            if (existing.exists()) {
                val chat = existing.toObject(FarmerChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: FarmerChat(
                        id = chatId,
                        participantUids = sortedUids,
                        userAId = sortedUids[0],
                        userAName = if (sortedUids[0] == myProfile.userId) myProfile.displayName else peerFarmer.displayName,
                        userBId = sortedUids[1],
                        userBName = if (sortedUids[1] == myProfile.userId) myProfile.displayName else peerFarmer.displayName
                    )
                Result.success(chat)
            } else {
                val userAName = if (sortedUids[0] == myProfile.userId) myProfile.displayName else peerFarmer.displayName
                val userBName = if (sortedUids[1] == myProfile.userId) myProfile.displayName else peerFarmer.displayName
                val payload = mapOf(
                    "participantUids" to sortedUids,
                    "userAId" to sortedUids[0],
                    "userAName" to userAName.take(60),
                    "userBId" to sortedUids[1],
                    "userBName" to userBName.take(60),
                    "lastMessage" to "",
                    "lastSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(payload).await()
                Result.success(
                    FarmerChat(
                        id = chatId,
                        participantUids = sortedUids,
                        userAId = sortedUids[0],
                        userAName = userAName,
                        userBId = sortedUids[1],
                        userBName = userBName,
                        lastMessage = "",
                        lastSenderId = uid
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        myProfile: PublicFarmer,
        participantUids: List<String>,
        text: String
    ): Result<Unit> {
        val docPath = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            require(participantUids.size == 2 && uid in participantUids)
            val chatRef = db.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "chatId" to chatId,
                    "senderId" to uid,
                    "senderName" to myProfile.displayName.take(60),
                    "participantUids" to participantUids,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to cleanText.take(500),
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reportMandiRate(
        cropName: String,
        mandiName: String,
        state: String,
        district: String,
        minPrice: Long,
        modalPrice: Long,
        maxPrice: Long,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        var docPath = "mandiRates"
        return try {
            val uid = requireUserId()
            require(cropName.trim().length in 2..50)
            require(mandiName.trim().length in 2..80)
            require(minPrice in 0L..500000L && maxPrice in minPrice..500000L && modalPrice in minPrice..maxPrice)

            val rateRef = db.collection("mandiRates").document()
            docPath = rateRef.path
            rateRef.set(
                mapOf(
                    "cropName" to cropName.trim().take(50),
                    "mandiName" to mandiName.trim().take(80),
                    "state" to state.trim().take(50),
                    "district" to district.trim().take(50),
                    "minPricePerQuintal" to minPrice,
                    "maxPricePerQuintal" to maxPrice,
                    "modalPricePerQuintal" to modalPrice,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "reportedByUid" to uid,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
