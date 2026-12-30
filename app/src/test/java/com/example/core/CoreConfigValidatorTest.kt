package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoreConfigValidatorTest {
    private fun config(socks: Int = 10808, http: Int = 10809) = """
        {"inbounds":[
          {"tag":"tun","listen":"127.0.0.1","port":$socks,"protocol":"socks"},
          {"tag":"http","listen":"127.0.0.1","port":$http,"protocol":"http"}
        ],"outbounds":[{"tag":"proxy","protocol":"freedom"}]}
    """.trimIndent()

    @Test fun acceptsExpectedLocalInbounds() {
        val ports = CoreConfigValidator.validate(config())
        assertEquals(10808, ports.socksPort)
        assertEquals(10809, ports.httpPort)
    }

    @Test fun rejectsEqualPorts() {
        assertThrows(IllegalArgumentException::class.java) { CoreConfigValidator.validate(config(10808, 10808)) }
    }

    @Test fun rejectsNonLocalInbound() {
        val invalid = config().replace("\"127.0.0.1\"", "\"0.0.0.0\"")
        assertThrows(IllegalArgumentException::class.java) { CoreConfigValidator.validate(invalid) }
    }

    @Test fun rejectsMissingProxyOutbound() {
        val invalid = config().replace("\"tag\":\"proxy\"", "\"tag\":\"other\"")
        assertThrows(IllegalArgumentException::class.java) { CoreConfigValidator.validate(invalid) }
    }
}
