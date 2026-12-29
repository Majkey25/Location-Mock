package com.majkeylab.locationmock

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AddressSearchStateTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val address = AddressSearchState("First")
    private val first = AddressSearchResult("First", Coordinates(1.0, 2.0))
    private val second = AddressSearchResult("Second", Coordinates(3.0, 4.0))

    @After
    fun tearDown() = scope.cancel()

    private fun search(lookup: suspend (String) -> List<AddressSearchResult>) {
        address.search(scope, "No results", "Search failed", lookup)
    }

    private fun startUncancellableSearch(): CompletableDeferred<List<AddressSearchResult>> {
        val response = CompletableDeferred<List<AddressSearchResult>>()
        search { withContext(NonCancellable) { response.await() } }
        return response
    }

    @Test
    fun editingOrClearingRemovesPreviousMatches() {
        search { listOf(first) }
        assertEquals(listOf(first), address.results)
        address.edit("Second")
        assertTrue(address.results.isEmpty())

        search { listOf(second) }
        assertEquals(listOf(second), address.results)
        address.edit("")
        assertTrue(address.results.isEmpty())
    }

    @Test
    fun onlyCurrentRowsCanSupplyCoordinates() {
        search { listOf(first) }
        address.edit("Second")
        search { query -> listOf(second.copy(label = query)) }
        assertNull(address.select(first))
        assertEquals(second.coordinates, address.select(second))
        assertTrue(address.results.isEmpty())
        assertEquals("Second", address.query)
    }

    @Test
    fun clearingEndsLoadingAndIgnoresLateResults() {
        val response = startUncancellableSearch()
        assertTrue(address.searching)
        address.edit("")
        assertFalse(address.searching)
        response.complete(listOf(first))
        assertTrue(address.results.isEmpty())
        assertNull(address.error)
    }

    @Test
    fun lateFailureCannotEndTheNextSearchOrShowAnError() {
        val old = startUncancellableSearch()
        val current = CompletableDeferred<List<AddressSearchResult>>()
        address.edit("Second")
        search { current.await() }

        old.completeExceptionally(IllegalStateException("Old failure"))
        assertTrue(address.searching)
        assertNull(address.error)
        current.complete(listOf(second))
        assertFalse(address.searching)
        assertEquals(listOf(second), address.results)
    }

    @Test
    fun olderResponseCannotReplaceNewResultsEvenAfterRetypingTheSameQuery() {
        val old = startUncancellableSearch()
        address.edit("")
        address.edit("First")
        search { listOf(second) }
        old.complete(listOf(first))
        assertEquals(listOf(second), address.results)
        assertNull(address.error)
        assertFalse(address.searching)
    }

    @Test
    fun currentErrorsAreShownUntilAnEditOrRetry() {
        search { emptyList() }
        assertEquals("No results", address.error)
        address.edit("Second")
        assertNull(address.error)
        search { throw IllegalStateException() }
        assertEquals("Search failed", address.error)
        search { listOf(second) }
        assertNull(address.error)
        assertEquals(listOf(second), address.results)
    }
}
