package com.relo.appie.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.relo.appie.data.attendance.AttendanceQueueManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NETWORK CONNECTIVITY OBSERVER - Auto-Sync When Network Available
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * SCALABILITY: Designed for offline-first architecture
 * 
 * Features:
 * - Observes network connectivity changes in real-time
 * - Triggers queue sync when network becomes available
 * - Provides network status as StateFlow for UI binding
 * - Handles WiFi, Cellular, and other network types
 * 
 * USAGE:
 * 1. Inject NetworkConnectivityObserver in Application or relevant component
 * 2. Call startObserving() to begin monitoring
 * 3. UI can observe isConnected state for offline indicators
 * 4. Queue syncs automatically when network is restored
 * 
 * Backend devs: This observer works with AttendanceQueueManager to ensure
 * pending check-ins/check-outs are synced when connectivity is restored.
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class NetworkConnectivityObserver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val attendanceQueueManager: AttendanceQueueManager
) {
    companion object {
        private const val TAG = "NetworkObserver"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) 
        as ConnectivityManager
    
    // Network state
    private val _isConnected = MutableStateFlow(checkCurrentConnectivity())
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    
    // Network type
    private val _networkType = MutableStateFlow(getCurrentNetworkType())
    val networkType: StateFlow<NetworkType> = _networkType.asStateFlow()
    
    // Track if we're actively observing
    private var isObserving = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    /**
     * Start observing network connectivity changes
     * Call this from Application.onCreate() or MainActivity
     */
    fun startObserving() {
        if (isObserving) {
            Log.d(TAG, "Already observing network changes")
            return
        }
        
        Log.d(TAG, "═══════════════════════════════════════")
        Log.d(TAG, "🌐 Starting Network Connectivity Observer")
        Log.d(TAG, "═══════════════════════════════════════")
        
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.d(TAG, "═══════════════════════════════════════")
                Log.d(TAG, "✅ NETWORK AVAILABLE")
                Log.d(TAG, "═══════════════════════════════════════")
                val wasDisconnected = !_isConnected.value
                _isConnected.value = true
                _networkType.value = getCurrentNetworkType()
                Log.d(TAG, "   Type: ${_networkType.value}")
                Log.d(TAG, "   Was disconnected: $wasDisconnected")
                
                // Trigger queue sync if we just reconnected
                if (wasDisconnected) {
                    Log.d(TAG, "═══════════════════════════════════════")
                    Log.d(TAG, "🔄 NETWORK RESTORED - TRIGGERING SYNC")
                    Log.d(TAG, "═══════════════════════════════════════")
                    scope.launch {
                        try {
                            attendanceQueueManager.forceSyncPending()
                            Log.d(TAG, "✅ Queue sync triggered successfully")
                        } catch (e: Exception) {
                            Log.e(TAG, "❌ Queue sync failed: ${e.message}")
                            Log.e(TAG, "   Error: ${e.javaClass.simpleName}")
                        }
                    }
                }
            }
            
            override fun onLost(network: Network) {
                Log.d(TAG, "❌ Network LOST")
                _isConnected.value = false
                _networkType.value = NetworkType.NONE
            }
            
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val hasValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                
                _isConnected.value = hasInternet && hasValidated
                _networkType.value = when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
                    else -> NetworkType.OTHER
                }
                
                Log.d(TAG, "📶 Network capabilities changed: connected=${_isConnected.value}, type=${_networkType.value}")
            }
            
            override fun onUnavailable() {
                Log.d(TAG, "⚠️ Network UNAVAILABLE")
                _isConnected.value = false
                _networkType.value = NetworkType.NONE
            }
        }
        
        try {
            connectivityManager.registerNetworkCallback(request, networkCallback!!)
            isObserving = true
            Log.d(TAG, "✅ Network observer registered")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to register network callback: ${e.message}")
        }
    }

    /**
     * Stop observing network connectivity changes
     */
    fun stopObserving() {
        if (!isObserving || networkCallback == null) {
            return
        }
        
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback!!)
            networkCallback = null
            isObserving = false
            Log.d(TAG, "✅ Network observer unregistered")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to unregister network callback: ${e.message}")
        }
    }

    /**
     * Observe network connectivity as a Flow
     * Useful for Compose UI that needs to react to connectivity changes
     */
    fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }
            
            override fun onLost(network: Network) {
                trySend(false)
            }
            
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val hasValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                trySend(hasInternet && hasValidated)
            }
        }
        
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        
        connectivityManager.registerNetworkCallback(request, callback)
        
        // Send initial state
        trySend(checkCurrentConnectivity())
        
        awaitClose {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }.distinctUntilChanged()

    /**
     * Check current network connectivity status
     */
    private fun checkCurrentConnectivity(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Get current network type
     */
    private fun getCurrentNetworkType(): NetworkType {
        val network = connectivityManager.activeNetwork ?: return NetworkType.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return NetworkType.NONE
        
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            else -> NetworkType.OTHER
        }
    }

    /**
     * Force sync pending items (can be called manually from UI)
     */
    suspend fun forceSyncNow() {
        if (_isConnected.value) {
            Log.d(TAG, "🔄 Force sync requested")
            attendanceQueueManager.forceSyncPending()
        } else {
            Log.w(TAG, "⚠️ Cannot sync - no network connection")
        }
    }
}

/**
 * Network connection type
 */
enum class NetworkType {
    WIFI,
    CELLULAR,
    ETHERNET,
    OTHER,
    NONE
}
