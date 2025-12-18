package com.relo.appie.data.repository

import android.net.Uri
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

class ContractorAuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage
) : AuthRepository {

    companion object {
        private const val CONTRACTORS_COLLECTION = "contractors"
        private const val PROFILE_PHOTOS_PATH = "profile_photos"
    }

    /**
     * Register Contractor with unique contractor ID
     */
    override suspend fun registerContractor(
        name: String,
        email: String,
        phone: String,
        password: String,
        profilePhoto: Uri?
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            // Create Firebase Auth account
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Failed to create user")

            // Generate unique contractor ID (format: CON-XXXXXX)
            val contractorId = generateContractorId()

            // Upload profile photo if provided
            val photoUrl = if (profilePhoto != null) {
                uploadProfilePhoto(uid, profilePhoto)
            } else ""

            // Create contractor document
            val contractor = Contractor(
                uid = uid,
                contractorId = contractorId,
                name = name,
                email = email,
                phone = phone,
                profilePhoto = photoUrl,
                role = "contractor",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            // Save to Firestore
            firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .set(contractor)
                .await()

            emit(Resource.Success(contractor))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Registration failed"))
        }
    }

    /**
     * Login with Email + Password
     */
    override suspend fun loginWithEmail(
        email: String,
        password: String
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Authentication failed")

            // Fetch contractor document
            val contractorDoc = firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .get()
                .await()

            if (!contractorDoc.exists()) {
                auth.signOut()
                throw Exception("Contractor account not found")
            }

            val contractor = contractorDoc.toObject(Contractor::class.java)
                ?: throw Exception("Failed to parse contractor data")

            if (contractor.role != "contractor") {
                auth.signOut()
                throw Exception("Access denied: Not a contractor account")
            }

            emit(Resource.Success(contractor))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Login failed"))
        }
    }

    /**
     * Login with Contractor ID + Password
     */
    override suspend fun loginWithContractorId(
        contractorId: String,
        password: String
    ): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())

        try {
            // Find contractor by contractorId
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

            // Authenticate with email + password
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: throw Exception("Authentication failed")

            val contractor = contractorDoc.toObject(Contractor::class.java)
                ?: throw Exception("Failed to parse contractor data")

            emit(Resource.Success(contractor))

        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Login failed"))
        }
    }

    /**
     * Get current logged-in contractor
     */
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
                        val contractor = document.toObject(Contractor::class.java)
                        trySend(contractor)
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

    /**
     * Logout
     */
    override suspend fun logout() {
        auth.signOut()
    }

    /**
     * Check if user is logged in
     */
    override fun isLoggedIn(): Boolean {
        return auth.currentUser != null
    }

    /**
     * Update profile photo
     */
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

    /**
     * Update contractor profile
     */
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

    /**
     * Send password reset email
     */
    override suspend fun sendPasswordResetEmail(email: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())

        try {
            auth.sendPasswordResetEmail(email).await()
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to send reset email"))
        }
    }

    /**
     * Helper: Generate unique contractor ID
     */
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

    /**
     * Helper: Upload profile photo to Firebase Storage
     */
    private suspend fun uploadProfilePhoto(uid: String, uri: Uri): String {
        val fileName = "$uid-${System.currentTimeMillis()}.jpg"
        val storageRef = storage.reference
            .child(PROFILE_PHOTOS_PATH)
            .child(fileName)

        storageRef.putFile(uri).await()
        return storageRef.downloadUrl.await().toString()
    }
    
    /**
     * Login with Google Sign-In
     */
    override suspend fun loginWithGoogle(idToken: String): Flow<Resource<Contractor>> = flow {
        emit(Resource.Loading())
        
        try {
            // Sign in with Google credential
            val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val uid = authResult.user?.uid ?: throw Exception("Google authentication failed")
            val user = authResult.user ?: throw Exception("User is null")
            
            // Check if contractor profile exists
            val contractorDoc = firestore.collection(CONTRACTORS_COLLECTION)
                .document(uid)
                .get()
                .await()
            
            val contractor = if (contractorDoc.exists()) {
                // Existing user
                val existingContractor = contractorDoc.toObject(Contractor::class.java)
                    ?: throw Exception("Failed to parse contractor data")
                existingContractor
            } else {
                // New user - create profile
                val newContractor = Contractor(
                    uid = uid,
                    contractorId = generateContractorId(),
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
                    .set(newContractor)
                    .await()
                
                newContractor
            }
            
            emit(Resource.Success(contractor))
            
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Google sign-in failed"))
        }
    }
}
