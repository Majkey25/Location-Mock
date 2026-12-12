package com.majkeylab.locationmock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

internal class AddressSearchState(initialQuery: String) {
    var query by mutableStateOf(initialQuery)
        private set
    var results by mutableStateOf(emptyList<AddressSearchResult>())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var pending by mutableStateOf<Job?>(null)
    val searching: Boolean get() = pending != null

    fun edit(value: String) {
        if (value == query) return
        query = value
        pending?.cancel()
        pending = null
        clearResults()
    }

    fun select(result: AddressSearchResult): Coordinates? {
        if (result !in results) return null
        clearResults()
        return result.coordinates
    }

    fun search(
        scope: CoroutineScope,
        noResults: String,
        searchFailed: String,
        lookup: suspend (String) -> List<AddressSearchResult>,
    ) {
        if (searching) return
        clearResults()
        val submitted = query
        // Store the job before a synchronous validation failure can finish it.
        val request = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val matches = lookup(submitted)
                ensureActive()
                results = matches
                if (matches.isEmpty()) error = noResults
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                ensureActive()
                error = cause.message ?: searchFailed
            } finally {
                if (pending === coroutineContext.job) pending = null
            }
        }
        pending = request
        request.start()
    }

    private fun clearResults() {
        results = emptyList()
        error = null
    }
}
