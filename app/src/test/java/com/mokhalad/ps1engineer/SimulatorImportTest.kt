package com.mokhalad.ps1engineer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SimulatorImportTest {
    @Test fun acceptsSyntheticOfflineHtml() {
        val fixture = """<!doctype html><html><head><meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'"></head><body><script>1+1</script></body></html>""".toByteArray()
        assertArrayEquals(fixture, validateSimulatorHtml(fixture.inputStream()))
    }
    @Test fun rejectsInvalidOrOversizedContent() {
        assertThrows(IllegalArgumentException::class.java) { validateSimulatorHtml("not HTML".byteInputStream()) }
        assertThrows(IllegalArgumentException::class.java) { validateSimulatorHtml(ByteArray(MAX_SIMULATOR_BYTES + 1).inputStream()) }
    }
}
