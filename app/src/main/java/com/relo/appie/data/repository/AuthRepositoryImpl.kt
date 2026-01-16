package com.relo.appie.data.repository

import android.net.Uri
import com.relo.appie.data.remote.dto.ContractorDto
import com.relo.appie.data.remote.dto.toContractor
import com.relo.appie.domain.model.Contractor
import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.util.Resource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.relo.appie.util.ImageCompressor
import java.net.InetSocketAddress
import java.net.Socket

class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    @ApplicationContext private val context: Context
) : AuthRepository {

    companion object {
        private const val CONTRACTORS_COLLECTION = "contractors"
        private const val PROFILE_PHOTOS_PATH = "profile_photos"
    }

    /**
     * Check if email already exists in the system
     */
    override suspend fun checkEmailExists(email: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        try {
            val query = firestore.collection(CONTRACTORS_COLLECTION)
                .whereEqualTo("email", email.lowercase().trim())
                .limit(1)
                .get()
                .await()
            emit(Resource.Success(!query.isEmpty))
        } catch (e: Exception) {
            android.util.Log.e("AuthRepo", "Email check error: ${e.message}")
            emit(Resource.Error("Failed to validate email: ${e.message}"))
        }
    }

    /**
     * Check if phone already exists in the system
     */
    override suspend fun checkPhoneExists(phone: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        try {
            // Normalize phone number (remove spaces, dashes)
            val normalizedPhone = phone.replace(Regex("[\\s-]"), "")
            val query = firestore.collection(CONTRACTORS_COLLECTION)
                .whereEqualTo("phone", normalizedPhone)
                .limit(1)
                .get()
                .await()
            emit(Resource.Success(!query.isEmpty))
        } catch (e: Exception) {
            android.util.Log.e("AuthRepo", "Phone check error: ${e.message}")
            emit(Resource.Error("Failed to validate phone: ${e.message}"))
        }
    }


    /**
     * Register user with phone number + password
     * Uses dummy email strategy for Firebase Auth compatibility
     */
    override suspend fun registerWithPhone(
        name: String,
        phone: String,
        password: String
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())
        try {
            val normalizedPhone = phone.replace(Regex("[\\s-]"), "")
            val dummyEmail = "$normalizedPhone@appie.local"
            
            // Create Firebase Auth account
            val authResult = auth.createUserWithEmailAndPassword(dummyEmail, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Failed to create user")

            val contractorId = generateContractorId()

            val contractor = Contractor(
                uid = uid,
                contractorId = contractorId,
                name = name,
                email = "",
                phone = normalizedPhone,
                role = "contractor",
                profilePhoto = "",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            // Store to Firestore
            firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .set(contractor)
                .await()
            
            // CRITICAL: Prevent auto-login
            auth.signOut()

            emit(Resource.Success(contractor))
        } catch (e: Exception) {
            android.util.Log.e("AuthRepo", "Phone registration error: ${e.message}")
            emit(Resource.Error("Registration failed: ${e.message}"))
        }
    }

    override suspend fun registerContractor(
        name: String,
        email: String,
        phone: String,
        password: String,
        profilePhoto: Uri?
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            // Relaxed timeout to 30s to handle slow networks and heavier background tasks
            val authResult = kotlinx.coroutines.withTimeout(30000) {
                auth.createUserWithEmailAndPassword(email, password).await()
            }
            val uid = authResult.user?.uid ?: throw Exception("Failed to create user")

            val contractorId = generateContractorId()

            val photoUrl = if (profilePhoto != null) {
                uploadProfilePhoto(uid, profilePhoto)
            } else {
                ""
            }

            val contractor = Contractor(
                uid = uid,
                contractorId = contractorId,
                name = name,
                email = email,
                phone = phone,
                role = "contractor",
                profilePhoto = photoUrl,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            // Firestore write with timeout to prevent infinite loading
            kotlinx.coroutines.withTimeout(15000) {
                firestore.collection(CONTRACTORS_COLLECTION)
                    .document(uid)
                    .set(contractor)
                    .await()
            }
            
            android.util.Log.d("AuthRepo", "✅ Contractor registered successfully: $uid")

            emit(Resource.Success(contractor))

        } catch (e: com.google.firebase.FirebaseNetworkException) {
            android.util.Log.e("AuthRepo", "Network Error during registration", e)
            emit(Resource.Error("Network Error: ${e.message ?: "Check your connection"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            emit(Resource.Error("Email Collision: ${e.message ?: "Email already in use"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
            emit(Resource.Error("Invalid Credentials: ${e.message ?: "Check your email/password"}"))
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            android.util.Log.e("AuthRepo", "Registration Timed out (30s)")
            emit(Resource.Error("Registration timed out. Please try again."))
        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("AuthRepo", "Registration Error: ${e.javaClass.simpleName} - ${e.message}")
            emit(Resource.Error("Registration Error: ${e.message ?: "Unknown error occurred"}"))
        }
    }

    override suspend fun loginWithEmail(
        email: String,
        password: String
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            // LOGIN TIMEOUT: 30s for robustness (standard for mobile auth)
            val authResult = kotlinx.coroutines.withTimeout(30000) {
                auth.signInWithEmailAndPassword(email, password).await()
            }
            val uid = authResult.user?.uid ?: throw Exception("Authentication failed")

            // RESTORED: Fetch full contractor data from Firestore
            val contractorDoc = firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .get()
                .await()

            if (!contractorDoc.exists()) {
                auth.signOut()
                throw Exception("Contractor account not found")
            }

            val contractorDto = contractorDoc.toObject(ContractorDto::class.java)
                ?: throw Exception("Failed to parse contractor data")

            val contractor = contractorDto.toContractor()

            if (contractor.role != "contractor") {
                auth.signOut()
                throw Exception("Access denied: Not a contractor account")
            }
            
            // Subscribe to FCM topics for push notifications
            // Manager subscribes to their own global chat topic to receive companion messages
            com.relo.appie.data.service.MessagingService.subscribeToTopics(
                userId = uid,
                managerId = uid, // Manager's own ID
                projectIds = emptyList() // Projects subscribed separately
            )
            android.util.Log.d("AuthRepo", "✅ Manager subscribed to FCM topics")

            emit(Resource.Success(contractor))

        } catch (e: com.google.firebase.FirebaseNetworkException) {
            android.util.Log.e("AuthRepo", "Network Error during login", e)
            emit(Resource.Error("Network Error: ${e.message ?: "Check your connection"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) {
            emit(Resource.Error("Account issue: ${e.message ?: "User not found"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
            emit(Resource.Error("Auth Error: ${e.message ?: "Invalid password/email"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            emit(Resource.Error("Email Collision: ${e.message ?: "Email already in use"}"))
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            android.util.Log.e("AuthRepo", "Login Timed out (30s)")
            emit(Resource.Error("Login timed out. Please check your network and try again."))
        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("AuthRepo", "Login Error: ${e.javaClass.simpleName} - ${e.message}")
            emit(Resource.Error("Login failed: ${e.message ?: "Unknown error occurred"}"))
        }
    }

    override suspend fun loginWithContractorId(
        contractorId: String,
        password: String
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            val querySnapshot = firestore.collection(CONTRACTORS_COLLECTION)
                .whereEqualTo("contractorId", contractorId)
                .limit(1)
                .get()
                .await()

            if (querySnapshot.isEmpty) {
                throw Exception("Contractor ID not found")
            }

            val contractorDoc = querySnapshot.documents.first()
            val email = contractorDoc.getString("email")
                ?: throw Exception("Invalid contractor data")

            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Authentication failed")

            val contractorDto = contractorDoc.toObject(ContractorDto::class.java)
                ?: throw Exception("Failed to parse contractor data")

            val contractor = contractorDto.toContractor()
            
            // Subscribe to FCM topics for push notifications
            com.relo.appie.data.service.MessagingService.subscribeToTopics(
                userId = uid,
                managerId = uid,
                projectIds = emptyList()
            )
            android.util.Log.d("AuthRepo", "✅ Manager subscribed to FCM topics (contractorId login)")

            emit(Resource.Success(contractor))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Login failed"))
        }
    }

    override fun getCurrentContractor(): Flow<Contractor?> = callbackFlow {
        val authStateListener = FirebaseAuth.AuthStateListener { auth ->
            val currentUser = auth.currentUser
            if (currentUser == null) {
                trySend(null)
                return@AuthStateListener
            }

            firestore.collection(CONTRACTORS_COLLECTION)
                .document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val contractorDto = document.toObject(ContractorDto::class.java)
                        trySend(contractorDto?.toContractor())
                    } else {
                        trySend(null)
                    }
                }
                .addOnFailureListener {
                    trySend(null)
                }
        }

        auth.addAuthStateListener(authStateListener)

        awaitClose {
            auth.removeAuthStateListener(authStateListener)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }

    override fun isLoggedIn(): Boolean {
        return auth.currentUser != null
    }

    override suspend fun updateProfilePhoto(uri: Uri): Flow<Resource<String>> = flow {
        emit(Resource.Loading())

        try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")
            
            val photoUrl = uploadProfilePhoto(uid, uri)

            firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .update(
                    mapOf(
                        "profilePhoto" to photoUrl,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            emit(Resource.Success(photoUrl))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update photo"))
        }
    }

    override suspend fun updateContractorProfile(contractor: Contractor): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            val uid = auth.currentUser?.uid ?: throw Exception("Not authenticated")

            val updatedContractor = contractor.copy(
                updatedAt = System.currentTimeMillis()
            )

            firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .set(updatedContractor)
                .await()

            emit(Resource.Success(updatedContractor))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update profile"))
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())

        try {
            auth.sendPasswordResetEmail(email).await()
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to send reset email"))
        }
    }

    override suspend fun deleteAccount(): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        try {
            val user = auth.currentUser
            if (user != null) {
                // Delete from Firestore
                firestore.collection(CONTRACTORS_COLLECTION).document(user.uid).delete().await()
                // Delete Auth account
                user.delete().await()
                emit(Resource.Success(true))
            } else {
                emit(Resource.Error("No user logged in"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete account"))
        }
    }

    private suspend fun generateContractorId(): String {
        var contractorId: String
        var exists = true

        while (exists) {
            contractorId = "CON-${UUID.randomUUID().toString().substring(0, 6).uppercase()}"

            val query = firestore.collection(CONTRACTORS_COLLECTION)
                .whereEqualTo("contractorId", contractorId)
                .limit(1)
                .get()
                .await()

            exists = !query.isEmpty
            if (!exists) return contractorId
        }

        throw Exception("Failed to generate unique contractor ID")
    }

    private suspend fun uploadProfilePhoto(uid: String, uri: Uri): String {
        // Compress image before upload (reduces ~5MB to ~100KB)
        val compressedUri = ImageCompressor.compressImage(context, uri)
        
        val fileName = "$uid-${System.currentTimeMillis()}.jpg"
        val storageRef = storage.reference
            .child(PROFILE_PHOTOS_PATH)
            .child(fileName)

        storageRef.putFile(compressedUri).await()
        return storageRef.downloadUrl.await().toString()
    }
    
    override suspend fun loginWithGoogle(idToken: String): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())
        android.util.Log.d("AuthRepo", "🔐 Starting Google Sign-In with token...")
        
        try {
            // LOGIN TIMEOUT: Increased to 30s for robustness
            val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
            android.util.Log.d("AuthRepo", "🔐 Got Firebase credential, signing in...")
            
            val authResult = kotlinx.coroutines.withTimeout(30000) {
                auth.signInWithCredential(credential).await()
            }
            
            val user = authResult.user ?: throw Exception("User is null")
            val uid = user.uid
            val isNewUser = authResult.additionalUserInfo?.isNewUser ?: false
            
            android.util.Log.d("AuthRepo", "🔐 Firebase auth success! UID: $uid, isNewUser: $isNewUser")
            
            // Check if contractor profile exists in Firestore
            val existingDoc = firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .get()
                .await()
            
            val contractor: Contractor
            
            if (existingDoc.exists()) {
                // Existing user - load from Firestore
                android.util.Log.d("AuthRepo", "🔐 Found existing contractor profile")
                val contractorDto = existingDoc.toObject(ContractorDto::class.java)
                    ?: throw Exception("Failed to parse contractor data")
                contractor = contractorDto.toContractor()
            } else {
                // New user - create contractor profile in Firestore
                android.util.Log.d("AuthRepo", "🔐 Creating new contractor profile...")
                val contractorId = generateContractorId()
                
                contractor = Contractor(
                    uid = uid,
                    contractorId = contractorId,
                    name = user.displayName ?: "Google User",
                    email = user.email ?: "",
                    phone = user.phoneNumber ?: "",
                    role = "contractor",
                    profilePhoto = user.photoUrl?.toString() ?: "",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                
                // Save to Firestore
                firestore.collection(CONTRACTORS_COLLECTION)
                    .document(uid)
                    .set(contractor)
                    .await()
                
                android.util.Log.d("AuthRepo", "🔐 New contractor profile saved to Firestore")
            }
            
            android.util.Log.d("AuthRepo", "✅ Google Sign-In complete! Emitting Success...")
            emit(Resource.Success(contractor))
            
        } catch (e: com.google.firebase.FirebaseNetworkException) {
            android.util.Log.e("AuthRepo", "Google Login Network Error", e)
            emit(Resource.Error("Network Error: ${e.message ?: "Check your connection"}"))
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) {
            emit(Resource.Error("Account Issue: ${e.message ?: "User not found"}"))
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            android.util.Log.e("AuthRepo", "Google Login Timed out (30s)")
            emit(Resource.Error("Google login timed out. Please try again."))
        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("AuthRepo", "Google Login Error: ${e.javaClass.simpleName} - ${e.message}")
            emit(Resource.Error("Google Sign-In Error: ${e.message ?: "Unknown error occurred"}"))
        }
    }
}
