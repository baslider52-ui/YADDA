package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.brand.TamiraBrandConfig
import com.example.core.util.DateUtils
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.ExpiryProduct
import com.example.data.model.NotificationCategory
import com.example.data.model.ProductStatus
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.SubscriptionItem
import com.example.data.model.SubscriptionStatus
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface TamiraRepositoryPort {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeWarranties(userId: String): Flow<List<WarrantyItem>>
    fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>>
    fun observeProducts(userId: String): Flow<List<ExpiryProduct>>
    fun observeNotifications(userId: String): Flow<List<AppNotificationItem>>
    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit>
    suspend fun updateUserProfile(
        displayName: String,
        currency: CurrencyCode,
        themeMode: ThemePreference,
        notificationsEnabled: Boolean,
        warrantyAlertsEnabled: Boolean,
        subscriptionAlertsEnabled: Boolean,
        expiryAlertsEnabled: Boolean,
        notificationHour: Int,
        notificationMinute: Int
    ): Result<Unit>
    suspend fun updateFcmToken(token: String): Result<Unit>
    suspend fun saveWarranty(item: WarrantyItem): Result<String>
    suspend fun deleteWarranty(itemId: String): Result<Unit>
    suspend fun saveSubscription(item: SubscriptionItem): Result<String>
    suspend fun confirmSubscriptionPayment(item: SubscriptionItem): Result<Unit>
    suspend fun toggleSubscriptionStatus(item: SubscriptionItem): Result<Unit>
    suspend fun deleteSubscription(subscriptionId: String): Result<Unit>
    suspend fun saveProduct(product: ExpiryProduct): Result<String>
    suspend fun adjustProductQuantity(productId: String, newQuantity: Long): Result<Unit>
    suspend fun markProductConsumed(productId: String, consumed: Boolean = true): Result<Unit>
    suspend fun deleteProduct(productId: String): Result<Unit>
    suspend fun markNotificationRead(notificationId: String): Result<Unit>
    suspend fun deleteNotification(notificationId: String): Result<Unit>
    suspend fun deleteAllUserData(): Result<Unit>
}

class TamiraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : TamiraRepositoryPort {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "İşlem yapmadan önce Google ile giriş yapılmalıdır." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId boş olamaz" }
        val docRef = userDoc(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    override fun observeWarranties(userId: String): Flow<List<WarrantyItem>> =
        observeSubcollection(userId, "warranties", WarrantyItem::class.java)

    override fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> =
        observeSubcollection(userId, "subscriptions", SubscriptionItem::class.java)

    override fun observeProducts(userId: String): Flow<List<ExpiryProduct>> =
        observeSubcollection(userId, "products", ExpiryProduct::class.java)

    override fun observeNotifications(userId: String): Flow<List<AppNotificationItem>> =
        observeSubcollection(userId, "notifications", AppNotificationItem::class.java)

    private fun <T : Any> observeSubcollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "userId boş olamaz" }
        val colRef = userDoc(userId).collection(subcollection)
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Oturum kimliği uyuşmuyor." }
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = (user.displayName?.trim().takeIf { !it.isNullOrBlank() } ?: "YADDA Kullanıcısı")
                    .take(80)
                val email = user.email?.trim()?.take(120)
                val photoUrl = user.photoUrl?.toString()?.take(500)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    if (!email.isNullOrBlank()) put("email", email)
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl)
                    put("currency", TamiraBrandConfig.DEFAULT_CURRENCY)
                    put("themeMode", ThemePreference.SYSTEM.name)
                    put("timezone", TamiraBrandConfig.DEFAULT_TIMEZONE)
                    put("notificationsEnabled", true)
                    put("warrantyAlertsEnabled", true)
                    put("subscriptionAlertsEnabled", true)
                    put("expiryAlertsEnabled", true)
                    put("notificationHour", 9L)
                    put("notificationMinute", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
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

    override suspend fun updateUserProfile(
        displayName: String,
        currency: CurrencyCode,
        themeMode: ThemePreference,
        notificationsEnabled: Boolean,
        warrantyAlertsEnabled: Boolean,
        subscriptionAlertsEnabled: Boolean,
        expiryAlertsEnabled: Boolean,
        notificationHour: Int,
        notificationMinute: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Ad soyad boş olamaz." }
            val docRef = userDoc(uid)
            docPath = docRef.path
            val payload = mapOf(
                "displayName" to cleanName,
                "currency" to currency.code,
                "themeMode" to themeMode.name,
                "timezone" to TamiraBrandConfig.DEFAULT_TIMEZONE,
                "notificationsEnabled" to notificationsEnabled,
                "warrantyAlertsEnabled" to warrantyAlertsEnabled,
                "subscriptionAlertsEnabled" to subscriptionAlertsEnabled,
                "expiryAlertsEnabled" to expiryAlertsEnabled,
                "notificationHour" to notificationHour.coerceIn(0, 23).toLong(),
                "notificationMinute" to notificationMinute.coerceIn(0, 59).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            // Keep FirebaseAuth displayName synced too (best effort)
            auth.currentUser?.let { firebaseUser ->
                if (firebaseUser.displayName != cleanName) {
                    val req = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    runCatching { firebaseUser.updateProfile(req).await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val cleanToken = token.trim().take(500)
        if (cleanToken.isEmpty()) return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            userDoc(uid).update(
                mapOf(
                    "fcmToken" to cleanToken,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- WARRANTIES ---

    override suspend fun saveWarranty(item: WarrantyItem): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/warranties"
        return try {
            val uid = requireUserId()
            val cleanName = item.productName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Ürün adı zorunludur." }
            require(item.purchaseDateMillis > 0L) { "Satın alma tarihi seçilmelidir." }
            val months = item.warrantyMonths.coerceIn(1L, 240L)
            val endMillis = if (item.warrantyEndDateMillis > 0L) {
                item.warrantyEndDateMillis
            } else {
                DateUtils.addMonthsToMillis(item.purchaseDateMillis, months.toInt())
            }
            val isNew = item.id.isBlank()
            val colRef = userDoc(uid).collection("warranties")
            val docRef = if (isNew) colRef.document() else colRef.document(item.id)
            docPath = docRef.path

            val historyList = if (isNew) {
                listOf("${DateUtils.formatIsoDate()}|Garanti kaydı oluşturuldu")
            } else {
                (item.historyEntries + "${DateUtils.formatIsoDate()}|Garanti bilgileri güncellendi").takeLast(30)
            }

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "productName" to cleanName,
                    "brand" to item.brand.trim().take(80),
                    "model" to item.model.trim().take(100),
                    "category" to item.category.trim().ifEmpty { "Diğer" }.take(60),
                    "purchaseDateMillis" to item.purchaseDateMillis,
                    "warrantyMonths" to months,
                    "warrantyEndDateMillis" to endMillis,
                    "price" to item.price.coerceAtLeast(0.0),
                    "currency" to CurrencyCode.fromRaw(item.currency).code,
                    "storeName" to item.storeName.trim().take(100),
                    "invoiceNumber" to item.invoiceNumber.trim().take(80),
                    "serialNumber" to item.serialNumber.trim().take(100),
                    "barcode" to item.barcode.trim().take(80),
                    "invoiceUri" to item.invoiceUri.trim().take(1000),
                    "productImageUri" to item.productImageUri.trim().take(1000),
                    "notes" to item.notes.trim().take(500),
                    "historyEntries" to historyList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "productName" to cleanName,
                    "brand" to item.brand.trim().take(80),
                    "model" to item.model.trim().take(100),
                    "category" to item.category.trim().ifEmpty { "Diğer" }.take(60),
                    "purchaseDateMillis" to item.purchaseDateMillis,
                    "warrantyMonths" to months,
                    "warrantyEndDateMillis" to endMillis,
                    "price" to item.price.coerceAtLeast(0.0),
                    "currency" to CurrencyCode.fromRaw(item.currency).code,
                    "storeName" to item.storeName.trim().take(100),
                    "invoiceNumber" to item.invoiceNumber.trim().take(80),
                    "serialNumber" to item.serialNumber.trim().take(100),
                    "barcode" to item.barcode.trim().take(80),
                    "invoiceUri" to item.invoiceUri.trim().take(1000),
                    "productImageUri" to item.productImageUri.trim().take(1000),
                    "notes" to item.notes.trim().take(500),
                    "historyEntries" to historyList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (item.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteWarranty(itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/warranties/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val docRef = userDoc(uid).collection("warranties").document(itemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SUBSCRIPTIONS ---

    override suspend fun saveSubscription(item: SubscriptionItem): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subscriptions"
        return try {
            val uid = requireUserId()
            val cleanName = item.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Abonelik adı zorunludur." }
            require(item.nextPaymentDateMillis > 0L) { "Sonraki ödeme tarihi zorunludur." }
            val freq = SubscriptionFrequency.fromRaw(item.frequency)
            val customDays = item.customIntervalDays.coerceIn(1L, 3650L)
            val status = SubscriptionStatus.fromRaw(item.status)
            val currency = CurrencyCode.fromRaw(item.currency)
            val isNew = item.id.isBlank()
            val colRef = userDoc(uid).collection("subscriptions")
            val docRef = if (isNew) colRef.document() else colRef.document(item.id)
            docPath = docRef.path

            val historyList = if (isNew) {
                listOf("${DateUtils.formatIsoDate()}|${item.amount}|${currency.code}|Abonelik eklendi")
            } else {
                (item.paymentHistory + "${DateUtils.formatIsoDate()}|${item.amount}|${currency.code}|Abonelik güncellendi").takeLast(60)
            }

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "provider" to item.provider.trim().take(100),
                    "planName" to item.planName.trim().take(80),
                    "iconKey" to item.iconKey.trim().ifEmpty { "default" }.take(40),
                    "amount" to item.amount.coerceAtLeast(0.0),
                    "currency" to currency.code,
                    "frequency" to freq.name,
                    "customIntervalDays" to customDays,
                    "lastPaymentDateMillis" to item.lastPaymentDateMillis.coerceAtLeast(0L),
                    "nextPaymentDateMillis" to item.nextPaymentDateMillis,
                    "startDateMillis" to item.startDateMillis.coerceAtLeast(0L),
                    "trialEndDateMillis" to item.trialEndDateMillis.coerceAtLeast(0L),
                    "paymentMethodLabel" to item.paymentMethodLabel.trim().take(60),
                    "category" to item.category.trim().ifEmpty { "Diğer" }.take(60),
                    "notes" to item.notes.trim().take(500),
                    "status" to status.name,
                    "paymentHistory" to historyList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to cleanName,
                    "provider" to item.provider.trim().take(100),
                    "planName" to item.planName.trim().take(80),
                    "iconKey" to item.iconKey.trim().ifEmpty { "default" }.take(40),
                    "amount" to item.amount.coerceAtLeast(0.0),
                    "currency" to currency.code,
                    "frequency" to freq.name,
                    "customIntervalDays" to customDays,
                    "lastPaymentDateMillis" to item.lastPaymentDateMillis.coerceAtLeast(0L),
                    "nextPaymentDateMillis" to item.nextPaymentDateMillis,
                    "startDateMillis" to item.startDateMillis.coerceAtLeast(0L),
                    "trialEndDateMillis" to item.trialEndDateMillis.coerceAtLeast(0L),
                    "paymentMethodLabel" to item.paymentMethodLabel.trim().take(60),
                    "category" to item.category.trim().ifEmpty { "Diğer" }.take(60),
                    "notes" to item.notes.trim().take(500),
                    "status" to status.name,
                    "paymentHistory" to historyList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (item.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun confirmSubscriptionPayment(item: SubscriptionItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subscriptions/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank())
            val freq = SubscriptionFrequency.fromRaw(item.frequency)
            val paidDate = System.currentTimeMillis()
            val newNextDate = DateUtils.advancePaymentDate(
                currentPaymentMillis = item.nextPaymentDateMillis,
                frequency = freq,
                customIntervalDays = item.customIntervalDays.toInt()
            )
            val entry = "${DateUtils.formatIsoDate(paidDate)}|${item.amount}|${item.currency}|Ödeme onaylandı"
            val updatedHistory = (item.paymentHistory + entry).takeLast(60)
            val docRef = userDoc(uid).collection("subscriptions").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "lastPaymentDateMillis" to paidDate,
                    "nextPaymentDateMillis" to newNextDate,
                    "paymentHistory" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleSubscriptionStatus(item: SubscriptionItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subscriptions/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank())
            val current = SubscriptionStatus.fromRaw(item.status)
            val next = if (current == SubscriptionStatus.ACTIVE) SubscriptionStatus.CANCELLED else SubscriptionStatus.ACTIVE
            val label = if (next == SubscriptionStatus.CANCELLED) "Abonelik iptal edildi" else "Abonelik yeniden etkinleştirildi"
            val updatedHistory = (item.paymentHistory + "${DateUtils.formatIsoDate()}|${item.amount}|${item.currency}|$label").takeLast(60)
            val docRef = userDoc(uid).collection("subscriptions").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to next.name,
                    "paymentHistory" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteSubscription(subscriptionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subscriptions/$subscriptionId"
        return try {
            val uid = requireUserId()
            require(subscriptionId.isNotBlank())
            val docRef = userDoc(uid).collection("subscriptions").document(subscriptionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EXPIRY PRODUCTS ---

    override suspend fun saveProduct(product: ExpiryProduct): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val cleanName = product.name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Ürün adı zorunludur." }
            require(product.expiryDateMillis > 0L) { "Son kullanma tarihi seçilmelidir." }
            val qty = product.quantity.coerceIn(0L, 10000L)
            val status = ProductStatus.fromRaw(product.status)
            val isNew = product.id.isBlank()
            val colRef = userDoc(uid).collection("products")
            val docRef = if (isNew) colRef.document() else colRef.document(product.id)
            docPath = docRef.path

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "brand" to product.brand.trim().take(80),
                    "category" to product.category.trim().ifEmpty { "Diğer" }.take(60),
                    "imageUri" to product.imageUri.trim().take(1000),
                    "expiryDateMillis" to product.expiryDateMillis,
                    "productionDateMillis" to product.productionDateMillis.coerceAtLeast(0L),
                    "lotNumber" to product.lotNumber.trim().take(80),
                    "quantity" to qty,
                    "notes" to product.notes.trim().take(500),
                    "barcode" to product.barcode.trim().take(80),
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to cleanName,
                    "brand" to product.brand.trim().take(80),
                    "category" to product.category.trim().ifEmpty { "Diğer" }.take(60),
                    "imageUri" to product.imageUri.trim().take(1000),
                    "expiryDateMillis" to product.expiryDateMillis,
                    "productionDateMillis" to product.productionDateMillis.coerceAtLeast(0L),
                    "lotNumber" to product.lotNumber.trim().take(80),
                    "quantity" to qty,
                    "notes" to product.notes.trim().take(500),
                    "barcode" to product.barcode.trim().take(80),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (product.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun adjustProductQuantity(productId: String, newQuantity: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank())
            val docRef = userDoc(uid).collection("products").document(productId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "quantity" to newQuantity.coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markProductConsumed(productId: String, consumed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank())
            val docRef = userDoc(uid).collection("products").document(productId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to if (consumed) ProductStatus.CONSUMED.name else ProductStatus.ACTIVE.name,
                    "quantity" to if (consumed) 0L else 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(productId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank())
            val docRef = userDoc(uid).collection("products").document(productId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    suspend fun saveNotificationIfNew(
        title: String,
        message: String,
        category: NotificationCategory,
        relatedItemId: String,
        dedupeKey: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val safeDocId = dedupeKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        if (safeDocId.isEmpty()) return Result.success(Unit)
        val docRef = userDoc(uid).collection("notifications").document(safeDocId)
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(500),
                    "category" to category.name,
                    "relatedItemId" to relatedItemId.trim().take(128),
                    "dedupeKey" to dedupeKey.trim().take(160),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank())
            val docRef = userDoc(uid).collection("notifications").document(notificationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank())
            val docRef = userDoc(uid).collection("notifications").document(notificationId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAllUserData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val subcollections = listOf("warranties", "subscriptions", "products", "notifications")
            for (sub in subcollections) {
                val docs = userDoc(uid).collection(sub).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
