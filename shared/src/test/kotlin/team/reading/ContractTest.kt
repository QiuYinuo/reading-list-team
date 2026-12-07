package team.reading

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ContractTest {
    @Test fun `bootstrap declares agreed contract version`() {
        assertEquals("1.0", CONTRACT_VERSION)
    }
}
