package com.relo.appie.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NETWORK UTILITIES - Connectivity monitoring for offline support
 * ═══════════════════════════════════════════════════════════════════════════════
 */
object NetworkUtils {
    
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    
    fun getConnectionType(context: Context): ConnectionType {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return ConnectionType.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return ConnectionType.NONE
        
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.ETHERNET
            else -> ConnectionType.UNKNOWN
        }
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NETWORK STATE MANAGER - Real-time connectivity monitoring with Flow
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Usage in Composable:
 * ```kotlin
 * val networkManager = LocalNetworkManager.current
 * val isOnline by networkManager.isOnline.collectAsStateWithLifecycle()
 * 
 * if (!isOnline) {
 *     OfflineBanner()
 * }
 * ```
 */
@Singleton
class NetworkStateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val TAG = "NetworkStateManager"
    
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()
    
    private val _connectionType = MutableStateFlow(getCurrentConnectionType())
    val connectionType: StateFlow<ConnectionType> = _connectionType.asStateFlow()
    
    private val _connectionQuality = MutableStateFlow(ConnectionQuality.UNKNOWN)
    val connectionQuality: StateFlow<ConnectionQuality> = _connectionQuality.asStateFlow()
    
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    
    init {
        startNetworkCallback()
    }
    
    fun checkCurrentConnectivity(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    
    fun getCurrentConnectionType(): ConnectionType {
        val network = connectivityManager.activeNetwork ?: return ConnectionType.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return ConnectionType.NONE
        
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.ETHERNET
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectionType.VPN
            else -> ConnectionType.UNKNOWN
        }
    }
    
    private fun estimateConnectionQuality(capabilities: NetworkCapabilities?): ConnectionQuality {
        if (capabilities == null) return ConnectionQuality.UNKNOWN
        
        val downstreamBandwidth = capabilities.linkDownstreamBandwidthKbps
        
        return when {
            downstreamBandwidth >= 10000 -> ConnectionQuality.EXCELLENT  // 10+ Mbps
            downstreamBandwidth >= 5000 -> ConnectionQuality.GOOD        // 5-10 Mbps
            downstreamBandwidth >= 1000 -> ConnectionQuality.MODERATE    // 1-5 Mbps
            downstreamBandwidth > 0 -> ConnectionQuality.POOR            // < 1 Mbps
            else -> ConnectionQuality.UNKNOWN
        }
    }
    
    private fun startNetworkCallback() {
        val networkRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.d(TAG, "📶 Network available")
                _isOnline.value = true
                updateNetworkInfo(network)
            }
            
            override fun onLost(network: Network) {
                Log.d(TAG, "📵 Network lost")
                _isOnline.value = false
                _connectionType.value = ConnectionType.NONE
                _connectionQuality.value = ConnectionQuality.UNKNOWN
            }
            
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                
                _isOnline.value = hasInternet && isValidated
                _connectionQuality.value = estimateConnectionQuality(networkCapabilities)
            }
        }
        
        try {
            connectivityManager.registerNetworkCallback(networkRequest, networkCallback!!)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register network callback", e)
        }
    }
    
    private fun updateNetworkInfo(network: Network) {
        val capabilities = connectivityManager.getNetworkCapabilities(network)
        _connectionType.value = when {
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> ConnectionType.WIFI
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> ConnectionType.CELLULAR
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> ConnectionType.ETHERNET
            else -> ConnectionType.UNKNOWN
        }
        _connectionQuality.value = estimateConnectionQuality(capabilities)
    }
    
    /**
     * Flow-based network observation for reactive UI
     */
    fun observeNetworkState(): Flow<NetworkState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                trySend(NetworkState(
                    isConnected = true,
                    type = getCurrentConnectionType(),
                    quality = estimateConnectionQuality(capabilities)
                ))
            }
            
            override fun onLost(network: Network) {
                trySend(NetworkState(
                    isConnected = false,
                    type = ConnectionType.NONE,
                    quality = ConnectionQuality.UNKNOWN
                ))
            }
            
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(NetworkState(
                    isConnected = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                    type = getCurrentConnectionType(),
                    quality = estimateConnectionQuality(networkCapabilities)
                ))
            }
        }
        
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        
        connectivityManager.registerNetworkCallback(request, callback)
        
        // Emit initial state
        trySend(NetworkState(
            isConnected = checkCurrentConnectivity(),
            type = getCurrentConnectionType(),
            quality = _connectionQuality.value
        ))
        
        awaitClose {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }.distinctUntilChanged()
}

/**
 * Network connection type
 */
enum class ConnectionType {
    WIFI,
    CELLULAR,
    ETHERNET,
    VPN,
    UNKNOWN,
    NONE
}

/**
 * Estimated connection quality
 */
enum class ConnectionQuality {
    EXCELLENT,  // 10+ Mbps
    GOOD,       // 5-10 Mbps
    MODERATE,   // 1-5 Mbps
    POOR,       // < 1 Mbps
    UNKNOWN
}

/**
 * Complete network state snapshot
 */
data class NetworkState(
    val isConnected: Boolean,
    val type: ConnectionType,
    val quality: ConnectionQuality
) {
    val isOffline: Boolean get() = !isConnected
    val isWifi: Boolean get() = type == ConnectionType.WIFI
    val isCellular: Boolean get() = type == ConnectionType.CELLULAR
    val canSyncLargeData: Boolean get() = isConnected && quality in listOf(ConnectionQuality.EXCELLENT, ConnectionQuality.GOOD)
}
