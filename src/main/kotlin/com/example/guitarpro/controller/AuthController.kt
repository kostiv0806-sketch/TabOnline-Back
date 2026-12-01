package com.example.guitarpro.controller

import com.example.guitarpro.config.MAX_PASSWORD_BYTES
import com.example.guitarpro.entity.Account
import com.example.guitarpro.repository.AccountRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.security.Principal
import java.util.Locale

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val accounts: AccountRepository,
    private val passwords: PasswordEncoder
) {
    private val loginPattern = Regex("[a-z0-9._-]{3,32}")

    data class Registration(val login: String, val password: String)
    data class Profile(val login: String)
    data class Token(val headerName: String, val token: String)

    @GetMapping("/csrf")
    fun csrf(token: CsrfToken) = Token(token.headerName, token.token)

    @GetMapping("/me")
    fun me(user: Principal) = Profile(user.name)

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody input: Registration): Profile {
        val login = input.login.trim().lowercase(Locale.ROOT)
        if (!loginPattern.matches(login) || input.password.length < 8 ||
            input.password.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_BYTES
        ) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid login or password")
        }

        try {
            accounts.saveAndFlush(Account(login = login, passwordHash = passwords.encode(input.password)))
        } catch (_: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Login is already taken")
        }
        return Profile(login)
    }
}
