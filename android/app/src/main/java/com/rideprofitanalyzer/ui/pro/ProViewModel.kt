package com.rideprofitanalyzer.ui.pro

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.RideProfitApplication
import com.rideprofitanalyzer.data.remote.ProRepository
import com.rideprofitanalyzer.domain.BillingInfo
import com.rideprofitanalyzer.domain.ProStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the Upgrade screen: the current plan, the prices and bank details
 * (kept from the last fetch, so the screen works offline), and a refresh that
 * picks up a payment the admin has just activated.
 */
class ProViewModel(private val pro: ProRepository) : ViewModel() {

    /** Null until DataStore has answered. */
    val status: StateFlow<ProStatus?> = pro.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Null until the first successful fetch; then the last one. */
    val billingInfo: StateFlow<BillingInfo?> = pro.billingInfo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** One-off snackbar messages (string resource ids). Each is delivered once. */
    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = _messages.receiveAsFlow()

    init {
        // Opening the screen fetches fresh prices and the latest plan; no message unless it fails.
        refresh(announceSuccess = false)
    }

    /** The Refresh button: re-fetches the plan and the payment details, and says what happened. */
    fun refresh(announceSuccess: Boolean = true) {
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                @StringRes val message: Int? = when (pro.refreshBilling()) {
                    ProRepository.RefreshResult.UPDATED -> if (announceSuccess) R.string.message_pro_refreshed else null
                    ProRepository.RefreshResult.NO_API_KEY -> R.string.message_pro_no_key
                    ProRepository.RefreshResult.INVALID_API_KEY -> R.string.message_pro_invalid_key
                    ProRepository.RefreshResult.OFFLINE -> R.string.message_pro_offline
                }
                if (message != null) _messages.send(message)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RideProfitApplication
                ProViewModel(app.proRepository)
            }
        }
    }
}
