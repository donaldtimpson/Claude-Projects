package com.timpsonlyceum.lyceum.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timpsonlyceum.lyceum.model.AuthUser
import com.timpsonlyceum.lyceum.model.Streak
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.net.TokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Who, if anyone, is signed in.
 *
 * The app opens on the catalog whether or not this resolves to a user — the
 * signed-out path is the normal one, not an error state. Only the Review deck
 * and saved progress need an identity.
 */
class AuthViewModel : ViewModel() {

    private val _user = MutableStateFlow<AuthUser?>(null)
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _streak = MutableStateFlow<Streak?>(null)
    val streak: StateFlow<Streak?> = _streak.asStateFlow()

    private val _dueCount = MutableStateFlow(0)
    val dueCount: StateFlow<Int> = _dueCount.asStateFlow()

    val isSignedIn: Boolean get() = _user.value != null

    init {
        bootstrap()
        // Remember each user the server confirms, for an offline start (TokenStore.user).
        viewModelScope.launch { _user.collect { u -> if (u != null) TokenStore.user = u } }
    }

    /**
     * Resolves the stored token to a user, or to nobody. An access token is a
     * stateless one-hour JWT and so outlives the account it names; /me answers
     * 401 when the row is gone, which lands here as "signed out" rather than a
     * ghost session.
     */
    fun bootstrap() {
        viewModelScope.launch {
            if (TokenStore.accessToken == null) {
                _user.value = null
                _loading.value = false
                return@launch
            }
            try {
                val me = Repository.me()
                _user.value = me.user
                _streak.value = me.streak
                _dueCount.value = me.dueCount
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: com.timpsonlyceum.lyceum.net.ApiException) {
                // A refresh the server turned down (a deleted account, a revoked
                // session) has already cleared the tokens: signed out. A 401 with the
                // tokens still here means the refresh never got an answer, and a 5xx
                // is the server's trouble: keep the student either way.
                _user.value = when {
                    e.status == 401 && TokenStore.accessToken != null -> TokenStore.user
                    e.status in 400..499 -> null
                    else -> TokenStore.user
                }
            } catch (e: Exception) {
                // No answer (offline): still the student who signed in.
                _user.value = TokenStore.user
            }
            _loading.value = false
        }
    }

    /** Re-reads /me — the streak and due count after finishing something. */
    fun refresh() {
        if (!isSignedIn) return
        viewModelScope.launch {
            try {
                val me = Repository.me()
                _user.value = me.user
                _streak.value = me.streak
                _dueCount.value = me.dueCount
            } catch (e: Exception) {
                // A failed refresh leaves the last good values on screen.
            }
        }
    }

    /**
     * Replace the signed-in user after an edit that returns one — the handle editor
     * (PUT /me/handle answers with the updated user), as iOS's `onSaved` does.
     */
    fun updateUser(user: AuthUser) {
        if (_user.value != null) _user.value = user
    }

    /** Set a new Hall of Scholars handle and adopt the server's updated user. */
    suspend fun setHandle(handle: String): AuthUser {
        val user = Repository.setHandle(handle.trim()).user
        updateUser(user)
        return user
    }

    suspend fun login(email: String, password: String) {
        val res = Repository.login(email.trim(), password)
        TokenStore.save(res.accessToken, res.refreshToken)
        _user.value = res.user
        refresh()
    }

    suspend fun register(name: String, email: String, password: String) {
        val res = Repository.register(name.trim(), email.trim(), password)
        TokenStore.save(res.accessToken, res.refreshToken)
        _user.value = res.user
        refresh()
    }

    /**
     * Permanently deletes the account, server-side and on this device.
     *
     * No password: Guideline 5.1.1(v) forbids requiring one to complete deletion,
     * which is what the iOS build was rejected for. The typed DELETE confirmation
     * is the guard.
     *
     * The local purge matters as much as the server call: every on-device store
     * is keyed by user id, so without it the next account signed in on this
     * device would inherit the deleted student's progress.
     */
    suspend fun deleteAccount() {
        Repository.deleteAccount()
        purgeLocalData()
        clearUserCaches()
        TokenStore.clear()
        _user.value = null
        _streak.value = null
        _dueCount.value = 0
    }

    fun logout() {
        viewModelScope.launch {
            TokenStore.refreshToken?.let { rt ->
                try { Repository.logout(rt) } catch (e: Exception) { /* local sign-out regardless */ }
            }
            TokenStore.clear()
            clearUserCaches()
            _user.value = null
            _streak.value = null
            _dueCount.value = 0
        }
    }

    /**
     * The in-memory copies of one student's account screens (badges, progress, class
     * hubs): the next student to sign in on this device must not see them.
     */
    private fun clearUserCaches() {
        com.timpsonlyceum.lyceum.ui.screens.AccountCache.clear()
    }

    private fun purgeLocalData() {
        LocalStores.purgeAll()
    }
}

/**
 * On-device state that outlives a server row and has to go when an account is
 * deleted. Populated as the drill and lesson stores land; kept as one seam so
 * account deletion never has to remember a list.
 */
object LocalStores {
    fun purgeAll() {
        com.timpsonlyceum.lyceum.drills.DrillStore.purgeAll()
        // Unsent engagement writes belong to the account being deleted; replaying
        // them under the next sign-in on this device would misattribute them.
        com.timpsonlyceum.lyceum.offline.WriteQueue.purgeAll()
    }
}
