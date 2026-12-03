package com.example.guitarpro

import com.example.guitarpro.entity.GuitarTab
import com.example.guitarpro.repository.AccountRepository
import com.example.guitarpro.repository.GuitarTabRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTests @Autowired constructor(
    private val http: MockMvc,
    private val json: ObjectMapper,
    private val accounts: AccountRepository,
    private val passwords: PasswordEncoder,
    private val tabs: GuitarTabRepository
) {
    private val password = "Guitar-123"
    private val tabFile = byteArrayOf(1, 21, 33, 99)

    @Test
    fun `OpenAPI documents the authentication and tab endpoints`() {
        http.get("/v3/api-docs").andExpect {
            status { isOk() }
            jsonPath("$.paths['/api/auth/register'].post") { exists() }
            jsonPath("$.paths['/api/tabs'].get") { exists() }
        }
    }

    @BeforeEach
    fun cleanDatabase() {
        tabs.deleteAll()
        accounts.deleteAll()
    }

    @Test
    fun `registration validates input, hashes passwords and enforces unique logins`() {
        val session = MockHttpSession()
        register(session, "x", password, 400)
        register(session, "guitarist", "short", 400)
        register(session, "guitarist", "я".repeat(37), 400)
        register(session, " Guitarist ", password, 201)
        register(session, "GUITARIST", "other-password", 409)

        val account = checkNotNull(accounts.findByLogin("guitarist"))
        assertEquals(1L, accounts.count())
        assertNotEquals(password, account.passwordHash)
        assertTrue(passwords.matches(password, account.passwordHash))
    }

    @Test
    fun `login rotates the session, profile persists and logout invalidates it`() {
        val session = MockHttpSession()
        http.get("/api/auth/me") { this.session = session }.andExpect { status { isUnauthorized() } }
        register(session, "guitarist", password, 201)

        login(session, "guitarist", "wrong-password", 401)
        login(session, "guitarist", "x".repeat(73), 401)
        login(session, "unknown", password, 401)
        val oldSessionId = session.id
        val oldCsrf = csrf(session)
        login(session, "GUITARIST", password, 204)
        assertNotEquals(oldSessionId, session.id)
        http.get("/api/auth/me") { this.session = session }.andExpect {
            status { isOk() }
            jsonPath("$.login") { value("guitarist") }
            jsonPath("$.passwordHash") { doesNotExist() }
        }
        http.post("/api/auth/logout") {
            this.session = session
            header(oldCsrf.first, oldCsrf.second)
        }.andExpect { status { isForbidden() } }
        val freshCsrf = csrf(session)
        http.post("/api/auth/logout") {
            this.session = session
            header(freshCsrf.first, freshCsrf.second)
        }.andExpect { status { isNoContent() } }
        assertTrue(session.isInvalid)
        http.get("/api/auth/me").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `state changing routes require CSRF tokens and upload requires login`() {
        val session = MockHttpSession()
        http.post("/api/auth/register") {
            this.session = session
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("login" to "guitarist", "password" to password))
        }.andExpect { status { isForbidden() } }
        http.post("/api/auth/login") {
            this.session = session
            param("login", "guitarist")
            param("password", password)
        }.andExpect { status { isForbidden() } }
        upload(session, "Song", "Artist", tabFile, 401)
        assertEquals(0L, tabs.count())
    }

    @Test
    fun `personal tabs require authentication and are accessible only to their owner`() {
        val legacy = tabs.saveAndFlush(GuitarTab(filename = "Legacy.gp", data = byteArrayOf(55)))
        val owner = signedIn("guitarist")
        val other = signedIn("other-user")

        upload(owner, "x".repeat(256), "Artist", tabFile, 400)
        upload(owner, "Song", null, byteArrayOf(), 400)
        val withMetadata = json.readTree(upload(owner, " New Song ", " The Artist ", tabFile, 200))["id"].asLong()
        val withoutMetadata = json.readTree(upload(owner, null, null, tabFile, 200))["id"].asLong()
        upload(other, "Other Song", null, tabFile, 200)

        http.get("/api/tabs?page=0&size=1") { session = owner }.andExpect {
            status { isOk() }
            jsonPath("$.page.totalElements") { value(2) }
            jsonPath("$.page.totalPages") { value(2) }
            jsonPath("$.content[0].id") { value(withoutMetadata) }
            jsonPath("$.content[0].title") { value("test.gp") }
            jsonPath("$.content[0].artist") { doesNotExist() }
        }
        http.get("/api/tabs?page=1&size=1") { session = owner }.andExpect {
            status { isOk() }
            jsonPath("$.content[0].title") { value("New Song") }
            jsonPath("$.content[0].artist") { value("The Artist") }
        }
        http.get("/api/tabs") { session = other }.andExpect {
            status { isOk() }
            jsonPath("$.page.totalElements") { value(1) }
            jsonPath("$.content[0].title") { value("Other Song") }
        }
        http.get("/api/tabs/$withMetadata") { session = owner }.andExpect {
            status { isOk() }
            jsonPath("$.title") { value("New Song") }
        }
        http.get("/api/tabs/$withoutMetadata/download") { session = owner }.andExpect {
            status { isOk() }
            content { bytes(tabFile) }
        }

        for (path in listOf("/api/tabs/$withoutMetadata", "/api/tabs/$withoutMetadata/download")) {
            http.get(path).andExpect { status { isUnauthorized() } }
            http.get(path) { session = other }.andExpect { status { isNotFound() } }
        }
        http.get("/api/tabs").andExpect { status { isUnauthorized() } }
        http.get("/api/tabs/" + legacy.id) { session = owner }.andExpect { status { isNotFound() } }
        http.get("/api/tabs/" + legacy.id + "/download") { session = owner }.andExpect { status { isNotFound() } }
        http.get("/api/tabs/999999999") { session = owner }.andExpect { status { isNotFound() } }
        assertEquals(4L, tabs.count())
    }

    private fun signedIn(username: String): MockHttpSession {
        val session = MockHttpSession()
        register(session, username, password, 201)
        login(session, username, password, 204)
        return session
    }

    private fun csrf(session: MockHttpSession): Pair<String, String> {
        val result = http.get("/api/auth/csrf") {
            this.session = session
        }.andExpect { status { isOk() } }.andReturn()
        val token = json.readTree(result.response.contentAsString)
        return token["headerName"].asText() to token["token"].asText()
    }

    private fun register(session: MockHttpSession, login: String, password: String, expected: Int) {
        val (name, token) = csrf(session)
        val result = http.post("/api/auth/register") {
            this.session = session
            header(name, token)
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("login" to login, "password" to password))
        }.andReturn()
        assertEquals(expected, result.response.status)
    }

    private fun login(session: MockHttpSession, login: String, password: String, expected: Int) {
        val (name, token) = csrf(session)
        val result = http.post("/api/auth/login") {
            this.session = session
            header(name, token)
            param("login", login)
            param("password", password)
        }.andReturn()
        assertEquals(expected, result.response.status)
    }

    private fun upload(session: MockHttpSession, title: String?, artist: String?, bytes: ByteArray, expected: Int): String {
        val (name, token) = csrf(session)
        val result = http.multipart("/api/tabs/upload") {
            this.session = session
            file(MockMultipartFile("file", "test.gp", "application/octet-stream", bytes))
            if (title != null) param("title", title)
            if (artist != null) param("artist", artist)
            header(name, token)
        }.andReturn()
        assertEquals(expected, result.response.status)
        return result.response.contentAsString
    }
}
