package com.mrdastbaaf.mdbapp.features.catalogue.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mrdastbaaf.mdbapp.core.error.Failure
import com.mrdastbaaf.mdbapp.core.util.queryParams
import com.mrdastbaaf.mdbapp.core.network.ConnectivityObserver
import com.mrdastbaaf.mdbapp.core.ui.state.UiState
import com.mrdastbaaf.mdbapp.core.ui.state.dataOrNull
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.CourseDetail
import com.mrdastbaaf.mdbapp.features.catalogue.domain.repository.CatalogueRepository
import com.mrdastbaaf.mdbapp.features.shop.domain.model.CheckoutSession
import com.mrdastbaaf.mdbapp.features.shop.domain.repository.ShopRepository
import com.mrdastbaaf.mdbapp.features.shop.presentation.PaymentOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One course and its lessons.
 *
 * The slug arrives as a navigation argument. It is the product `post_name`, not
 * a numeric id — `/courses/by-id/{id}` exists, but the slug is what the list
 * returns and what survives a rebuild of the product table.
 */
@HiltViewModel
class CourseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogueRepository,
    private val shop: ShopRepository,
    connectivityObserver: ConnectivityObserver,
) : ViewModel() {

    private val productId: Int = savedStateHandle.get<Int>(ARG_PRODUCT_ID) ?: 0

    private val _state = MutableStateFlow<UiState<CourseDetail>>(UiState.Loading)
    val state: StateFlow<UiState<CourseDetail>> = _state.asStateFlow()

    val isOffline: StateFlow<Boolean> = connectivityObserver.isOnline
        .map { online -> !online }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = !connectivityObserver.currentlyOnline(),
        )

    init {
        refresh()
    }

    fun refresh() {
        if (productId <= 0) {
            _state.value = UiState.Error(Failure.NotFound())
            return
        }

        viewModelScope.launch {
            _state.value = UiState.Loading

            repository.getCourse(productId).fold(
                onSuccess = { _state.value = UiState.Success(it) },
                onFailure = { throwable ->
                    _state.value = UiState.Error(
                        throwable as? Failure ?: Failure.Unknown(cause = throwable),
                    )
                },
            )
        }
    }

    // ── Buying this one course (v1.7.5) ─────────────────────────────────────
    //
    // The web has offered this since 1.4.0; the app only ever offered a
    // subscription, so a user who wanted a single course had no way to pay for
    // it. Same handshake as the shop: create the order, open the gateway in the
    // in-app WebView, settle with the cb_token from the redirect.

    private val _purchase = MutableStateFlow(CoursePurchaseState())
    val purchase: StateFlow<CoursePurchaseState> = _purchase.asStateFlow()

    fun buyCourse() {
        val course = state.value.dataOrNull?.course ?: return
        // `productId` is nullable on the model (a course may not be a WooCommerce
        // product at all); without one there is nothing to charge for.
        val productId = course.productId ?: return
        if (productId <= 0) return
        if (_purchase.value.isSubmitting || _purchase.value.session != null) return

        _purchase.update { it.copy(isSubmitting = true, outcome = null) }

        viewModelScope.launch {
            shop.createCourseOrder(productId).fold(
                onSuccess = { session ->
                    _purchase.update { it.copy(isSubmitting = false, session = session) }
                },
                onFailure = { throwable ->
                    _purchase.update {
                        it.copy(
                            isSubmitting = false,
                            outcome = PaymentOutcome.Failed((throwable as? Failure)?.userMessage),
                        )
                    }
                },
            )
        }
    }

    /** Called by the WebView when it reaches the bridge's callback URL. */
    fun onPaymentCallback(url: String) {
        val params = queryParams(url)
        val cbToken = params["cb_token"].orEmpty()
        val trackId = params["trackId"]?.toLongOrNull()
            ?: params["track_id"]?.toLongOrNull()
            ?: _purchase.value.session?.trackId
        val success = params["success"] == "1" || params["success"].equals("true", true)

        if (trackId == null || cbToken.isBlank()) {
            _purchase.update { it.copy(session = null, outcome = PaymentOutcome.Failed(null)) }
            return
        }

        viewModelScope.launch {
            _purchase.update { it.copy(session = null, isVerifying = true) }

            shop.verifyPayment(trackId, success, cbToken).fold(
                onSuccess = { message ->
                    _purchase.update {
                        it.copy(isVerifying = false, outcome = PaymentOutcome.Success(message))
                    }
                    // Ownership is decided by the server; re-read it rather than
                    // guessing from the callback.
                    refresh()
                },
                onFailure = { throwable ->
                    _purchase.update {
                        it.copy(
                            isVerifying = false,
                            outcome = PaymentOutcome.Failed((throwable as? Failure)?.userMessage),
                        )
                    }
                },
            )
        }
    }

    fun cancelPayment() {
        _purchase.update { it.copy(session = null) }
    }

    fun dismissPurchaseOutcome() {
        _purchase.update { it.copy(outcome = null) }
    }

    companion object {
        /** Must match the `{productId}` placeholder in `Routes.COURSE_DETAIL`. */
        const val ARG_PRODUCT_ID = "productId"
    }
}

/**
 * What the purchase button is doing right now.
 *
 * Deliberately small: a course is a single product with a single price, so there
 * is no summary to build and no shipping to collect — the states are "asking the
 * server", "showing the gateway", "settling", and "it went wrong".
 */
data class CoursePurchaseState(
    val isSubmitting: Boolean = false,
    val session: CheckoutSession? = null,
    val isVerifying: Boolean = false,
    val outcome: PaymentOutcome? = null,
)
