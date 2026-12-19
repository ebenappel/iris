package au.iris.local.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** True only when the phone has a validated internet connection right now. */
fun isNetworkAvailable(manager: ConnectivityManager?): Boolean {
    val network = manager?.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** Live connection state for the Today status chip. Needs only ACCESS_NETWORK_STATE. */
@Composable
fun rememberNetworkAvailable(): Boolean {
    val appContext = LocalContext.current.applicationContext
    val manager = remember(appContext) {
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var available by remember(manager) { mutableStateOf(isNetworkAvailable(manager)) }

    DisposableEffect(manager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                available = isNetworkAvailable(manager)
            }

            override fun onLost(network: Network) {
                available = false
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                available = isNetworkAvailable(manager)
            }
        }
        runCatching { manager?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { manager?.unregisterNetworkCallback(callback) } }
    }
    return available
}
