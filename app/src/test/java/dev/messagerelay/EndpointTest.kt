package dev.messagerelay
import org.junit.Assert.*
import org.junit.Test
class EndpointTest {
    @Test fun acceptsHttps() { assertEquals("example.com", Endpoint.parse("https://example.com/inbox", false).host) }
    @Test fun acceptsExplicitDevHttp() { assertEquals(8000, Endpoint.parse("http://192.168.1.20:8000/inbox", true).port) }
    @Test(expected = IllegalArgumentException::class) fun rejectsHttpByDefault() { Endpoint.parse("http://example.com", false) }
    @Test(expected = IllegalArgumentException::class) fun rejectsCredentials() { Endpoint.parse("https://user:pass@example.com", false) }
    @Test(expected = IllegalArgumentException::class) fun rejectsNonHttp() { Endpoint.parse("file:///tmp/data", true) }
}
