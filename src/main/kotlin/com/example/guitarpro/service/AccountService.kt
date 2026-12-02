package com.example.guitarpro.service

import com.example.guitarpro.entity.Account
import com.example.guitarpro.repository.AccountRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import java.util.Locale

internal const val MAX_PASSWORD_BYTES = 72

@Service
class AccountService(
    private val accounts: AccountRepository,
    private val passwords: PasswordEncoder
) : UserDetailsService {
    private val loginPattern = Regex("[a-z0-9._-]{3,32}")

    fun register(login: String, password: String): String {
        val normalizedLogin = normalizeLogin(login)
        if (!loginPattern.matches(normalizedLogin) || password.length < 8 ||
            password.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_BYTES
        ) {
            throw ServiceException.InvalidRegistration()
        }

        try {
            accounts.saveAndFlush(Account(login = normalizedLogin, passwordHash = passwords.encode(password)))
        } catch (_: DataIntegrityViolationException) {
            throw ServiceException.LoginTaken()
        }
        return normalizedLogin
    }

    override fun loadUserByUsername(username: String): UserDetails {
        val account = accounts.findByLogin(normalizeLogin(username))
            ?: throw UsernameNotFoundException("Invalid credentials")
        return User.withUsername(account.login).password(account.passwordHash).roles("USER").build()
    }

    private fun normalizeLogin(login: String): String = login.trim().lowercase(Locale.ROOT)
}
