package com.majkeylab.locationmock

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocationSetupTest {
    @Test
    fun returningWithoutLocationAccessKeepsDenialAndDoesNotClaimReadiness() {
        val setup = LocationSetup(mockAppAllowed = true, locationGranted = false)

        assertEquals(R.string.error_location_permission, setup.unresolvedError(R.string.error_location_permission))
        assertEquals(R.string.location_permission_help, setup.help)
    }

    @Test
    fun grantingLocationInSettingsClearsDenialOnReturn() {
        val setup = LocationSetup(mockAppAllowed = true, locationGranted = true)

        assertNull(setup.unresolvedError(R.string.error_location_permission))
        assertEquals(R.string.ready_help, setup.help)
    }

    @Test
    fun locationGrantDoesNotResolveMissingMockAppSelection() {
        val setup = LocationSetup(mockAppAllowed = false, locationGranted = true)

        assertEquals(R.string.error_select_mock_app, setup.unresolvedError(R.string.error_select_mock_app))
        assertEquals(R.string.inactive_help, setup.help)
    }

    @Test
    fun selectingMockAppClearsOnlySelectionErrorAndShowsNextStep() {
        val setup = LocationSetup(mockAppAllowed = true, locationGranted = false)

        assertNull(setup.unresolvedError(R.string.error_select_mock_app))
        assertEquals(R.string.location_permission_help, setup.help)
    }
}
