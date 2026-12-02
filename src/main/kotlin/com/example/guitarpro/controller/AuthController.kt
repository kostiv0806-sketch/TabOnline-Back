package com.example.guitarpro.controller

import com.example.guitarpro.service.AccountService
import org.springframework.http.HttpStatus
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.security.Principal

@RestController
@RequestMapping("/api/auth")
class AuthController(private val accounts: AccountService) {
    data class Registration(val login: String, val password: String)
    data class Profile(val login: String)
    data class Token(val headerName: String, val token: String)

    @GetMapping("/csrf")
    fun csrf(token: CsrfToken) = Token(token.headerName, token.token)

    @GetMapping("/me")
    fun me(user: Principal) = Profile(user.name)

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody input: Registration): Profile =
        Profile(accounts.register(input.login, input.password))
}
